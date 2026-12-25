<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowRight, Loader2 } from 'lucide-vue-next'
import { loginWithPassword } from '../../api/auth.js'

const route = useRoute()
const router = useRouter()

const phone = ref('15069840419')
const password = ref('Test1234')
const loading = ref(false)
const error = ref('')

async function onSubmit() {
  error.value = ''
  loading.value = true
  try {
    await loginWithPassword(phone.value.trim(), password.value)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/chat'
    await router.replace(redirect || '/chat')
  } catch (e) {
    error.value = e.message || '登录失败'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <section class="login">
    <div class="login__card">
      <p class="login__eyebrow">用户登录</p>
      <h1>进入织算</h1>
      <p class="login__lead">登录后可使用网页模型体验，余额与 API 共用。</p>

      <form class="login__form" @submit.prevent="onSubmit">
        <label>
          <span>手机号</span>
          <input v-model="phone" type="tel" autocomplete="username" required maxlength="20" />
        </label>
        <label>
          <span>密码</span>
          <input v-model="password" type="password" autocomplete="current-password" required />
        </label>
        <p v-if="error" class="login__error" role="alert">{{ error }}</p>
        <button type="submit" class="login__btn" :disabled="loading">
          <Loader2 v-if="loading" class="spin" :size="16" />
          <span>{{ loading ? '登录中…' : '登录' }}</span>
          <ArrowRight v-if="!loading" :size="16" />
        </button>
      </form>
    </div>
  </section>
</template>

<style scoped>
.login {
  min-height: calc(100vh - var(--zs-nav-h) - 80px);
  display: grid;
  place-items: center;
  padding: 48px 20px 80px;
  background:
    radial-gradient(720px 320px at 20% 0%, rgba(37, 99, 235, 0.1), transparent 60%),
    var(--zs-bg);
}

.login__card {
  width: min(420px, 100%);
  padding: 32px 28px;
  border-radius: var(--zs-radius-lg);
  background: var(--zs-surface);
  border: 1px solid var(--zs-border);
  box-shadow: var(--zs-shadow-card);
}

.login__eyebrow {
  margin: 0 0 8px;
  font-size: 0.78rem;
  font-weight: 700;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  color: var(--zs-accent);
}

h1 {
  margin: 0 0 8px;
  font-family: var(--zs-font-display);
  font-size: 1.75rem;
  font-weight: 800;
  letter-spacing: -0.03em;
  color: var(--zs-deep);
}

.login__lead {
  margin: 0 0 24px;
  font-size: 0.92rem;
  line-height: 1.55;
  color: var(--zs-text-muted);
}

.login__form {
  display: grid;
  gap: 14px;
}

label {
  display: grid;
  gap: 6px;
  font-size: 0.84rem;
  font-weight: 600;
  color: var(--zs-text-secondary);
}

input {
  height: 44px;
  padding: 0 12px;
  border-radius: var(--zs-radius-sm);
  border: 1px solid var(--zs-border);
  background: var(--zs-surface-subtle);
  font: inherit;
  color: var(--zs-text);
}

input:focus {
  outline: 2px solid rgba(37, 99, 235, 0.28);
  border-color: var(--zs-accent);
}

.login__error {
  margin: 0;
  font-size: 0.86rem;
  color: var(--zs-danger);
}

.login__btn {
  margin-top: 6px;
  height: 46px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  border: 0;
  border-radius: var(--zs-radius-sm);
  background: linear-gradient(135deg, var(--zs-accent-bright), var(--zs-accent-mid));
  color: #fff;
  font-weight: 700;
  cursor: pointer;
}

.login__btn:disabled {
  opacity: 0.7;
  cursor: wait;
}

.spin {
  animation: spin 0.9s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
