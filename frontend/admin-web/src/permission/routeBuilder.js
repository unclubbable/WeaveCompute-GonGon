import { resolveView } from './viewMap.js'

const TITLE_OVERRIDES = {
  '流水三栏': '调用流水',
}

/** 后端路由标题的展示映射（不改权限码、路径与组件）。 */
export function displayTitle(title) {
  const raw = String(title || '')
  return TITLE_OVERRIDES[raw] || raw
}

/**
 * 将后端 /api/admin/routers 树转为 vue-router 子路由（挂在 Layout 下）。
 */
export function buildRoutesFromRouters(routers = []) {
  const children = []
  for (const root of routers) {
    const kids = root.children || []
    for (const c of kids) {
      const loader = resolveView(c.component)
      if (!loader) continue
      const fullPath = normalizeChildPath(root.path, c.path)
      children.push({
        path: fullPath.replace(/^\//, ''),
        name: c.name,
        component: loader,
        meta: {
          title: displayTitle(c.meta?.title || c.name),
          rawTitle: c.meta?.title || c.name,
          perm: c.meta?.perm,
          component: c.component,
          userKind: c.meta?.userKind || null,
        },
      })
    }
  }
  return children
}

function normalizeChildPath(parentPath, childPath) {
  const p = String(parentPath || '').replace(/\/$/, '')
  const c = String(childPath || '').replace(/^\//, '')
  if (!p) return `/${c}`
  return `${p}/${c}`
}

/** 侧栏：父菜单 + 子项 */
export function buildMenusFromRouters(routers = []) {
  return (routers || []).map((root) => ({
    index: root.path,
    title: displayTitle(root.meta?.title || root.name),
    perm: root.meta?.perm,
    children: (root.children || []).map((c) => ({
      index: normalizeChildPath(root.path, c.path),
      title: displayTitle(c.meta?.title || c.name),
      perm: c.meta?.perm,
      component: c.component,
    })),
  }))
}

/**
 * 登录后 / 进入应用时的默认落点：
 * 模型模块优先「模型目录」；若当前账号没有目录权限，回落到 routers 顺序的第一个子路由。
 */
export function pickDefaultRoute(children = []) {
  if (!children.length) return null
  const catalog = children.find((c) => c.meta?.component === 'model/CatalogView' || c.name === 'ModelCatalog' || /(^|\/)catalog$/.test(c.path))
  return catalog || children[0]
}
