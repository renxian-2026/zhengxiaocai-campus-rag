import { ref } from 'vue'

/**
 * 语音输入引擎（基于浏览器 Web Speech API SpeechRecognition，零成本、无需密钥）。
 *
 * 工作机制：
 * 1. start() 启动麦克风识别（zh-CN），interimResults 开启 ——
 *    识别过程中通过 onInterim 回调实时回传临时文本（边说边出字）。
 * 2. 一句话说完（浏览器端点检测）或手动 stop() 后，
 *    通过 onFinal 回调给出最终文本，由调用方发送给数字人。
 * 3. 识别错误（无麦克风权限/没听到声音等）统一走 onError 回调中文提示。
 *
 * 兼容性：Chrome / Edge 支持；Firefox、Safari 不支持（supported=false，界面隐藏入口）。
 *
 * ⚠️ 关键限制（2026-10-13 补充）：
 * Web Speech API 的识别**不是本地离线识别**，而是把音频上传到厂商服务端。
 *  - Chrome 上传至 Google 服务（speech.googleapis.com），国内网络不可达 →
 *    必然报 error='network'（即界面上的"语音识别服务网络异常"）。
 *  - Edge 走微软 Azure 语音服务，国内一般可达，因此**语音输入建议用 Edge**。
 * 因此本引擎做了三件事：network 错误静默自动重试一次 → 仍失败则按浏览器
 * 给出可操作的中文提示；并加 10 秒无结果看门狗，避免一直"聆听中"干等。
 */

/** 一次聆听内允许的静默自动重试次数（network 错误常为瞬态） */
const MAX_RETRY = 1
/** 启动后多久没有任何识别结果就判定为「没听到」（ms） */
const SILENCE_TIMEOUT = 10000

export function useSpeechInput () {
  const SR = typeof window !== 'undefined'
    && (window.SpeechRecognition || window.webkitSpeechRecognition)
  const supported = !!SR
  /** 是否正在聆听 */
  const listening = ref(false)

  let recog = null
  let finalText = ''
  let onInterimCb = null
  let onFinalCb = null
  let onErrorCb = null
  /** 本次聆听内的重试计数 */
  let retryCount = 0
  /** 是否收到过任何识别结果（含临时结果） */
  let gotResult = false
  /** 静默看门狗 */
  let silenceTimer = null

  /** 当前是否 Edge（Edge 的识别走微软服务，国内可用） */
  const isEdge = typeof navigator !== 'undefined' && /Edg\//.test(navigator.userAgent || '')

  /** 识别错误码 → 中文提示 */
  const ERROR_TIPS = {
    'not-allowed': '麦克风权限被拒绝，请在浏览器地址栏允许麦克风后重试',
    'service-not-allowed': '麦克风权限被拒绝，请在浏览器地址栏允许麦克风后重试',
    'no-speech': '没有听到声音，请靠近麦克风再试一次',
    'audio-capture': '未检测到麦克风设备，请检查设备连接',
    aborted: ''
  }

  /** network 错误的最终提示：区分浏览器，给出可操作建议 */
  const networkTip = () => isEdge
    ? '语音识别服务暂时连不上，请检查网络后重试'
    : '当前浏览器的语音识别需连接境外服务器，国内网络下常失败。建议改用 Edge 浏览器进行语音输入（识别服务在国内可达）'

  const clearSilence = () => {
    if (silenceTimer) { clearTimeout(silenceTimer); silenceTimer = null }
  }
  const armSilence = () => {
    clearSilence()
    silenceTimer = setTimeout(() => {
      if (!gotResult && listening.value) {
        // 一直没听到任何声音：主动收尾并提示
        if (onErrorCb) onErrorCb('没有听到声音，请靠近麦克风再试一次')
        cancel()
      }
    }, SILENCE_TIMEOUT)
  }

  /** 创建并绑定一个识别实例（内部复用） */
  const createRecog = () => {
    const r = new SR()
    r.lang = 'zh-CN'
    r.interimResults = true
    r.continuous = false
    r.maxAlternatives = 1
    return r
  }

  /** 开始聆听（已在聆听时先停再起，避免重复实例） */
  const start = () => {
    if (!supported) return false
    if (recog) { try { recog.abort() } catch (e) { /* 忽略 */ } }
    finalText = ''
    retryCount = 0
    gotResult = false
    listening.value = true

    /** 启动（或重启）识别实例 */
    const launch = () => {
      recog = createRecog()

      recog.onresult = (e) => {
        gotResult = true
        clearSilence()
        let interim = ''
        for (let i = e.resultIndex; i < e.results.length; i++) {
          const r = e.results[i]
          if (r.isFinal) finalText += r[0].transcript
          else interim += r[0].transcript
        }
        // 临时文本 = 已定稿 + 识别中片段，供输入框实时显示
        if (onInterimCb) onInterimCb(finalText + interim)
      }
      recog.onend = () => {
        clearSilence()
        listening.value = false
        recog = null
        const text = finalText.trim()
        finalText = ''
        if (text && onFinalCb) onFinalCb(text)
      }
      recog.onerror = (e) => {
        const kind = e && e.error
        // network 错误：静默自动重试一次（多为瞬态抖动）
        if (kind === 'network' && retryCount < MAX_RETRY) {
          retryCount++
          clearSilence()
          try { recog.abort() } catch (err) { /* 忽略 */ }
          recog = null
          setTimeout(() => {
            if (!listening.value) return
            try { launch(); armSilence() } catch (err) { /* 忽略 */ }
          }, 600)
          return
        }
        clearSilence()
        listening.value = false
        const tip = kind === 'network' ? networkTip() : ERROR_TIPS[kind]
        if (tip && onErrorCb) onErrorCb(tip)
      }

      try {
        recog.start()
        armSilence()
      } catch (err) {
        recog = null
        listening.value = false
        return false
      }
      return true
    }

    if (!launch()) return false
    return true
  }

  /** 结束聆听（保留已识别文本，走正常 onend 流程） */
  const stop = () => {
    clearSilence()
    if (recog) { try { recog.stop() } catch (e) { /* 忽略 */ } }
  }

  /** 取消聆听（丢弃已识别文本，不触发 onFinal） */
  const cancel = () => {
    clearSilence()
    finalText = ''
    if (recog) { try { recog.abort() } catch (e) { /* 忽略 */ } }
    listening.value = false
  }

  /** 注册回调：onInterim(实时文本) / onFinal(最终文本) / onError(中文提示) */
  const onInterim = (cb) => { onInterimCb = cb }
  const onFinal = (cb) => { onFinalCb = cb }
  const onError = (cb) => { onErrorCb = cb }

  return { supported, listening, start, stop, cancel, onInterim, onFinal, onError }
}
