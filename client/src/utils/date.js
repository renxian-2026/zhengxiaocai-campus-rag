/** 将日期格式化为 2026-11-02 */
export function formatDate(value) {
  if (!value) return ''
  return String(value).slice(0, 10)
}

/** 将日期时间格式化为 2026-11-02 17:25:17 */
export function formatDateTime(value) {
  if (!value) return ''
  const text = String(value).replace('T', ' ')
  return text.length >= 19 ? text.slice(0, 19) : text
}
