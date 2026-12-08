<template>
  <div class="dh-card" :class="{ bare }">
    <!-- 头部：形象名称（简洁模式隐藏） -->
    <div v-if="!bare" class="dh-head">
      <div class="dh-name">郑小财</div>
      <div class="dh-sub">郑州财经学院 · 校园数字人</div>
    </div>

    <!-- 舞台：three.js + @pixiv/three-vrm 渲染的 3D 数字人 -->
    <div class="dh-stage-wrap">
      <div ref="mount" class="dh-stage3d"></div>
      <!-- 状态呼吸光圈（简洁模式隐藏） -->
      <div v-if="!bare" class="dh-glow" :class="state"></div>
    </div>

    <!-- 状态胶囊（简洁模式隐藏） -->
    <div v-if="!bare" class="dh-status" :class="state">
      <span class="dot"></span>{{ statusText }}
    </div>

    <!-- 快捷操作（简洁模式隐藏）：语音播报/音色等设置已迁至 个人中心 → 3D数字人管理 -->
    <div v-if="!bare" class="dh-actions">
      <el-button size="small" :disabled="!speechSpeaking" @click="emit('stop')">停止播报</el-button>
      <el-button size="small" type="primary" plain :disabled="!canReplay" @click="emit('replay')">重播回答</el-button>
    </div>
  </div>
</template>

<script setup>
import { onMounted, onBeforeUnmount, ref, watch } from 'vue'
import * as THREE from 'three'
import { GLTFLoader } from 'three/examples/jsm/loaders/GLTFLoader.js'
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js'
import { VRMLoaderPlugin, VRMUtils } from '@pixiv/three-vrm'
import { VRMAnimationLoaderPlugin, createVRMAnimationClip } from '@pixiv/three-vrm-animation'

/**
 * 3D 数字人组件（VRM 方案），IP 形象「郑小财」。2026-11-03 重构。
 *
 * 渲染与交互方案移植自开源项目 Amica（https://github.com/semperai/amica，MIT 协议）：
 * - @pixiv/three-vrm 加载 VRM 模型（当前用 Amica 自带的 VRoid AvatarSample_A，可随时换成
 *   VRoid Studio 自制的校方专属形象，替换 public/digital-human/vrm/avatar.vrm 即可）；
 * - 待机/打招呼动画用 VRMA 格式（idle_loop.vrma / greeting.vrma，来自 Amica）；
 *   2026-11-24 扩充动作库：Thinking/LookAround/Relax/Goodbye/Clapping/Blush/
 *   Sleepy/Surprised 八条 VRMA（来源 tk256ailab/vrm-viewer，MIT 协议），
 *   状态驱动（思考/聆听/疑惑/挥手/鼓掌）+ 待机随机小动作，消除呆感；
 * - 自动眨眼逻辑参照 Amica 的 AutoBlink（emoteController）；
 * - 口型同步：由父组件语音引擎（useDigitalSpeech）的 mouthLevel 包络（0/1/2 三档）
 *   驱动 VRM 的「aa」口型表情并做平滑过渡；
 * - 情绪：dhState（idle/speaking/thinking/listening/wave/happy/confused）映射到
 *   VRM 表情预设与动画切换（wave/happy 播 greeting 挥手动画后自动回待机）；
 * - 微表情（2026-11-24 第三步）：①自然眨眼——随机 2~6s 间隔 + 偶发连眨两次 +
 *   平滑过渡；②视线微动——lookAt 目标在镜头附近小幅扫视，思考时目光大幅
 *   「想事情」后飘回；③表情渐变——情绪表情按权重淡入淡出，播报时叠加极淡
 *   「放松」底色避免面瘫感；④身体微动——仅保留 spine 呼吸起伏
 *   （头部微动已按用户反馈移除，叠加易出现「摇头/仰头」怪动作）。
 *
 * 交互性：OrbitControls 支持鼠标拖拽环绕、滚轮缩放（限制范围），视线自动看向镜头。
 */

const props = defineProps({
  state: { type: String, default: 'idle' },
  mouth: { type: Number, default: 0 },
  statusText: { type: String, default: '待机中' },
  speechSpeaking: { type: Boolean, default: false },
  canReplay: { type: Boolean, default: false },
  /** 简洁模式：只渲染 3D 人物，隐藏名称/状态/操作（悬浮球态使用） */
  bare: { type: Boolean, default: false }
})
const emit = defineEmits(['stop', 'replay'])

/* ==================== 资源路径 ==================== */
const VRM_URL = '/digital-human/vrm/avatar.vrm'
const IDLE_URL = '/digital-human/vrm/idle_loop.vrma'
const GREETING_URL = '/digital-human/vrm/greeting.vrma'

/* ==================== 扩充动作库 ====================
 * 来源 tk256ailab/vrm-viewer（GitHub，MIT 协议），VRMA 格式。
 * 循环型（随状态持续播放）：thinking 思考 / lookAround 张望 / relax 放松聆听；
 * 单次型（播完自动回待机）：goodbye 挥手 / clapping 鼓掌 / blush 害羞 /
 * sleepy 困倦 / surprised 惊讶。blush+sleepy+lookAround 兼作待机小动作池，
 * 空闲 15~27 秒随机触发一次，消除「站桩呆感」。 */
const GESTURE_URLS = {
  thinking: '/digital-human/vrm/animations/Thinking.vrma',
  lookAround: '/digital-human/vrm/animations/LookAround.vrma',
  relax: '/digital-human/vrm/animations/Relax.vrma',
  goodbye: '/digital-human/vrm/animations/Goodbye.vrma',
  clapping: '/digital-human/vrm/animations/Clapping.vrma',
  blush: '/digital-human/vrm/animations/Blush.vrma',
  sleepy: '/digital-human/vrm/animations/Sleepy.vrma',
  surprised: '/digital-human/vrm/animations/Surprised.vrma'
}
const LOOP_GESTURES = ['thinking', 'lookAround', 'relax']
/* 待机小动作池（2026-11-24 精简）：去掉 sleepy（仰头拉伸幅度大，易被误读为
 * 「摇头/仰头」怪动作），只留 blush/lookAround，触发间隔放宽到 25~40 秒 */
const FIDGET_POOL = ['blush', 'lookAround']

/* ==================== 眨眼常量（参照 Amica emoteConstants，间隔随机化） ==================== */
const BLINK_CLOSE_MAX = 0.12   // 闭眼时长（秒）
const BLINK_MIN_GAP = 2        // 两次眨眼最小间隔（秒）
const BLINK_MAX_GAP = 6        // 两次眨眼最大间隔（秒）
const BLINK_DOUBLE_RATE = 0.22 // 偶发「连眨两次」的概率

/* ==================== 口型三档 → aa 表情强度 ==================== */
const MOUTH_TARGET = [0, 0.5, 0.9]

/* ==================== dhState → VRM 表情预设 ==================== */
const STATE_EXPRESSION = {
  happy: ['happy', 0.7],
  wave: ['happy', 0.5],
  confused: ['surprised', 0.6],
  listening: ['relaxed', 0.4],
  thinking: ['neutral', 0],
  speaking: ['neutral', 0],
  idle: ['neutral', 0]
}

const mount = ref(null)
let renderer = null
let scene = null
let camera = null
let controls = null
let clock = null
let raf = null
let disposed = false

/* 模型包围盒（加载后测量，用于全身取景） */
const fitCenter = new THREE.Vector3(0, 0.8, 0)
const fitSize = new THREE.Vector3(0, 1.5, 0)

let vrm = null
let mixer = null
let idleAction = null
let greetingAction = null
let currentAction = null
/** 扩充动作库：name → AnimationAction（后台异步预载） */
const gestureActions = {}
/* 待机小动作计时：累计空闲时长，到点随机触发一个小动作 */
let idleClock = 0
let nextFidget = 18

/* ======== 微表情状态（2026-11-24 第三步新增） ======== */
/* 眨眼：随机间隔 + 偶发双眨 + 闭/开平滑过渡（替代原固定 5 秒瞬变） */
let blinkPhase = 'open'     // open 睁眼等待 | close 闭眼中
let blinkTimer = 1.5        // 距下次状态切换的秒数
let blinkValue = 0          // 当前眨眼权重（平滑值 0~1）
let doubleBlink = false     // 本次是否处于「连眨两次」的第二眨
/* 情绪表情平滑权重：preset → { cur 当前值, target 目标值 }，支持淡入淡出 */
const exprWeights = new Map()
let speakBase = 0           // 播报时叠加的一层极淡「放松」底色，避免面瘫感
/* 视线微动（saccade）：视线目标点在镜头附近小幅跳动，思考时大幅「想事情」 */
const lookTargetNode = new THREE.Object3D()  // lookAt 的实际目标节点（挂在场景里）
const lookSaccade = new THREE.Vector3()      // 当前扫视偏移
const saccadeDesired = new THREE.Vector3()   // 扫视目标点（镜头位置 + 偏移）
let saccadeTimer = 1.5       // 距下一次视线跳动的秒数

/* 口型平滑 */
let mouthCurrent = 0

/** 初始化 three 场景、相机、灯光与渲染器 */
const initScene = () => {
  const el = mount.value
  if (!el) return
  const w = el.clientWidth || 300
  const h = el.clientHeight || 340

  scene = new THREE.Scene()

  // 视线目标节点：微表情系统会驱动它在镜头附近做扫视微动（见 tick）
  lookTargetNode.position.set(0, fitCenter.y, 3)
  scene.add(lookTargetNode)

  // 相机：初始先给一个远机位，模型加载完成后按包围盒精确取景（frameCamera）
  camera = new THREE.PerspectiveCamera(25, w / h, 0.1, 50)
  camera.position.set(0, fitCenter.y, 4)

  // 灯光：MToon 材质偏好强环境光（数值参照 Amica viewer.ts）
  const dirLight = new THREE.DirectionalLight(0xffffff, 0.6)
  dirLight.position.set(1, 1, 1).normalize()
  scene.add(dirLight)
  scene.add(new THREE.AmbientLight(0xffffff, 2))

  renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true })
  renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2))
  renderer.setSize(w, h)
  // MToon 渲染规范：SRGB 输出 + 无色调映射（避免动漫材质发灰）
  renderer.outputColorSpace = THREE.SRGBColorSpace
  renderer.toneMapping = THREE.NoToneMapping
  el.appendChild(renderer.domElement)

  // 轨道控制器：可拖拽环绕/滚轮缩放（限制范围防穿模，具体范围在 frameCamera 中按机位设定）
  controls = new OrbitControls(camera, renderer.domElement)
  controls.enablePan = false
  controls.target.set(fitCenter.x, fitCenter.y, fitCenter.z)
  controls.minPolarAngle = Math.PI * 0.25
  controls.maxPolarAngle = Math.PI * 0.62
  controls.update()

  clock = new THREE.Clock()
  raf = requestAnimationFrame(tick)
}

/**
 * 全身取景：按模型真实姿态包围盒与容器纵横比计算相机距离与水平偏移，
 * 原则「先保证完整、再向外侧偏」——任何面板尺寸下人物都不会被裁切。
 */
const frameCamera = () => {
  if (!camera || !controls || !mount.value) return
  const w = mount.value.clientWidth || 300
  const h = mount.value.clientHeight || 340
  const aspect = Math.max(0.15, w / h)
  const vFov = THREE.MathUtils.degToRad(camera.fov)
  // 垂直约束（身高）与水平约束（真实站姿宽度，含裙摆/头发）取更严的一个；
  // 余量 4% 让人物尽量占满面板
  const distH = (fitSize.y / 2) / Math.tan(vFov / 2)
  const distW = (fitSize.x / 2 + 0.05) / (Math.tan(vFov / 2) * aspect)
  const dist = Math.min(Math.max(distH, distW) * 1.04, 12)
  const visW = 2 * dist * Math.tan(vFov / 2) * aspect
  // 水平偏移：向面板外侧（右）偏，但上限为两侧余量的 90%，
  // 确保偏移后人物仍完整落在画面内；简洁模式（悬浮球/预览小窗）居中不偏移
  const slack = Math.max(0, visW - fitSize.x)
  const dx = props.bare ? 0 : Math.min(visW * 0.2, slack / 2 * 0.9)
  camera.position.set(-dx, fitCenter.y, dist)
  camera.aspect = aspect
  camera.updateProjectionMatrix()
  controls.target.set(fitCenter.x - dx, fitCenter.y, fitCenter.z)
  controls.minDistance = dist * 0.55
  controls.maxDistance = dist * 2
  controls.update()
}

/** 加载 VRM 模型与 VRMA 动画 */
const loadModel = async () => {
  const loader = new GLTFLoader()
  loader.register((parser) => new VRMLoaderPlugin(parser))
  loader.register((parser) => new VRMAnimationLoaderPlugin(parser))

  try {
    const gltf = await loader.loadAsync(VRM_URL)
    if (disposed) return
    vrm = gltf.userData.vrm
    VRMUtils.removeUnnecessaryVertices(gltf.scene)
    VRMUtils.removeUnnecessaryJoints(gltf.scene)

    // VRM 0.x 模型默认背对镜头，转 180°（参照 Amica model.ts）
    if (vrm.meta?.metaVersion === '0') vrm.scene.rotation.y = Math.PI
    vrm.scene.traverse((obj) => { obj.frustumCulled = false })

    // 视线看向镜头（经 lookTarget 节点中转，微表情系统在其周围做扫视微动）
    lookTargetNode.position.copy(camera.position)
    if (vrm.lookAt) vrm.lookAt.target = lookTargetNode

    // 恢复当前状态表情：组件挂载时 vrm 尚未就绪，watch 首次触发会被忽略
    {
      const [preset, value] = STATE_EXPRESSION[props.state] || ['neutral', 0]
      applyExpression(preset, value)
    }

    mixer = new THREE.AnimationMixer(vrm.scene)

    // 待机动画（呼吸/重心微动，循环）
    // 注意：@pixiv/three-vrm-animation 返回的是 VRMAnimation 对象，
    // 必须先用 createVRMAnimationClip(vrmAnimation, vrm) 转成 AnimationClip
    // 才能交给 mixer（2026-11-03 修复：直接传 VRMAnimation 会抛异常导致模型不显示）
    const idleGltf = await loader.loadAsync(IDLE_URL)
    const idleAnim = idleGltf.userData.vrmAnimations?.[0]
    if (idleAnim) {
      idleAction = mixer.clipAction(createVRMAnimationClip(idleAnim, vrm))
      idleAction.play()
      currentAction = idleAction
    }
    // 打招呼动画（预加载，单次播放）
    const greetGltf = await loader.loadAsync(GREETING_URL)
    const greetAnim = greetGltf.userData.vrmAnimations?.[0]
    if (greetAnim) {
      greetingAction = mixer.clipAction(createVRMAnimationClip(greetAnim, vrm))
      greetingAction.loop = THREE.LoopOnce
      greetingAction.clampWhenFinished = true
    }

    scene.add(vrm.scene)

    // 先按 T-pose 包围盒给一个初始取景
    const box = new THREE.Box3().setFromObject(vrm.scene)
    box.getSize(fitSize)
    box.getCenter(fitCenter)

    // 待机动画播起来后（手臂自然下垂），按真实姿态重新测量一次：
    // T-pose 几何横向远大于站姿，按它算会把相机推得过远/偏移失真。
    // SkinnedMesh.computeBoundingBox() 会计入当前骨骼姿态，得到真实站姿宽度。
    setTimeout(() => {
      if (disposed || !vrm) return
      const posed = new THREE.Box3()
      let first = true
      vrm.scene.updateMatrixWorld(true)
      vrm.scene.traverse((o) => {
        if (!o.isMesh) return
        let b
        if (o.isSkinnedMesh && o.computeBoundingBox) {
          o.computeBoundingBox()
          b = o.boundingBox.clone().applyMatrix4(o.matrixWorld)
        } else {
          b = new THREE.Box3().setFromObject(o)
        }
        if (first) { posed.copy(b); first = false } else posed.union(b)
      })
      if (!first) {
        posed.getSize(fitSize)
        posed.getCenter(fitCenter)
        frameCamera()
      }
    }, 400)

    // 动画播完后自动回待机（单次型动作共用）
    mixer.addEventListener('finished', () => {
      if (currentAction !== idleAction && idleAction) {
        currentAction?.fadeOut(0.5)
        idleAction.reset().fadeIn(0.5).play()
        currentAction = idleAction
      }
    })

    // 后台预载扩充动作库（不阻塞首屏显示；单条失败只告警不影响其余）
    for (const [name, url] of Object.entries(GESTURE_URLS)) {
      try {
        const g = await loader.loadAsync(url)
        if (disposed) return
        const anim = g.userData.vrmAnimations?.[0]
        if (anim) gestureActions[name] = mixer.clipAction(createVRMAnimationClip(anim, vrm))
      } catch (e) {
        console.warn('[数字人] 动作加载失败:', name, e)
      }
    }
  } catch (err) {
    console.error('[数字人] VRM 加载失败:', err)
  }
}

/** 切换动作（淡入淡出，参照 Amica Model.fadeToAction） */
const fadeToAction = (destAction, duration) => {
  if (!destAction || destAction === currentAction) return
  currentAction?.fadeOut(duration)
  currentAction = destAction
  destAction.reset().fadeIn(duration).play()
}

/** 播放循环型状态动作（思考/张望/聆听：随状态持续，状态解除后回待机） */
const startLoopGesture = (name) => {
  const a = gestureActions[name]
  if (!a || a === currentAction) return
  a.loop = THREE.LoopRepeat
  fadeToAction(a, 0.5)
}

/** 播放单次型动作（挥手/鼓掌/小动作：播完由 mixer finished 自动回待机） */
const playOnceGesture = (name) => {
  const a = gestureActions[name]
  if (!a) return
  a.loop = THREE.LoopOnce
  a.clampWhenFinished = false
  if (a === currentAction) a.reset().play()
  else fadeToAction(a, 0.4)
}

/** 状态 → 动作映射（与 STATE_EXPRESSION 表情映射并行生效） */
const playStateGesture = (s) => {
  if (!mixer) return
  if (s === 'thinking') return startLoopGesture('thinking')
  if (s === 'listening') return startLoopGesture('relax')
  if (s === 'confused') return startLoopGesture('lookAround')
  if (s === 'wave') return gestureActions.goodbye ? playOnceGesture('goodbye') : playOnceGreeting()
  if (s === 'happy') return gestureActions.clapping ? playOnceGesture('clapping') : playOnceGreeting()
  // speaking / idle：回待机循环
  if (currentAction !== idleAction && idleAction) fadeToAction(idleAction, 0.5)
}
/** 兜底：动作库尚未加载完时用原有 greeting 动画 */
const playOnceGreeting = () => {
  if (greetingAction) {
    greetingAction.loop = THREE.LoopOnce
    greetingAction.clampWhenFinished = false
    fadeToAction(greetingAction, 0.4)
  }
}

/**
 * 设置目标表情（微表情版）：只登记目标值，实际数值由 tick 逐帧平滑过渡——
 * 新表情淡入、旧表情淡出，避免表情瞬变。旧表情权重归零后自动清除。
 */
const applyExpression = (preset, value) => {
  for (const [n, s] of exprWeights) {
    if (n !== preset) s.target = 0
  }
  const slot = exprWeights.get(preset)
  if (slot) slot.target = value
  else exprWeights.set(preset, { cur: 0, target: value })
}

/** 每帧渲染：微表情（眨眼/视线微动/表情渐变/身体微动）+ 口型平滑 + 动画更新 */
const tick = () => {
  if (disposed) return
  raf = requestAnimationFrame(tick)
  const delta = clock.getDelta()
  const em = vrm?.expressionManager

  // —— 口型：向目标档位平滑过渡，说话时保留部分表情权重。
  // mouth 支持连续值 0~2（服务端模式为音频实测能量）：整数位对应三档基准，
  // 小数位在相邻两档之间线性插值，本地模式的三档整数输入行为不变
  if (em) {
    const m = Math.max(0, Math.min(2, Number(props.mouth) || 0))
    const li = Math.floor(m)
    const lf = m - li
    const base = MOUTH_TARGET[li] ?? 0
    const next = MOUTH_TARGET[li + 1] ?? 0
    const target = base + (next - base) * lf
    mouthCurrent += (target - mouthCurrent) * Math.min(1, delta * 14)
    em.setValue('aa', mouthCurrent)
  }

  /* ======== 微表情① 自然眨眼：随机 2~6 秒间隔 + 偶发连眨两次 + 平滑过渡 ======== */
  let blinkTarget = 0
  blinkTimer -= delta
  if (blinkPhase === 'open') {
    if (blinkTimer <= 0) { blinkPhase = 'close'; blinkTimer = BLINK_CLOSE_MAX }
  } else { // close：闭眼中
    blinkTarget = 1
    if (blinkTimer <= 0) {
      if (!doubleBlink && Math.random() < BLINK_DOUBLE_RATE) {
        doubleBlink = true          // 连眨两次：极短睁开后再闭一次
        blinkPhase = 'open'
        blinkTimer = 0.09
      } else {
        doubleBlink = false
        blinkPhase = 'open'
        blinkTimer = BLINK_MIN_GAP + Math.random() * (BLINK_MAX_GAP - BLINK_MIN_GAP)
      }
    }
  }
  blinkValue += (blinkTarget - blinkValue) * Math.min(1, delta * 22)
  if (em) em.setValue('blink', blinkValue)

  /* ======== 微表情② 视线微动（saccade）：真人视线并非死盯镜头， ========
   * 每隔 1.6~4 秒小幅跳动一次；思考状态下偏移加大、驻留更久，
   * 呈现「眼珠转动想事情」的效果，随后视线自然飘回镜头。 */
  saccadeTimer -= delta
  if (saccadeTimer <= 0) {
    const away = props.state === 'thinking'
    const range = away ? 0.65 : 0.16
    lookSaccade.set((Math.random() * 2 - 1) * range, (Math.random() * 2 - 1) * range * 0.5, 0)
    saccadeTimer = (away ? 2 : 1.6) + Math.random() * (away ? 2.6 : 2.4)
  }
  if (camera) {
    saccadeDesired.copy(camera.position).add(lookSaccade)
    lookTargetNode.position.lerp(saccadeDesired, Math.min(1, delta * 6))
  }

  /* ======== 微表情③ 情绪表情平滑淡入淡出（权重逐帧过渡，支持叠加） ======== */
  if (em) {
    for (const [name, s] of exprWeights) {
      s.cur += (s.target - s.cur) * Math.min(1, delta * 5)
      if (s.target === 0 && s.cur < 0.02) {
        em.setValue(name, 0)
        exprWeights.delete(name)
      } else {
        em.setValue(name, s.cur)
      }
    }
    // 播报时叠加一层极淡的「放松」底色，让说话中的面部不至僵硬
    const speakBaseTarget = props.state === 'speaking' && mouthCurrent > 0.03 ? 0.16 : 0
    speakBase += (speakBaseTarget - speakBase) * Math.min(1, delta * 4)
    const relaxedTotal = speakBase + (exprWeights.get('relaxed')?.cur || 0)
    if (relaxedTotal > 0.01) em.setValue('relaxed', relaxedTotal)
  }

  // 待机小动作：空闲 25~40 秒随机害羞/张望一次（频率已按反馈降低）
  if (props.state === 'idle' && currentAction === idleAction) {
    idleClock += delta
    if (idleClock >= nextFidget) {
      idleClock = 0
      nextFidget = 25 + Math.random() * 15
      const pool = FIDGET_POOL.filter((n) => gestureActions[n])
      if (pool.length) playOnceGesture(pool[Math.floor(Math.random() * pool.length)])
    }
  } else {
    idleClock = 0
  }

  mixer?.update(delta)

  /* ======== 微表情④ 身体微动叠加层 ========
   * 动画 mixer 每帧都会按剪辑重置骨骼姿态，因此必须在 mixer.update
   * 之后、render 之前叠加微小旋转才能生效（下一帧 mixer 会再次复位）。
   * 只保留 spine 的呼吸起伏；头部微动（侧倾/说话点头）已按反馈移除——
   * 叠加幅度稍大就会出现明显的「摇头/仰头」怪动作。 */
  if (vrm) {
    const t = clock.elapsedTime
    const spine = vrm.humanoid?.getNormalizedBoneNode('spine')
    if (spine) {
      spine.rotation.x += Math.sin(t * 1.4) * 0.012          // 呼吸起伏
    }
  }

  vrm?.update(delta)
  controls?.update()
  renderer.render(scene, camera)
}

/* 状态变化：切表情 + 切对应动作（循环型随状态持续 / 单次型播完回待机） */
watch(() => props.state, (s) => {
  const [preset, value] = STATE_EXPRESSION[s] || ['neutral', 0]
  applyExpression(preset, value)
  playStateGesture(s)
}, { immediate: true })

/** 响应容器尺寸变化：更新画面并重新全身取景 */
const onResize = () => {
  if (!renderer || !mount.value) return
  frameCamera()
  renderer.setSize(mount.value.clientWidth || 300, mount.value.clientHeight || 340)
}
let ro = null
if (typeof ResizeObserver !== 'undefined') {
  ro = new ResizeObserver(() => onResize())
}

onMounted(() => {
  initScene()
  loadModel()
  if (ro && mount.value) ro.observe(mount.value)
  window.addEventListener('resize', onResize)
})

onBeforeUnmount(() => {
  disposed = true
  if (raf) cancelAnimationFrame(raf)
  if (ro) ro.disconnect()
  window.removeEventListener('resize', onResize)
  if (vrm) VRMUtils.deepDispose(vrm.scene)
  controls?.dispose()
  if (renderer) {
    renderer.dispose()
    if (renderer.domElement && renderer.domElement.parentNode) {
      renderer.domElement.parentNode.removeChild(renderer.domElement)
    }
  }
  renderer = null
  scene = null
  camera = null
  controls = null
  vrm = null
  mixer = null
})
</script>

<style scoped>
/* 视觉容器沿用原 2D 组件：郑财蓝渐变 + 米白基底，保证双端风格统一 */
.dh-card {
  height: 100%;
  background: linear-gradient(180deg, #e9f2fc 0%, #f6f9fd 55%, #fbf6ec 100%);
  border-radius: 12px;
  border: 1px solid #cfe1f6;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 10px 10px 8px;
  overflow: hidden;
}

.dh-head { text-align: center; flex-shrink: 0; }
.dh-name { font-size: 15px; font-weight: 600; color: #2b5ea7; letter-spacing: 1px; line-height: 1.2; }
.dh-sub { margin-top: 1px; font-size: 11px; color: #7a93b8; line-height: 1.2; }

.dh-stage-wrap {
  position: relative;
  flex: 1;
  min-height: 0;
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
}
/* 舞台铺满弹性区域（不设高度上限），让人物尽量占满红框区域 */
.dh-stage3d {
  position: relative;
  width: 100%;
  height: 100%;
  min-height: 0;
  cursor: grab;
}
.dh-stage3d:active { cursor: grabbing; }
.dh-stage3d :deep(canvas) { display: block; width: 100% !important; height: 100% !important; }

/* 简洁模式（悬浮球态）：只显示人物，去掉卡片背景/边框/内边距，铺满容器 */
.dh-card.bare {
  background: transparent;
  border: none;
  border-radius: 0;
  padding: 0;
  justify-content: center;
}
.dh-card.bare .dh-stage-wrap { flex: 1; }
.dh-card.bare .dh-stage3d { max-height: none; min-height: 0; height: 100%; }

/* 状态呼吸光圈（沿用原配色语义） */
.dh-glow {
  position: absolute;
  bottom: 4px;
  left: 50%;
  transform: translateX(-50%);
  width: 62%;
  height: 14px;
  border-radius: 50%;
  background: radial-gradient(ellipse at center, rgba(124, 179, 66, 0.28) 0%, rgba(124, 179, 66, 0) 70%);
  transition: background 0.3s;
  pointer-events: none;
}
.dh-glow.speaking { background: radial-gradient(ellipse at center, rgba(43, 94, 167, 0.3) 0%, rgba(43, 94, 167, 0) 70%); }
.dh-glow.thinking { background: radial-gradient(ellipse at center, rgba(186, 117, 23, 0.3) 0%, rgba(186, 117, 23, 0) 70%); }
.dh-glow.happy, .dh-glow.wave { background: radial-gradient(ellipse at center, rgba(242, 201, 76, 0.4) 0%, rgba(242, 201, 76, 0) 70%); }

/* 状态胶囊（压缩版） */
.dh-status {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 5px;
  margin-top: 4px;
  padding: 2px 10px;
  border-radius: 999px;
  font-size: 11px;
  color: #5a6f8c;
  background: rgba(255, 255, 255, 0.7);
  border: 1px solid #e2ecf7;
}
.dh-status .dot { width: 6px; height: 6px; border-radius: 50%; background: #7cb342; }
.dh-status.speaking .dot { background: #2b5ea7; animation: pulse 0.9s infinite; }
.dh-status.thinking .dot { background: #ba7517; animation: pulse 0.9s infinite; }
.dh-status.confused .dot { background: #d97706; }
.dh-status.listening .dot { background: #e0533d; animation: pulse 0.7s infinite; }
@keyframes pulse { 0%, 100% { opacity: 1; } 50% { opacity: 0.35; } }

/* 快捷操作行：停止播报 / 重播回答（语音设置已迁至个人中心） */
.dh-actions {
  flex-shrink: 0;
  width: 100%;
  margin-top: 5px;
  display: flex;
  justify-content: flex-end;
  gap: 6px;
}
.dh-actions :deep(.el-button) { padding: 4px 10px; font-size: 11px; }
</style>
