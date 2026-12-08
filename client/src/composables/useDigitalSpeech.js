import { ref, watch } from 'vue'
import { synthTts } from '../api'

/**
 * 数字人语音引擎（双模式，2026-11-24 升级）：
 *
 * 【服务端合成模式（默认）】后端 CosyVoice 龙安亲音色，按句调用
 *   /api/v1/dh/tts 换取 mp3 顺序播放；口型由 Web Audio AnalyserNode
 *   实测音频能量驱动（连续 0~2 档），口型与音节天然同步。
 *   任一句合成失败 → 自动回退浏览器本地合成并提示一次。
 *
 * 【本地合成模式（回退）】基于浏览器 Web Speech API，零成本、无需密钥。
 *
 * 核心机制：
 * 1. 文字流式到达 → 按句切分（。！？；\n）入队 → 逐句合成播报，
 *    语音天然跟随 SSE 文字流，实现「文音同步」。
 * 2. 口型同步：播报期间以 90ms 为步进驱动「口型包络」（对应《郑小财IP形象
 *    设计方案v2》3.5 口型规范 M0 闭合 / M1 小张 / M2 大张 三档播报口型）——
 *    优先使用 utterance.onboundary 的真实朗读位置（Chrome 支持），
 *    不支持时按语速估算当前字符；元音类字符（啊/哦/呃等）强制大嘴型，
 *    其余按正弦+随机包络在闭/小/大三档嘴型间切换。
 * 3. 队列排空后通过 onDrained 回调通知，供数字人切换到「回答完成」情绪。
 *
 * 稳定性修复（2026-10-13）——针对「语音输出有问题 / 播报无声或中途静音」：
 * a. 持有当前 utterance 的强引用（currentUtterance）——Chrome 已知 bug：
 *    局部 utterance 被 GC 回收会导致播报中断、onend 永不触发、队列卡死。
 * b. cancel() 后立即 speak() 会被 Chrome 吞掉语音 → 距上次 cancel 不足 160ms
 *    时延迟合成。
 * c. 挂起看门狗：speak() 后 4 秒仍未开始朗读（Chrome 偶发进入 paused 静默态）
 *    → 先 resume() 补救，再无效则 cancel 并放行队列，避免永久卡在「正在播报」。
 * d. 每次 speak 前调用 resume()，清除浏览器因后台标签页挂起的合成队列。
 * e. 在线音色识别与提示：Google 系「在线合成」音色需连接境外服务器，国内网络
 *    下会无声失败 → 默认音色优先挑 localService=true 的本地音色，并在播报
 *    失败时通过 onTtsError 回调给出可操作的中文提示。
 */

/** 句子终止符 */
const TERMINATORS = /[。！？；!?\n]/
/** 无实义的纯标点句不播报 */
const MEANINGLESS = /[。！？；!?\s，、：:""''（）()【】\[\]—…·*-]/g
/** cancel 后需等待的最小间隔（ms），小于该值直接 speak 会被 Chrome 丢弃 */
const CANCEL_GAP = 160
/** 开始朗读的看门狗时限（ms） */
const START_TIMEOUT = 4000

export function useDigitalSpeech () {
  const supported = typeof window !== 'undefined' && 'speechSynthesis' in window
  /** 语音播报总开关（持久化：与个人中心「3D数字人管理」共享同一份本地设置） */
  const enabled = ref(localStorage.getItem('dh_speech_enabled') !== '0')
  /** 是否正在播报（含句间间隙） */
  const speaking = ref(false)
  /** 口型档位：连续 0~2（服务端模式为音频实测能量，本地模式为三档包络） */
  const mouthLevel = ref(0)
  /** 服务端高品质语音（CosyVoice 龙安亲），失败自动回退本地合成（持久化） */
  const serverVoice = ref(localStorage.getItem('dh_tts_server') !== '0')
  /** 语速（0.8 ~ 1.4，持久化） */
  const rate = ref(Number(localStorage.getItem('dh_rate')) || 1.05)
  /** 可用中文音色列表（{ uri, name, label, local }），供控制台下拉选择 */
  const voices = ref([])
  /** 选中的音色 voiceURI（持久化到 localStorage） */
  const voiceURI = ref(localStorage.getItem('dh_voice_uri') || '')
  /** 音调（0.8 ~ 1.6，越高越卡通；持久化） */
  const pitch = ref(Number(localStorage.getItem('dh_pitch')) || 1.15)

  let voice = null
  let queue = []
  let buffer = ''
  let active = false
  let mouthTimer = null
  let boundaryIdx = -1
  let sentenceStartedAt = 0
  let drainedCb = null
  let ttsErrorCb = null
  /** 当前 utterance 强引用（防 GC 中断播报） */
  let currentUtterance = null
  /** 上一次 cancel 的时间戳 */
  let cancelledAt = 0
  /** 延迟合成的定时器 */
  let pumpTimer = null
  /** 开始朗读看门狗 */
  let watchdog = null
  /** 在线音色失败只提示一次，避免逐句刷屏 */
  let ttsErrorReported = false

  /* ==================== 服务端合成（CosyVoice） ==================== */
  /** 服务端播放代际：stop() 时 +1，使在途的异步播放全部失效 */
  let serverRun = 0
  /** 共享音频图：Audio 元素 → MediaElementSource → AnalyserNode → 扬声器 */
  let audioEl = null
  let audioCtx = null
  let analyser = null
  let mediaSrc = null
  /** 口型能量采样 rAF 句柄 */
  let mouthRaf = null
  /** 当前播放的 blob URL（stop 时释放） */
  let playingUrl = null

  /* ---- 连贯性优化（2026-11-24）----
   * 原实现逐句「合成→播完→再合成下一句」，每句之间白等一次网络往返，
   * 听感为「一句一停」。优化为：
   * 1. 短句合并：出队时把连续短句合并为一个合成单元（凑满 MERGE_MIN 字），
   *    减少请求次数，也避免 CosyVoice 对超短句的生硬断句；
   * 2. 预取流水线：当前单元一开播就后台预合成下一单元，
   *    播完无缝衔接，把合成延迟藏进播放时间里。 */
  /** 预取缓存：合成单元文本 → mp3 Blob Promise */
  let audioCache = new Map()
  /** 预取缓存上限，超出丢弃最早条目 */
  const PREFETCH_LIMIT = 6
  /** 合并下限（字）：队首累计不足该长度则继续吞并后续句 */
  const MERGE_MIN = 46
  /** 合并上限（字）：避免单次合成过长拖慢出声 */
  const MERGE_MAX = 120

  /** 初始化音频图（MediaElementSource 对同一元素只能创建一次） */
  const ensureAudioGraph = () => {
    if (!audioEl) audioEl = new Audio()
    audioEl.preload = 'auto'
    if (!audioCtx) {
      const AC = window.AudioContext || window.webkitAudioContext
      audioCtx = new AC()
      analyser = audioCtx.createAnalyser()
      analyser.fftSize = 512
    }
    if (!mediaSrc) {
      mediaSrc = audioCtx.createMediaElementSource(audioEl)
      mediaSrc.connect(analyser)
      analyser.connect(audioCtx.destination)
    }
    return audioEl
  }

  /** 口型能量采样：RMS 实测响度 → 连续口型档位（0 闭合 ~ 2 大张） */
  const startAnalyserMouth = () => {
    stopAnalyserMouth()
    const buf = new Uint8Array(analyser.fftSize)
    const tickMouth = () => {
      if (!analyser) return
      analyser.getByteTimeDomainData(buf)
      let sum = 0
      for (let i = 0; i < buf.length; i++) {
        const v = (buf[i] - 128) / 128
        sum += v * v
      }
      const rms = Math.sqrt(sum / buf.length)
      mouthLevel.value = Math.min(2, rms * 9)
      mouthRaf = requestAnimationFrame(tickMouth)
    }
    mouthRaf = requestAnimationFrame(tickMouth)
  }

  const stopAnalyserMouth = () => {
    if (mouthRaf) { cancelAnimationFrame(mouthRaf); mouthRaf = null }
  }

  /** 释放当前 blob URL */
  const releaseUrl = () => {
    if (playingUrl) { URL.revokeObjectURL(playingUrl); playingUrl = null }
  }

  /** 取一段音频（命中预取缓存直接用，未命中现合成并缓存） */
  const fetchAudio = (text) => {
    const cached = audioCache.get(text)
    if (cached) {
      audioCache.delete(text) // 用后即弃，防缓存无限增长
      return cached
    }
    const p = synthTts(text).catch((e) => {
      audioCache.delete(text) // 失败不打缓存，正式播放时再走失败分支
      throw e
    })
    audioCache.set(text, p)
    if (audioCache.size > PREFETCH_LIMIT) {
      const oldest = audioCache.keys().next().value
      if (oldest !== text) audioCache.delete(oldest)
    }
    return p
  }

  /** 清空预取缓存（stop / 回退本地模式时调用） */
  const releaseCache = () => { audioCache = new Map() }

  /** 从队首取一个合成单元：短句自动合并，减少请求次数带来的句间停顿 */
  const takeChunk = () => {
    if (!queue.length) return ''
    let merged = queue.shift()
    while (queue.length && merged.length < MERGE_MIN) {
      if (merged.length + queue[0].length > MERGE_MAX) break
      merged += queue.shift()
    }
    return merged
  }

  /** 预取下一合成单元：与 takeChunk 同一套合并规则预览队首（不移出队列） */
  const peekChunk = () => {
    if (!queue.length) return ''
    let merged = queue[0]
    for (let i = 1; i < queue.length && merged.length < MERGE_MIN; i++) {
      if (merged.length + queue[i].length > MERGE_MAX) break
      merged += queue[i]
    }
    return merged
  }

  /**
   * 预取下一块音频：当前句开播后立即后台合成下一块，
   * 播完零等待衔接——这是消除「一句一停」的关键。
   */
  const prefetchNext = () => {
    if (!queue.length || !serverVoice.value) return
    const next = peekChunk()
    if (next && !audioCache.has(next)) {
      fetchAudio(next).catch(() => { /* 预取失败不打断当前播放 */ })
    }
  }

  /** 服务端合成队列泵：合成 → 播放 → 能量口型，开播即预取下一块实现无缝衔接 */
  const serverPump = () => {
    if (active) return
    const chunk = takeChunk()
    if (!chunk) return
    const run = ++serverRun
    active = true
    speaking.value = true
    ;(async () => {
      try {
        const blob = await fetchAudio(chunk)
        if (run !== serverRun || !active) { releaseUrl(); return }
        const el = ensureAudioGraph()
        try { audioCtx.resume() } catch (e) { /* 首次播放由用户手势链触发 */ }
        playingUrl = URL.createObjectURL(blob)
        el.src = playingUrl
        startAnalyserMouth()
        prefetchNext() // 播当前块的同时提前合成下一块，消除句间网络等待
        await new Promise((resolve, reject) => {
          el.onended = resolve
          el.onerror = () => reject(new Error('audio play failed'))
          el.play().catch(reject)
        })
      } catch (e) {
        if (run === serverRun) {
          // 服务端合成/播放失败：本句塞回队首，永久切回本地合成模式并提示一次
          queue.unshift(chunk)
          releaseCache()
          serverVoice.value = false
          if (!ttsErrorReported) {
            ttsErrorReported = true
            if (ttsErrorCb) ttsErrorCb('server')
          }
        }
      } finally {
        if (run !== serverRun) return
        releaseUrl()
        active = false
        stopAnalyserMouth()
        mouthLevel.value = 0
        if (queue.length) pump()
        else {
          speaking.value = false
          if (drainedCb) drainedCb()
        }
      }
    })()
  }

  /** 优先匹配的甜美/卡通系音色（多为 Edge 微软自然音色，本地合成） */
  const PREFERRED = /xiaoxiao|xiaoyi|yunxi|yunjian|yunxia|tingting|meijia|mei-jia|huihui|yaoyao|kangkang/i

  /** 音色显示名：去掉厂商前缀与语种后缀，只留人名部分 */
  const friendlyName = (v) => {
    let n = v.name || ''
    n = n.replace(/^Microsoft\s+/i, '').replace(/^Google\s+/i, '谷歌 ')
    n = n.replace(/\s*[-–—]\s*(Chinese|中文|Putonghua|Mandarin).*$/i, '')
    return n.trim() || v.name
  }

  /** 加载中文音色列表并按选定 URI 解析当前音色（默认优先本地合成音色） */
  const loadVoices = () => {
    if (!supported) return
    const vs = window.speechSynthesis.getVoices()
    const zh = vs.filter(v => (v.lang || '').toLowerCase().replace('_', '-').startsWith('zh'))
    voices.value = zh.map(v => ({
      uri: v.voiceURI,
      name: v.name,
      label: friendlyName(v),
      local: !!v.localService
    }))
    voice = zh.find(v => v.voiceURI === voiceURI.value)
      || zh.find(v => v.localService && PREFERRED.test(v.name))   // 本地甜美系
      || zh.find(v => PREFERRED.test(v.name))                     // 任意甜美系
      || zh.find(v => v.localService)                             // 退而求其次：任意本地音色
      || zh[0] || null
  }
  if (supported) {
    loadVoices()
    window.speechSynthesis.onvoiceschanged = loadVoices
    // 部分浏览器首帧拿不到音色列表，稍后再取一次
    setTimeout(loadVoices, 500)
  }

  // 切换音色后立即生效（下一次播报使用新音色）
  watch(voiceURI, (uri) => {
    localStorage.setItem('dh_voice_uri', uri || '')
    loadVoices()
  })
  watch(pitch, (p) => localStorage.setItem('dh_pitch', String(p)))
  watch(rate, (r) => localStorage.setItem('dh_rate', String(r)))
  watch(enabled, (v) => localStorage.setItem('dh_speech_enabled', v ? '1' : '0'))
  watch(serverVoice, (v) => localStorage.setItem('dh_tts_server', v ? '1' : '0'))

  /** 接收 SSE 流式增量文本，完整句子入队并尝试播报 */
  const feed = (delta) => {
    if (!delta) return
    buffer += delta
    let idx
    while ((idx = buffer.search(TERMINATORS)) !== -1) {
      const sentence = buffer.slice(0, idx + 1).trim()
      buffer = buffer.slice(idx + 1)
      if (sentence.replace(MEANINGLESS, '')) queue.push(sentence)
    }
    pump()
  }

  /** 流结束时冲刷残余文本 */
  const finish = () => {
    const rest = buffer.trim()
    buffer = ''
    if (rest.replace(MEANINGLESS, '')) queue.push(rest)
    pump()
  }

  /** 直接朗读整段文本（用于「重播回答」） */
  const speak = (text) => {
    if (!text) return
    stop()
    ttsErrorReported = false
    let rest = String(text)
    let idx
    while ((idx = rest.search(TERMINATORS)) !== -1) {
      const s = rest.slice(0, idx + 1).trim()
      rest = rest.slice(idx + 1)
      if (s.replace(MEANINGLESS, '')) queue.push(s)
    }
    if (rest.trim().replace(MEANINGLESS, '')) queue.push(rest.trim())
    pump()
  }

  /** 清空看门狗 */
  const clearWatchdog = () => {
    if (watchdog) { clearTimeout(watchdog); watchdog = null }
  }

  /** 停止播报并清空队列（同时中断服务端播放） */
  const stop = () => {
    queue = []
    buffer = ''
    serverRun++ // 使在途的服务端异步播放全部失效
    releaseCache() // 连带丢弃在途/已缓存的预取音频
    if (audioEl) { try { audioEl.pause() } catch (e) { /* 忽略 */ } }
    releaseUrl()
    stopAnalyserMouth()
    if (pumpTimer) { clearTimeout(pumpTimer); pumpTimer = null }
    clearWatchdog()
    if (supported) {
      cancelledAt = Date.now()
      try { window.speechSynthesis.cancel() } catch (e) { /* 忽略 */ }
    }
    currentUtterance = null
    active = false
    speaking.value = false
    stopMouth()
    mouthLevel.value = 0
  }

  /** 注册队列排空回调（数字人据此切换情绪） */
  const onDrained = (cb) => { drainedCb = cb }
  /** 注册播报失败回调（中文提示，可选） */
  const onTtsError = (cb) => { ttsErrorCb = cb }

  /** 取出下一句话开始合成（服务端模式 / 本地模式分流） */
  const pump = () => {
    if (!enabled.value || active) return
    if (serverVoice.value) { serverPump(); return }
    if (!supported) return
    const sentence = queue.shift()
    if (!sentence) return
    active = true
    speaking.value = true
    boundaryIdx = -1
    sentenceStartedAt = Date.now()

    const u = new SpeechSynthesisUtterance(sentence)
    // 音色对象可能因浏览器刷新语音列表（onvoiceschanged）而失效，直接赋值会抛
    // "Failed to convert value to 'SpeechSynthesisVoice'" 并中断整段播报 →
    // 此处降级处理：先重解析一次，仍失败则回退系统默认音色，保证「能出声」。
    if (voice) {
      try {
        u.voice = voice
      } catch (e) {
        loadVoices()
        try { if (voice) u.voice = voice } catch (e2) { /* 回退默认音色 */ }
      }
    }
    u.lang = 'zh-CN'
    u.rate = rate.value
    u.pitch = pitch.value // 音调可调，偏高更贴合 IP 形象的卡通感
    currentUtterance = u     // 强引用防 GC
    let started = false
    let done = false

    /** 本条播报结束（正常结束或出错），推进队列 */
    const advance = () => {
      if (done) return
      done = true
      clearWatchdog()
      currentUtterance = null
      active = false
      stopMouth()
      mouthLevel.value = 0
      if (queue.length) {
        pump()
      } else {
        speaking.value = false
        if (drainedCb) drainedCb()
      }
    }

    u.onstart = () => {
      started = true
      clearWatchdog()
      startMouth(sentence)
    }
    u.onboundary = (e) => { if (typeof e.charIndex === 'number') boundaryIdx = e.charIndex }
    u.onend = advance
    u.onerror = (e) => {
      const kind = e && e.error
      // 在线音色（需访问境外合成服务）失败：提示一次，给出可操作建议
      if (!ttsErrorReported && ['network', 'synthesis-failed', 'not-allowed', 'audio-busy'].includes(kind)) {
        ttsErrorReported = true
        if (ttsErrorCb) ttsErrorCb(kind)
      }
      advance()
    }

    /** 真正调用合成（含 resume 补挂起 + 开始看门狗） */
    const doSpeak = () => {
      pumpTimer = null
      if (!active) return // 期间已被 stop()
      try { window.speechSynthesis.resume() } catch (e) { /* 忽略 */ }
      try {
        window.speechSynthesis.speak(u)
      } catch (e) {
        advance()
        return
      }
      watchdog = setTimeout(() => {
        if (started || !active) return
        // 仍未开声：多数是进入了 paused 静默态，补救一次
        try { window.speechSynthesis.resume() } catch (e) { /* 忽略 */ }
        watchdog = setTimeout(() => {
          if (!started && active) {
            try { window.speechSynthesis.cancel() } catch (e) { /* 忽略 */ }
            setTimeout(advance, 200)
          }
        }, 1500)
      }, START_TIMEOUT)
    }

    // Chrome 在 cancel() 之后立即 speak() 会吞掉语音 → 不足 CANCEL_GAP 则延迟合成
    const wait = Math.max(0, CANCEL_GAP - (Date.now() - cancelledAt))
    if (wait > 0) pumpTimer = setTimeout(doSpeak, wait)
    else doSpeak()
  }

  /** 元音类字符：对应大嘴型 */
  const VOWELISH = '啊阿哦噢喔呃额呢吗吧呀哪啦嘛哈咳哎唉嗯哼'

  /** 口型包络驱动：按真实朗读位置或时间估算推进 */
  const startMouth = (sentence) => {
    stopMouth()
    const len = sentence.length
    mouthTimer = setInterval(() => {
      const elapsed = Date.now() - sentenceStartedAt
      // 当前朗读到第几个字：boundary 优先，否则按 ~230ms/字（随语速缩放）估算
      const estIdx = Math.min(len - 1, Math.floor((elapsed / 230) * rate.value))
      const idx = boundaryIdx >= 0 ? Math.min(len - 1, boundaryIdx) : estIdx
      const ch = sentence[idx] || ''
      let amp = 0.35 + 0.45 * Math.abs(Math.sin(elapsed / 130)) + Math.random() * 0.2
      if (VOWELISH.includes(ch)) amp = 1
      else if (TERMINATORS.test(ch) || ch === '，' || ch === '、') amp = 0.1 // 标点处闭口气口
      mouthLevel.value = amp > 0.75 ? 2 : amp > 0.45 ? 1 : 0
    }, 90)
  }

  const stopMouth = () => {
    if (mouthTimer) { clearInterval(mouthTimer); mouthTimer = null }
  }

  // 关闭开关时立即停止播报
  watch(enabled, (v) => { if (!v) stop() })

  return {
    supported, enabled, speaking, mouthLevel, rate,
    voices, voiceURI, pitch, serverVoice,
    feed, finish, speak, stop, onDrained, onTtsError
  }
}
