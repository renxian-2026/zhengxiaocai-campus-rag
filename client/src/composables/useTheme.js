import { ref, computed } from 'vue'

/**
 * 主题（明/暗）管理。
 *
 * 实现思路：全站在 styles.css 的 :root 里定义同名令牌，暗色只需在
 * <html data-theme="dark"> 上覆盖一份同名变量，组件样式一行都不用改。
 * Element Plus 的调色板在 element-override.css 里做了同样的映射。
 */
const STORAGE_KEY = 'appTheme'

/** 当前主题：'light' | 'dark' */
const theme = ref('light')

const apply = (t) => {
  theme.value = t
  const el = document.documentElement
  if (t === 'dark') el.setAttribute('data-theme', 'dark')
  else el.removeAttribute('data-theme')
}

/** 应用启动时调用：优先用户选择，其次跟随系统 */
export function initTheme () {
  let saved = null
  try { saved = localStorage.getItem(STORAGE_KEY) } catch (e) { /* 隐私模式忽略 */ }
  if (saved === 'dark' || saved === 'light') {
    apply(saved)
    return
  }
  const preferDark = typeof window !== 'undefined' && window.matchMedia &&
    window.matchMedia('(prefers-color-scheme: dark)').matches
  apply(preferDark ? 'dark' : 'light')
}

export function useTheme () {
  const isDark = computed(() => theme.value === 'dark')

  const setTheme = (t) => {
    apply(t)
    try { localStorage.setItem(STORAGE_KEY, t) } catch (e) { /* 忽略 */ }
  }

  const toggleTheme = () => setTheme(isDark.value ? 'light' : 'dark')

  return { theme, isDark, setTheme, toggleTheme }
}
