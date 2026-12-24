<script setup>
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import { ElMessage } from 'element-plus'
import AppIcon from '../AppIcon.vue'
import ModelCover from '../ModelCover.vue'
import { fmtMonthDay, fmtYuan } from '../../utils/format.js'

const props = defineProps({
  channel: { type: Object, default: null },
  models: { type: Array, default: () => [] },
  keys: { type: Array, default: () => [] },
  providers: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  canEdit: { type: Boolean, default: false },
  lastPlainKey: { type: String, default: '' },
})
const emit = defineEmits(['edit', 'toggle', 'create-key', 'toggle-key'])

const providerMap = computed(() => Object.fromEntries((props.providers || []).map((p) => [p.id, p])))

function providerNameOf(id, fallback = '') {
  return providerMap.value[id]?.name || fallback || `厂商 #${id}`
}

function goSection(id) {
  document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function editChannel() {
  if (props.channel) emit('edit', props.channel)
}

function toggleChannel() {
  if (props.channel) emit('toggle', props.channel)
}

function openCreateKey() {
  emit('create-key')
}

function toggleKey(row) {
  emit('toggle-key', row)
}

async function copyPlainKey() {
  if (!props.lastPlainKey) return
  try {
    await navigator.clipboard.writeText(props.lastPlainKey)
    ElMessage.success('已复制明文 Key')
  } catch {
    ElMessage.warning('浏览器未允许复制，请手动选择复制')
  }
}
</script>

<template>
      <aside v-if="channel" class="rel-panel" aria-label="渠道关系摘要">
        <div class="rel-panel__head">
          <div class="rel-panel__title-row">
            <div class="rel-panel__title">
              <p class="rel-panel__eyebrow">渠道关系</p>
              <h2>{{ channel.name }}</h2>
            </div>
            <div v-if="canEdit" class="rel-panel__head-actions">
              <el-button size="small" @click="editChannel">编辑</el-button>
              <el-button size="small" @click="toggleChannel">{{ channel.status === 1 ? '停用' : '启用' }}</el-button>
            </div>
          </div>
          <div class="rel-panel__url mono">{{ channel.baseUrl }}</div>
          <div class="rel-panel__meta">
            <span class="state" :class="channel.status === 1 ? 'on' : 'off'">{{ channel.status === 1 ? '启用' : '停用' }}</span>
            <span class="proto">{{ channel.protocol || 'openai' }}</span>
            <span>优先级 {{ Number(channel.priority ?? 0) }}</span>
            <span><AppIcon name="building" :size="12" style="display:inline-block;vertical-align:-2px;margin-right:3px" />{{ providerNameOf(channel.providerId, channel.providerName) }}</span>
          </div>
          <p v-if="channel.remark" class="rel-panel__remark">{{ channel.remark }}</p>
        </div>

        <div class="rel-panel__body">
          <div v-if="lastPlainKey" class="key-reveal" role="status">
            <div class="key-reveal__top">
              <span>新录入的上游 Key（仅本次显示）</span>
              <button type="button" class="text-link" @click="copyPlainKey">复制</button>
            </div>
            <code>{{ lastPlainKey }}</code>
          </div>

          <div class="rp-section">
            <div class="rp-section__head"><h3>关联实体</h3></div>
            <div class="rp-tiles">
              <RouterLink
                v-if="channel.hasActiveContract && channel.activeContractId"
                class="rp-tile"
                :to="{ path: '/model/contracts', query: { contract: String(channel.activeContractId) } }"
              >
                <AppIcon class="rp-tile__ico" name="file" :size="16" />
                <span class="rp-tile__text">
                  <span class="rp-tile__k">生效合同</span>
                  <span class="rp-tile__v">{{ channel.activeContractTitle }}</span>
                  <span class="rp-tile__s">采购 {{ fmtYuan(channel.costIn) }} / {{ fmtYuan(channel.costOut) }}</span>
                </span>
              </RouterLink>
              <div v-else class="rp-tile is-static">
                <AppIcon class="rp-tile__ico" name="file" :size="16" />
                <span class="rp-tile__text">
                  <span class="rp-tile__k">生效合同</span>
                  <span class="rp-tile__v">无生效合同</span>
                  <span class="rp-tile__s">尚未绑定合同</span>
                </span>
              </div>

              <button type="button" class="rp-tile" @click="goSection('rpModels')">
                <AppIcon class="rp-tile__ico" name="layers" :size="16" />
                <span class="rp-tile__text">
                  <span class="rp-tile__k">关联模型</span>
                  <span class="rp-tile__v">{{ models.length }} 个</span>
                  <span class="rp-tile__s">{{ models.filter((m) => m.status === 1).length }} 个上架</span>
                </span>
              </button>

              <div class="rp-tile is-static">
                <AppIcon class="rp-tile__ico" name="building" :size="16" />
                <span class="rp-tile__text">
                  <span class="rp-tile__k">厂商</span>
                  <span class="rp-tile__v">{{ providerNameOf(channel.providerId, channel.providerName) }}</span>
                  <span class="rp-tile__s">{{ providerMap[channel.providerId]?.status === 1 ? '启用' : providerMap[channel.providerId]?.status === 0 ? '停用' : '厂商' }}</span>
                </span>
              </div>

              <button type="button" class="rp-tile" @click="goSection('rpKeys')">
                <AppIcon class="rp-tile__ico" name="key" :size="16" />
                <span class="rp-tile__text">
                  <span class="rp-tile__k">上游 Key</span>
                  <span class="rp-tile__v">{{ keys.filter((k) => k.status === 1).length }} 把启用</span>
                  <span class="rp-tile__s">{{ keys.length }} 把已录入</span>
                </span>
              </button>
            </div>
          </div>

          <section id="rpModels" class="rp-section">
            <div class="rp-section__head">
              <h3>关联模型 <span class="count">{{ models.length }} 个</span></h3>
              <RouterLink class="text-link" :to="{ path: '/model/catalog' }">在目录中查看 →</RouterLink>
            </div>
            <div v-if="models.length" class="drawer-list">
              <RouterLink
                v-for="m in models"
                :key="m.id"
                class="drawer-row"
                :to="{ path: '/model/catalog', query: { focus: String(m.id) } }"
                :title="`在模型目录中查看 ${m.name}`"
              >
                <ModelCover :src="m.logoUrl" :name="m.name" :mark="m.mark" :code="m.code" :category="m.category" :series="m.series" :size="32" />
                <span class="drawer-row__body">
                  <span class="drawer-row__name">{{ m.name }}</span>
                  <span class="drawer-row__sub"><span class="mono">{{ m.code }}</span> · {{ m.status === 1 ? '上架' : '下架' }}</span>
                </span>
                <span class="drawer-row__meta">{{ m.priceIn != null ? `${fmtYuan(m.priceIn)} / ${fmtYuan(m.priceOut)}` : '—' }}</span>
                <AppIcon class="drawer-row__chev" name="chevronRight" :size="13" />
              </RouterLink>
            </div>
            <p v-else class="ed__empty">这条渠道还没有挂载模型。</p>
          </section>

          <section id="rpKeys" class="rp-section">
            <div class="rp-section__head">
              <h3>上游 Key <span class="count">{{ keys.length }} 把 · {{ keys.filter((k) => k.status === 1).length }} 启用</span></h3>
              <button v-if="canEdit" type="button" class="text-link" @click="openCreateKey">＋录入上游 Key</button>
            </div>
            <div v-if="keys.length" class="rp-keys">
              <div v-for="k in keys" :key="k.id" class="key-row">
                <span class="state" :class="k.status === 1 ? 'on' : 'off'">{{ k.status === 1 ? '启用' : '停用' }}</span>
                <span class="key-row__mask">{{ k.keyMask || '—' }}</span>
                <span class="key-row__date">{{ fmtMonthDay(k.createdAt) }} 录入</span>
                <span class="key-row__actions">
                  <button v-if="canEdit" type="button" class="link-btn" :class="k.status === 1 ? 'is-warn' : 'is-ok'" @click="toggleKey(k)">
                    {{ k.status === 1 ? '停用' : '启用' }}
                  </button>
                </span>
              </div>
            </div>
            <p v-else class="ed__empty">{{ channel.protocol === 'mock' ? 'mock 假桩渠道，未配置上游 Key。' : '尚未录入上游 Key。' }}</p>
            <p class="rel-panel__note">列表仅显示脱敏掩码；完整明文仅在创建时返回一次。</p>
          </section>
        </div>
      </aside>
      <aside v-else class="rel-panel rel-panel--empty" aria-label="渠道关系摘要">
        <div class="rel-panel__empty">{{ loading ? '正在加载渠道…' : '没有可查看的渠道' }}</div>
      </aside>
</template>

<style scoped>
.proto {
  display: inline-block;
  padding: 1px 5px;
  border-radius: 5px;
  background: #eef4fd;
  color: #1f5098;
  font-family: var(--zs-font-mono);
  font-size: 11.5px;
  line-height: 1.5;
}
.rel-panel {
  position: sticky;
  top: 74px;
  min-width: 0;
  overflow: hidden;
  background: #fff;
  border: 1px solid var(--zs-line);
  border-radius: var(--zs-radius-card);
  box-shadow: var(--zs-shadow);
}
.rel-panel--empty {
  min-height: 180px;
}
.rel-panel__head {
  padding: 12px 15px 11px;
  border-bottom: 1px solid var(--zs-line-soft);
}
.rel-panel__title-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}
.rel-panel__title {
  min-width: 0;
}
.rel-panel__eyebrow {
  margin: 0 0 2px;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.5;
}
.rel-panel h2 {
  margin: 0;
  color: var(--zs-ink);
  font-size: 18px;
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.35;
  overflow-wrap: anywhere;
}
.rel-panel__head-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex: none;
}
.rel-panel__url {
  margin-top: 3px;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.5;
  word-break: break-all;
}
.rel-panel__meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 9px;
  margin-top: 6px;
  color: var(--zs-text-muted);
  font-size: 12px;
  line-height: 1.5;
}
.rel-panel__remark {
  margin: 5px 0 0;
  color: var(--zs-text-secondary);
  font-size: 12px;
  line-height: 1.6;
  overflow-wrap: anywhere;
}
.rel-panel__body {
  display: flex;
  flex-direction: column;
  gap: 11px;
  padding: 11px 14px 14px;
}
.rp-section + .rp-section {
  padding-top: 11px;
  border-top: 1px solid var(--zs-line-soft);
}
.rp-section__head {
  display: flex;
  align-items: baseline;
  gap: 6px;
  margin-bottom: 5px;
}
.rp-section__head h3 {
  margin: 0;
  color: var(--zs-ink);
  font-size: 13px;
  font-weight: 600;
  line-height: 1.5;
}
.rp-section__head .count {
  color: var(--zs-text-muted);
  font-size: 12px;
  font-weight: 400;
}
.rp-section__head .text-link {
  margin-left: auto;
}
.rp-tiles {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
}
.rp-tile {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  min-width: 0;
  padding: 7px 8px;
  border: 1px solid #e2edf8;
  border-radius: 9px;
  background: #f8fbff;
  color: inherit;
  text-align: left;
  font: inherit;
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease;
}
.rp-tile:hover {
  border-color: #bed7f7;
  background: #f3f9ff;
}
.rp-tile.is-static {
  cursor: default;
}
.rp-tile.is-static:hover {
  border-color: #e2edf8;
  background: #f8fbff;
}
.rp-tile__ico {
  flex: none;
  margin-top: 2px;
  color: #3d6ca9;
}
.rp-tile__text {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}
.rp-tile__k {
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.3;
}
.rp-tile__v {
  color: var(--zs-ink);
  font-size: 12.5px;
  font-weight: 600;
  line-height: 1.4;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.rp-tile__s {
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.45;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.rp-keys {
  display: flex;
  flex-direction: column;
}
.rel-panel__note {
  margin: 6px 0 0;
  color: var(--zs-text-muted);
  font-size: 11.5px;
  line-height: 1.55;
}
.rel-panel__empty {
  padding: 42px 20px;
  text-align: center;
  color: var(--zs-text-muted);
  font-size: 12.5px;
}
@media (max-width: 1120px) {
  .rel-panel {
    top: 66px;
  }
}
@media (max-width: 980px) {
  .rel-panel { position: static; }
}
</style>
