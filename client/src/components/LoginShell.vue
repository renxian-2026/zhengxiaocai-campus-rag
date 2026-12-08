<template>
  <div class="login-page" :class="`v-${variant}`">
    <!-- 左区：品牌主视觉（郑小财形象 + 价值主张），单一品牌色，不再用实景照片遮罩 -->
    <section class="login-left">
      <div class="left-grid" aria-hidden="true"></div>

      <div class="left-copy">
        <div class="brand-line">
          <div class="ip-figure">
            <img class="ip-logo" src="/digital-human/zhengcai_logo.png" alt="郑小财 Logo" draggable="false" />
          </div>
          <div class="brand-text">
            <div class="brand-name">郑小财</div>
            <div class="brand-sub">郑州财经学院 · 校园数字人</div>
          </div>
        </div>

        <h1 class="main-title">{{ title }}</h1>
        <p v-if="subtitle" class="sub-title">{{ subtitle }}</p>

        <ul class="feature-list">
          <li v-for="f in features" :key="f">
            <span class="feat-icon" aria-hidden="true">
              <svg viewBox="0 0 16 16" width="13" height="13">
                <path d="M2.6 8.6l3.1 3.1 7.7-8" fill="none" stroke="currentColor"
                      stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round" />
              </svg>
            </span>
            <span class="feat-text">{{ f }}</span>
          </li>
        </ul>
      </div>

      <div class="left-foot">© 郑州财经学院 · 校园智能问答助手</div>
    </section>

    <!-- 右区：表单 -->
    <section class="login-right">
      <div class="form-shell">
        <slot />
      </div>
    </section>
  </div>
</template>

<script setup>
/**
 * 登录页统一外壳。
 *
 * 设计依据《前端双端UI改进方案》方案 D：双端共用同一套视觉，
 * 仅通过徽标文案与强调色区分（学生端蓝+绿点缀 / 管理端纯深蓝），
 * 主色统一为郑小财 IP 的郑财蓝，去掉此前的彩虹渐变与实景照片遮罩。
 */
defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
  /** 价值点文案列表 */
  features: { type: Array, default: () => [] },
  /** 'student' | 'admin' */
  variant: { type: String, default: 'student' }
})
</script>

<style scoped>
.login-page {
  display: flex;
  min-height: 100vh;
  width: 100%;
  overflow: hidden;
  background: var(--bg-page);
}

/* ---------------- 左区 ---------------- */
.login-left {
  flex: 1;
  min-width: 0;
  position: relative;
  display: flex;
  align-items: center;
  justify-content: flex-start;
  overflow: hidden;
  background: linear-gradient(155deg, #12294A 0%, #1B3A63 48%, #2B5EA7 100%);
}
.v-student .login-left {
  background: linear-gradient(150deg, #17325A 0%, #2B5EA7 66%, #3D7A55 100%);
}
/* 极淡的斜向网格，替代原实景照片的质感，降低视觉噪音 */
.left-grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(255, 255, 255, .05) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, .05) 1px, transparent 1px);
  background-size: 44px 44px;
  mask-image: radial-gradient(ellipse at 34% 44%, #000 0%, transparent 78%);
  -webkit-mask-image: radial-gradient(ellipse at 34% 44%, #000 0%, transparent 78%);
  pointer-events: none;
}

.left-copy {
  position: relative;
  z-index: 1;
  padding: 0 64px;
  max-width: 620px;
}

/* 郑小财 Logo —— 玻璃拟态徽章承托，深色渐变上保持清晰对比与自然融合 */
.brand-line {
  display: flex;
  align-items: center;
  gap: 18px;
  margin-bottom: 34px;
}
.ip-figure {
  position: relative;
  width: 108px;
  height: 108px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 26px;
  background:
    linear-gradient(150deg, rgba(255, 255, 255, .96) 0%, rgba(244, 248, 255, .88) 60%, rgba(255, 255, 255, .94) 100%);
  -webkit-backdrop-filter: blur(10px);
  backdrop-filter: blur(10px);
  border: 1px solid rgba(255, 255, 255, .85);
  box-shadow:
    0 14px 34px rgba(8, 26, 56, .35),
    inset 0 1px 0 rgba(255, 255, 255, 1);
}
.ip-figure::after {
  /* 顶部高光弧线，强化玻璃质感 */
  content: '';
  position: absolute;
  left: 10%;
  right: 10%;
  top: 5%;
  height: 34%;
  border-radius: 50%;
  background: linear-gradient(180deg, rgba(255, 255, 255, .85), rgba(255, 255, 255, 0));
  pointer-events: none;
}
.ip-logo {
  position: relative;
  width: 74%;
  height: 74%;
  object-fit: contain;
  filter: drop-shadow(0 2px 5px rgba(30, 58, 110, .18));
}

.brand-name {
  font-size: 30px;
  font-weight: 800;
  color: #fff;
  letter-spacing: 4px;
  line-height: 1.1;
}
.brand-sub {
  margin-top: 6px;
  font-size: 13px;
  color: rgba(255, 255, 255, .68);
  letter-spacing: 1px;
}

.main-title {
  margin: 0 0 14px;
  font-size: 38px;
  line-height: 1.28;
  font-weight: 800;
  letter-spacing: 1px;
  color: #fff;
}
.sub-title {
  margin: 0 0 30px;
  font-size: 15px;
  line-height: 1.7;
  color: rgba(255, 255, 255, .74);
  max-width: 430px;
}

.feature-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 13px;
}
.feature-list li {
  display: flex;
  align-items: center;
  gap: 11px;
}
.feat-icon {
  width: 22px;
  height: 22px;
  flex-shrink: 0;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: rgba(255, 255, 255, .14);
  color: #A5DC6C;
}
.feat-text {
  font-size: 15px;
  color: rgba(255, 255, 255, .9);
  letter-spacing: .3px;
}

.left-foot {
  position: absolute;
  left: 64px;
  bottom: 26px;
  font-size: 12px;
  color: rgba(255, 255, 255, .40);
  letter-spacing: .5px;
}

/* ---------------- 右区 ---------------- */
.login-right {
  width: 560px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 32px;
  background: var(--bg-card);
  border-left: 1px solid var(--border-color-light);
  box-shadow: var(--shadow-3);
}
.form-shell { width: 420px; max-width: 100%; }

@media (max-width: 1100px) {
  .login-left { display: none; }
  .login-right { width: 100%; border-left: none; box-shadow: none; }
  .login-right { background: var(--bg-page); }
}
</style>
