import { onMounted, onUnmounted } from 'vue'

export function useReveal(rootSelector = '.reveal') {
  let observer

  onMounted(() => {
    const nodes = document.querySelectorAll(rootSelector)
    if (!nodes.length) return
    observer = new IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (entry.isIntersecting) {
            entry.target.classList.add('is-in')
            observer.unobserve(entry.target)
          }
        }
      },
      { threshold: 0.16, rootMargin: '0px 0px -8% 0px' }
    )
    nodes.forEach((n) => observer.observe(n))
  })

  onUnmounted(() => {
    if (observer) observer.disconnect()
  })
}
