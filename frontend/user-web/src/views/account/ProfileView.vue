<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Fingerprint, LogOut, Smartphone, UserRound } from 'lucide-vue-next'
import BrandLogo from '../../components/BrandLogo.vue'
import { clearSession, getUser } from '../../api/auth.js'
import { avatarLetter, displayNameOf } from '../console/console-agg.js'

const router = useRouter()
const user = ref(getUser())

const displayName = computed(() => displayNameOf(user.value))
const avatar = computed(() => avatarLetter(user.value))
const hasNickname = computed(() => Boolean(String(user.value?.nickname || '').trim()))

function onAuthChanged() {
  user.value = getUser()
}

function logout() {
  clearSession()
  router.push({ name: 'login' })
}

onMounted(() => window.addEventListener('zs-auth-changed', onAuthChanged))
onBeforeUnmount(() => window.removeEventListener('zs-auth-changed', onAuthChanged))
</script>

<template>
  <section class="pf uc-page">
    <header class="uc-head">
      <div class="uc-head__main">
        <p class="uc-eyebrow">账户 · 个人资料</p>
        <h1 class="uc-title">个人资料</h1>
        <p class="uc-lead">当前登录账号的基本信息与登录状态。</p>
      </div>
    </header>

    <div class="pf__grid">
      <!-- 身份卡 -->
      <section class="pf__idcard" aria-label="账号身份">
        <div class="pf__idtop">
          <BrandLogo :size="22" variant="dark" />
          <span class="pf__idtag">个人账户</span>
        </div>

        <div class="pf__avatar" aria-hidden="true">{{ avatar }}</div>
        <h2 class="pf__name">{{ displayName }}</h2>
        <p class="pf__uid">用户 ID <span class="tabular">#{{ user?.userId ?? '—' }}</span></p>

        <div class="pf__idfoot">
          <span class="pf__login-state">
            <span class="pf__login-dot" aria-hidden="true" />
            已登录
          </span>
          <span class="pf__idnote">织算控制台</span>
        </div>
      </section>

      <div class="pf__col">
        <!-- 账号字段 -->
        <section class="uc-panel pf__panel">
          <div class="uc-panel__head">
            <div class="uc-panel__heading">
              <h2 class="uc-panel__title">账号信息</h2>
              <span class="uc-panel__meta">来自当前登录账号</span>
            </div>
          </div>

          <dl class="pf__list">
            <div class="pf__row">
              <dt>
                <span class="pf__row-icon" aria-hidden="true"><Fingerprint :size="16" :stroke-width="1.8" /></span>
                <span>用户 ID</span>
              </dt>
              <dd class="tabular">{{ user?.userId ?? '—' }}</dd>
            </div>
            <div class="pf__row">
              <dt>
                <span class="pf__row-icon" aria-hidden="true"><UserRound :size="16" :stroke-width="1.8" /></span>
                <span>昵称</span>
              </dt>
              <dd>{{ hasNickname ? user?.nickname : '—' }}</dd>
            </div>
            <div class="pf__row">
              <dt>
                <span class="pf__row-icon" aria-hidden="true"><Smartphone :size="16" :stroke-width="1.8" /></span>
                <span>手机号</span>
              </dt>
              <dd class="tabular">{{ user?.phone || '—' }}</dd>
            </div>
          </dl>
        </section>

        <!-- 登录状态 -->
        <section class="uc-panel pf__panel pf__session">
          <div class="pf__session-copy">
            <h2 class="uc-panel__title">登录状态</h2>
            <p>当前设备已使用此账号登录。退出后需要重新登录才能访问控制台。</p>
          </div>
          <button type="button" class="uc-btn uc-btn--ghost uc-btn--sm pf__logout" @click="logout">
            <LogOut :size="15" :stroke-width="1.9" aria-hidden="true" />
            退出登录
          </button>
        </section>
      </div>
    </div>
  </section>
</template>

<style scoped>
.pf {
  padding-bottom: 8px;
}

.pf__grid {
  display: grid;
  grid-template-columns: minmax(0, 0.86fr) minmax(0, 1.14fr);
  gap: 16px;
  align-items: start;
  max-width: 1020px;
}

/* ---------------- Identity card ---------------- */
.pf__idcard {
  position: relative;
  min-width: 0;
  min-height: 300px;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  overflow: hidden;
  padding: 21px 24px 19px;
  border: 1px solid rgba(255, 255, 255, 0.14);
  border-radius: 22px;
  background:
    radial-gradient(120% 150% at 100% 0%, rgba(59, 130, 246, 0.48), transparent 56%),
    radial-gradient(85% 120% at 0% 100%, rgba(34, 211, 238, 0.14), transparent 62%),
    linear-gradient(140deg, #0c2145 0%, #0f2c5b 56%, #123c7c 100%);
  box-shadow: 0 26px 46px -30px rgba(9, 35, 80, 0.8), inset 0 1px 0 rgba(255, 255, 255, 0.12);
  color: #ffffff;
  isolation: isolate;
}

.pf__idcard::before {
  content: '';
  position: absolute;
  inset: 0;
  z-index: 0;
  background-image: repeating-linear-gradient(118deg, rgba(147, 197, 253, 0.14) 0 1px, transparent 1px 13px);
  mask-image: linear-gradient(90deg, transparent 26%, #000 100%);
  -webkit-mask-image: linear-gradient(90deg, transparent 26%, #000 100%);
  pointer-events: none;
}

.pf__idcard::after {
  content: '';
  position: absolute;
  top: -130px;
  right: -100px;
  z-index: 0;
  width: 280px;
  height: 280px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(96, 165, 250, 0.45) 0%, rgba(96, 165, 250, 0) 66%);
  pointer-events: none;
}

.pf__idcard > * {
  position: relative;
  z-index: 1;
}

.pf__idtop {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
}

.pf__idtag {
  padding: 3px 8px;
  border: 1px solid rgba(255, 255, 255, 0.13);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.07);
  color: #b9d4f8;
  font-size: 11px;
  font-weight: 600;
  line-height: 1.4;
}

.pf__avatar {
  display: grid;
  place-items: center;
  width: 68px;
  height: 68px;
  margin-top: 28px;
  border: 1px solid rgba(255, 255, 255, 0.24);
  border-radius: 22px;
  background: linear-gradient(140deg, rgba(255, 255, 255, 0.24) 0%, rgba(147, 197, 253, 0.2) 100%);
  color: #ffffff;
  font-family: var(--zs-font-display);
  font-size: 1.9rem;
  font-weight: 750;
  line-height: 1;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.28), 0 16px 30px -20px rgba(0, 0, 0, 0.5);
  backdrop-filter: blur(4px);
}

.pf__name {
  margin: 16px 0 0;
  max-width: 100%;
  color: #ffffff;
  font-family: var(--zs-font-display);
  font-size: clamp(1.35rem, 1.1rem + 0.8vw, 1.7rem);
  font-weight: 780;
  letter-spacing: -0.03em;
  line-height: 1.25;
  overflow-wrap: anywhere;
}

.pf__uid {
  margin: 6px 0 0;
  color: rgba(203, 224, 252, 0.72);
  font-size: 12px;
  line-height: 1.5;
}

.pf__uid span {
  font-family: var(--zs-font-mono);
}

.pf__idfoot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 12px;
  width: 100%;
  margin-top: auto;
  padding-top: 20px;
}

.pf__login-state {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #d7e9ff;
  font-size: 11.5px;
  font-weight: 600;
  line-height: 1.4;
}

.pf__login-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #4ade80;
  box-shadow: 0 0 0 3px rgba(74, 222, 128, 0.14);
}

.pf__idnote {
  color: rgba(203, 224, 252, 0.6);
  font-size: 11px;
  letter-spacing: 0.03em;
  line-height: 1.4;
}

/* ---------------- Info column ---------------- */
.pf__col {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-width: 0;
}

.pf__panel {
  padding: 19px 22px 20px;
}

.pf__list {
  margin: 0;
}

.pf__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px 18px;
  padding: 12px 0;
  border-top: 1px solid rgba(15, 23, 42, 0.06);
}

.pf__row:first-child {
  padding-top: 3px;
  border-top: 0;
}

.pf__row:last-child {
  padding-bottom: 1px;
}

.pf__row dt {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  color: #536b86;
  font-size: 12.5px;
  line-height: 1.5;
}

.pf__row-icon {
  display: inline-grid;
  place-items: center;
  width: 30px;
  height: 30px;
  border-radius: 9px;
  background: #eef5fe;
  color: #4b77b8;
}

.pf__row dd {
  margin: 0;
  min-width: 0;
  color: #153456;
  font-size: 13.5px;
  font-weight: 650;
  line-height: 1.5;
  text-align: right;
  overflow-wrap: anywhere;
}

.pf__row dd.tabular {
  font-family: var(--zs-font-mono);
  font-weight: 600;
}

.pf__session {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px 18px;
}

.pf__session-copy {
  min-width: 0;
  flex: 1 1 240px;
}

.pf__session-copy p {
  margin: 7px 0 0;
  color: #536b86;
  font-size: 12.5px;
  line-height: 1.65;
}

.pf__logout {
  flex: none;
  color: #b91c1c;
}

.pf__logout:hover {
  border-color: rgba(239, 68, 68, 0.25);
  background: #fef2f2;
  color: #b91c1c;
  box-shadow: none;
}

@media (max-width: 900px) {
  .pf__grid {
    grid-template-columns: minmax(0, 1fr);
    max-width: 620px;
  }

  .pf__idcard {
    min-height: 248px;
  }

  .pf__avatar {
    margin-top: 20px;
  }
}

@media (max-width: 640px) {
  .pf__idcard {
    min-height: 234px;
    padding: 17px 18px 16px;
    border-radius: 18px;
  }

  .pf__avatar {
    width: 58px;
    height: 58px;
    border-radius: 18px;
    font-size: 1.6rem;
  }

  .pf__name {
    margin-top: 13px;
  }

  .pf__panel {
    padding: 16px 15px 17px;
  }
}
</style>
