<template>
  <div class="empty">
    <h2>暂无可用菜单</h2>
    <p>当前账号没有分配任何管理端菜单权限，请联系超级管理员开通。</p>
  </div>
</template>

<style scoped>
.empty {
  padding: 48px 24px;
  border: 1px solid var(--zs-line);
  border-radius: var(--zs-radius-card);
  background: #fff;
  text-align: center;
  color: var(--zs-text-muted);
}
h2 {
  margin: 0 0 8px;
  color: var(--zs-ink);
  font-size: 17px;
  font-weight: 600;
}
p {
  margin: 0;
  font-size: 12.5px;
}
</style>
