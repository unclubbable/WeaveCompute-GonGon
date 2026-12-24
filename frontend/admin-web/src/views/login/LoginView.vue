<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../../stores/auth.js'
import AppIcon from '../../components/AppIcon.vue'
import BrandLogo from '../../components/BrandLogo.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const loading = ref(false)
const form = reactive({
  phone: '',
  password: '',
})

async function submit() {
  if (!form.phone.trim() || !form.password) {
    ElMessage.warning('请输入手机号和密码')
    return
  }
  loading.value = true
  try {
    await auth.login(form.phone.trim(), form.password)
    ElMessage.success('登录成功')
    const raw = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    const target = raw && raw.startsWith('/') && !raw.startsWith('/login') ? raw : '/'
    router.replace(target)
  } catch (e) {
    ElMessage.error(e?.message || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <main class="login-card">
      <BrandLogo />
      <div class="login-heading">
        <h1>登录管理中台</h1>
        <p>WeaveCompute 管理端</p>
      </div>
      <form class="login-form" @submit.prevent="submit">
        <label class="field">
          <span>手机号</span>
          <div class="field__control">
            <AppIcon name="user" :size="15" />
            <input v-model="form.phone" type="tel" autocomplete="username" placeholder="管理员手机号" />
          </div>
        </label>
        <label class="field">
          <span>密码</span>
          <div class="field__control">
            <AppIcon name="shield" :size="15" />
            <input v-model="form.password" type="password" autocomplete="current-password" placeholder="密码" />
          </div>
        </label>
        <button type="submit" class="submit" :disabled="loading">{{ loading ? '登录中…' : '登录' }}</button>
      </form>
      <p class="login-foot">WeaveCompute · 管理中台</p>
    </main>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 24px;
  background: var(--zs-bg);
}
.login-card {
  width: min(384px, 100%);
  padding: 26px 26px 18px;
  border: 1px solid var(--zs-line);
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 22px 50px -34px rgba(12, 38, 78, 0.35);
}
.login-heading {
  margin: 24px 0 18px;
}
.login-heading h1 {
  margin: 0;
  color: var(--zs-ink);
  font-size: 22px;
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.35;
}
.login-heading p {
  margin: 4px 0 0;
  color: var(--zs-text-muted);
  font-size: 12.5px;
  line-height: 1.5;
}
.login-form {
  display: flex;
  flex-direction: column;
  gap: 13px;
}
.field {
  display: flex;
  flex-direction: column;
  gap: 5px;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.5;
}
.field__control {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 38px;
  padding: 0 11px;
  border: 1px solid var(--zs-line);
  border-radius: 9px;
  background: #fbfdff;
  color: var(--zs-text-muted);
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}
.field__control:focus-within {
  border-color: var(--zs-accent);
  box-shadow: 0 0 0 3px rgba(29, 99, 255, 0.1);
}
.field__control input {
  flex: 1;
  min-width: 0;
  height: 100%;
  border: 0;
  outline: 0;
  background: transparent;
  color: var(--zs-ink);
  font-size: 13.5px;
}
.field__control input::placeholder {
  color: #4f6b8c;
}
.submit {
  height: 38px;
  margin-top: 4px;
  border: 0;
  border-radius: 9px;
  background: var(--zs-accent);
  color: #fff;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.15s ease;
}
.submit:hover {
  background: var(--zs-accent-deep);
}
.submit:disabled {
  opacity: 0.65;
  cursor: default;
}
.login-foot {
  margin: 18px 0 0;
  padding-top: 13px;
  border-top: 1px solid var(--zs-line-soft);
  color: var(--zs-text-muted);
  font-size: 11.5px;
  text-align: center;
  line-height: 1.5;
}
</style>
