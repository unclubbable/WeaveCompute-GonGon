/**
 * 后端 routers.component → 前端视图。若依同款登记表。
 */
const modules = import.meta.glob('../views/**/*.vue')

export function resolveView(component) {
  if (!component || component === 'Layout') return null
  const key = `../views/${component}.vue`
  const loader = modules[key]
  if (!loader) {
    console.warn('[admin] 未登记视图组件:', component, key)
    return null
  }
  return loader
}
