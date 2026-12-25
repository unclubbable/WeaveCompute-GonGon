<script setup>
import { computed } from 'vue'
import AppIcon from '../AppIcon.vue'
import { chatBlockReason, isChatEligible } from '../../utils/catalogChat.js'

const props = defineProps({
  status: { type: Number, default: 0 },
  visibleC: { type: Number, default: 0 },
  chatEnabled: { type: Number, default: 0 },
})
const emit = defineEmits(['update:chatEnabled'])

const chatOn = computed({
  get: () => props.chatEnabled === 1,
  set: (value) => emit('update:chatEnabled', value ? 1 : 0),
})

const eligible = computed(() => isChatEligible({
  status: props.status,
  visibleC: props.visibleC,
  chatEnabled: props.chatEnabled,
}))

const blockReason = computed(() => chatBlockReason({
  status: props.status,
  visibleC: props.visibleC,
  chatEnabled: props.chatEnabled,
}))

const rules = computed(() => [
  { key: 'status', label: props.status === 1 ? '已上架' : '已下架', ok: props.status === 1 },
  { key: 'visibleC', label: props.visibleC === 1 ? 'C 端可见' : '未对 C 端可见', ok: props.visibleC === 1 },
  { key: 'chatEnabled', label: props.chatEnabled === 1 ? '已开启问答' : '未开启问答', ok: props.chatEnabled === 1 },
])
</script>

<template>
  <section class="qa-config" aria-labelledby="qaConfigTitle">
    <div class="qa-config__head">
      <div class="qa-config__copy">
        <h3 id="qaConfigTitle" class="qa-config__title">
          <AppIcon name="chat" :size="15" :stroke-width="1.8" />网页问答
        </h3>
        <p class="qa-config__desc">开启后用户可在 /chat 选择该模型；按实际用量从统一余额扣费。</p>
      </div>
      <div class="qa-config__switch">
        <el-switch v-model="chatOn" aria-label="开放网页问答" />
        <span class="qa-config__switch-text">{{ chatEnabled === 1 ? '开启' : '关闭' }}</span>
      </div>
    </div>

    <div class="qa-config__rule" role="group" aria-label="可问答条件">
      <span class="qa-config__rule-title">可问答条件</span>
      <span
        v-for="rule in rules"
        :key="rule.key"
        class="qa-config__check"
        :class="{ 'is-ok': rule.ok }"
      >
        <span class="qa-config__dot" aria-hidden="true" />{{ rule.label }}
      </span>
    </div>

    <div
      class="qa-config__preview"
      :class="eligible ? 'is-ok' : 'is-blocked'"
      role="status"
      aria-live="polite"
    >
      <span class="qa-config__dot" aria-hidden="true" />
      <span>{{ eligible ? '当前可问答' : `当前不可问答 · ${blockReason}` }}</span>
    </div>

    <p class="qa-config__effect">保存后目录缓存失效，用户端 /chat 下次拉取模型列表时生效。</p>
  </section>
</template>

<style scoped>
.qa-config {
  overflow: hidden;
  border: 1px solid #d8e5f4;
  border-radius: 12px;
  background: #fff;
}
.qa-config__head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 16px;
  padding: 12px 14px 11px;
  background: #f8fbff;
}
.qa-config__copy {
  flex: 1 1 260px;
  min-width: 0;
}
.qa-config__title {
  display: flex;
  align-items: center;
  gap: 6px;
  margin: 0;
  color: var(--zs-ink);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.45;
}
.qa-config__title .app-icon {
  color: #2f5f9e;
}
.qa-config__desc {
  margin: 4px 0 0;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.6;
}
.qa-config__switch {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  flex: none;
  min-height: 22px;
}
.qa-config__switch-text {
  min-width: 24px;
  color: var(--zs-text);
  font-size: 12.5px;
  font-weight: 500;
  line-height: 1.4;
}
.qa-config__rule {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 5px 14px;
  padding: 9px 14px;
  border-top: 1px solid #e4edf8;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.5;
}
.qa-config__rule-title {
  color: var(--zs-text-muted);
  font-size: 11.5px;
}
.qa-config__check {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  white-space: nowrap;
  color: var(--zs-text-muted);
}
.qa-config__check.is-ok {
  color: var(--zs-green);
}
.qa-config__dot {
  width: 6px;
  height: 6px;
  flex: none;
  border-radius: 50%;
  background: #a9bfd5;
}
.qa-config__check.is-ok .qa-config__dot {
  background: var(--zs-green);
}
.qa-config__preview {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 9px 14px 10px;
  border-top: 1px solid #e4edf8;
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.5;
}
.qa-config__preview.is-ok {
  color: var(--zs-green);
}
.qa-config__preview.is-blocked {
  color: var(--zs-amber);
}
.qa-config__preview .qa-config__dot {
  background: currentColor;
}
.qa-config__effect {
  margin: 0;
  padding: 8px 14px 9px;
  border-top: 1px solid #e4edf8;
  background: #f7faff;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.6;
}
</style>
