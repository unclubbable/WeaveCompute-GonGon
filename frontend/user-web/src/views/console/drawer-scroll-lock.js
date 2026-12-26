/** 抽屉 / 移动导航共用的 body 滚动锁（引用计数，支持叠加浮层）。 */
let lockCount = 0
let previousOverflow = ''
let previousPaddingRight = ''

function scrollbarWidth() {
  if (typeof window === 'undefined') return 0
  return Math.max(0, window.innerWidth - document.documentElement.clientWidth)
}

export function lockBodyScroll() {
  if (typeof document === 'undefined') return
  if (lockCount === 0) {
    previousOverflow = document.body.style.overflow
    previousPaddingRight = document.body.style.paddingRight
    const gap = scrollbarWidth()
    document.body.style.overflow = 'hidden'
    if (gap > 0) document.body.style.paddingRight = `${gap}px`
  }
  lockCount += 1
}

export function unlockBodyScroll() {
  if (typeof document === 'undefined') return
  if (lockCount <= 0) return
  lockCount -= 1
  if (lockCount === 0) {
    document.body.style.overflow = previousOverflow
    document.body.style.paddingRight = previousPaddingRight
    previousOverflow = ''
    previousPaddingRight = ''
  }
}
