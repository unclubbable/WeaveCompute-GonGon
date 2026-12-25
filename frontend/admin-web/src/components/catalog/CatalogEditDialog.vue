<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { createCatalog, getCatalog, updateCatalog } from '../../api/model.js'
import {
  CATEGORY_OPTIONS,
  INPUT_MODALITY_OPTIONS,
  OUTPUT_MODALITY_OPTIONS,
  fmtYuan,
  joinCsv,
  splitCsv,
} from '../../utils/format.js'
import LogoUpload from '../LogoUpload.vue'
import CatalogChatConfig from './CatalogChatConfig.vue'

const open = defineModel({ type: Boolean, default: false })
const props = defineProps({
  mode: { type: String, default: 'create' },
  model: { type: Object, default: null },
  models: { type: Array, default: () => [] },
  channels: { type: Array, default: () => [] },
  providers: { type: Array, default: () => [] },
})
const emit = defineEmits(['saved'])

const saving = ref(false)
const loadingDetail = ref(false)
const form = reactive(emptyForm())

function emptyForm() {
  return {
    id: null,
    modelCode: '',
    displayName: '',
    brief: '',
    channelIds: [],
    priceIn: 0,
    priceOut: 0,
    officialPriceIn: null,
    officialPriceOut: null,
    badgeText: '',
    ctxLength: 128000,
    paramNote: '',
    logoUrl: '',
    markLetter: '',
    category: 'TEXT',
    series: '',
    inputModalities: [],
    outputModalities: [],
    scenes: [],
    supportParams: [],
    routeBlurb: '',
    hotPick: 0,
    visibleC: 1,
    visibleB: 1,
    chatEnabled: 1,
    status: 0,
    sortNo: 0,
  }
}

const providerMap = computed(() => Object.fromEntries((props.providers || []).map((p) => [p.id, p])))
const channelMap = computed(() => Object.fromEntries((props.channels || []).map((c) => [c.id, c])))

const channelGroups = computed(() => {
  const groups = new Map()
  for (const c of props.channels) {
    const providerId = c.providerId
    if (!groups.has(providerId)) {
      groups.set(providerId, {
        providerId,
        name: c.providerName || providerMap.value[providerId]?.name || `厂商 #${providerId}`,
        channels: [],
      })
    }
    groups.get(providerId).channels.push(c)
  }
  return [...groups.values()]
})

const derivedProvider = computed(() => {
  const first = form.channelIds?.[0]
  if (first == null) return null
  return (props.channels || []).find((c) => c.id === first) || null
})

const allScenes = computed(() => {
  const set = new Set(['对话', '长上下文', '代码', '检索增强', '检索', 'RAG', '设计', '营销', '短视频', '广告', '联调', '演示'])
  ;(props.models || []).forEach((r) => splitCsv(r.scenes).forEach((s) => set.add(s)))
  return [...set]
})

const allParams = computed(() => {
  const set = new Set(['temperature', 'top_p', 'tools', 'size', 'seed', 'dimensions', 'duration', 'fps'])
  ;(props.models || []).forEach((r) => splitCsv(r.supportParams).forEach((s) => set.add(s)))
  return [...set]
})

function providerNameOf(id, fallback = '') {
  return providerMap.value[id]?.name || fallback || `厂商 #${id}`
}

function rowChannelIds(row) {
  if (Array.isArray(row.channelIds) && row.channelIds.length) return row.channelIds
  if (row.channelId != null) return [row.channelId]
  return []
}

function rowToForm(row) {
  return {
    id: row.id,
    modelCode: row.modelCode || '',
    displayName: row.displayName || '',
    brief: row.brief || '',
    channelIds: rowChannelIds(row),
    priceIn: row.priceIn ?? 0,
    priceOut: row.priceOut ?? 0,
    officialPriceIn: row.officialPriceIn ?? null,
    officialPriceOut: row.officialPriceOut ?? null,
    badgeText: row.badgeText || '',
    ctxLength: row.ctxLength ?? null,
    paramNote: row.paramNote || '',
    logoUrl: row.logoUrl || '',
    markLetter: row.markLetter || '',
    category: row.category || 'TEXT',
    series: row.series || '',
    inputModalities: splitCsv(row.inputModalities),
    outputModalities: splitCsv(row.outputModalities),
    scenes: splitCsv(row.scenes),
    supportParams: splitCsv(row.supportParams),
    routeBlurb: row.routeBlurb || '',
    hotPick: row.hotPick ?? 0,
    visibleC: row.visibleC ?? 1,
    visibleB: row.visibleB ?? 1,
    chatEnabled: row.chatEnabled ?? 1,
    status: row.status ?? 0,
    sortNo: row.sortNo ?? 0,
  }
}

function buildBody() {
  const chs = form.channelIds.map((id) => channelMap.value[id]).filter(Boolean)
  const primary = chs[0] || null
  const provider = derivedProvider.value || primary
  return {
    modelCode: form.modelCode.trim(),
    displayName: form.displayName.trim(),
    brief: form.brief?.trim() || null,
    providerId: provider?.providerId ?? null,
    contractId: provider?.activeContractId ?? null,
    channelIds: [...form.channelIds],
    priceIn: Number(form.priceIn ?? 0),
    priceOut: Number(form.priceOut ?? 0),
    officialPriceIn: form.officialPriceIn === null || form.officialPriceIn === '' ? null : Number(form.officialPriceIn),
    officialPriceOut: form.officialPriceOut === null || form.officialPriceOut === '' ? null : Number(form.officialPriceOut),
    badgeText: form.badgeText?.trim() || null,
    ctxLength: form.ctxLength === null || form.ctxLength === '' ? null : Number(form.ctxLength),
    paramNote: form.paramNote?.trim() || null,
    logoUrl: form.logoUrl || null,
    markLetter: form.markLetter?.trim() || null,
    category: form.category || null,
    series: form.series?.trim() || null,
    inputModalities: joinCsv(form.inputModalities),
    outputModalities: joinCsv(form.outputModalities),
    scenes: joinCsv(form.scenes),
    supportParams: joinCsv(form.supportParams),
    routeBlurb: form.routeBlurb?.trim() || null,
    hotPick: Number(form.hotPick || 0),
    visibleC: Number(form.visibleC ?? 1),
    visibleB: Number(form.visibleB ?? 1),
    chatEnabled: Number(form.chatEnabled ?? 1),
    sortNo: Number(form.sortNo || 0),
    ...(props.mode === 'create' ? { status: Number(form.status || 0) } : {}),
  }
}

async function save() {
  if (saving.value || loadingDetail.value) return
  if (!form.modelCode?.trim() || !form.displayName?.trim()) {
    ElMessage.warning('请填写模型编码与展示名')
    return
  }
  if (!form.channelIds?.length) {
    ElMessage.warning('请至少选择一条渠道')
    return
  }
  const chs = form.channelIds.map((id) => channelMap.value[id]).filter(Boolean)
  if (chs.length > 1 && chs.some((c) => c.providerId !== chs[0].providerId)) {
    ElMessage.warning('多条渠道须属于同一厂商')
    return
  }
  if (form.priceIn == null || form.priceOut == null) {
    ElMessage.warning('请填写输入与输出售价')
    return
  }
  saving.value = true
  try {
    const body = buildBody()
    if (props.mode === 'create') {
      const created = await createCatalog(body)
      ElMessage.success('模型已创建')
      open.value = false
      emit('saved', { mode: 'create', item: created })
    } else {
      await updateCatalog(form.id, body)
      ElMessage.success('模型已更新')
      open.value = false
      emit('saved', { mode: 'edit', item: null })
    }
  } catch (e) {
    ElMessage.error(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

watch(open, async (value) => {
  if (!value) {
    loadingDetail.value = false
    return
  }
  loadingDetail.value = false
  if (props.mode === 'edit' && props.model) {
    Object.assign(form, rowToForm(props.model))
    const rowId = props.model.id
    loadingDetail.value = true
    try {
      const fresh = await getCatalog(rowId)
      if (open.value && props.mode === 'edit' && props.model?.id === rowId && form.id === rowId && fresh) {
        Object.assign(form, rowToForm(fresh))
      }
    } catch (e) {
      ElMessage.error(e?.message || '加载模型详情失败')
    } finally {
      loadingDetail.value = false
    }
  } else {
    Object.assign(form, emptyForm())
  }
})
</script>

<template>
  <el-dialog
    v-model="open"
    :title="mode === 'create' ? '新建模型' : '编辑模型'"
    width="780px"
    top="5vh"
    class="dialog-wide catalog-edit-dialog"
    :close-on-click-modal="false"
    @closed="loadingDetail = false"
  >
    <div v-loading="loadingDetail">
      <el-form class="b-form" label-position="top" @submit.prevent="save">
        <div class="form-grid">
          <div class="form-section">基础信息</div>
          <el-form-item label="模型 Logo" class="span-2">
            <LogoUpload v-model="form.logoUrl" />
          </el-form-item>
          <el-form-item label="模型编码" required>
            <el-input v-model="form.modelCode" :disabled="mode === 'edit'" placeholder="如 vendor-model-name" />
          </el-form-item>
          <el-form-item label="展示名" required>
            <el-input v-model="form.displayName" placeholder="面向用户的名称" />
          </el-form-item>
          <el-form-item label="渠道" required class="span-2">
            <el-select v-model="form.channelIds" multiple filterable placeholder="选择渠道；首条为主渠道" style="width: 100%">
              <el-option-group v-for="g in channelGroups" :key="g.providerId" :label="g.name">
                <el-option
                  v-for="c in g.channels"
                  :key="c.id"
                  :label="`${c.name}${c.status === 1 ? '' : '（渠道停用）'}${c.hasActiveContract === false ? ' · 无生效合同' : ''}`"
                  :value="c.id"
                />
              </el-option-group>
            </el-select>
            <div v-if="derivedProvider" class="form-hint">
              厂商 <b>{{ providerNameOf(derivedProvider.providerId, derivedProvider.providerName) }}</b>
              <template v-if="derivedProvider.activeContractTitle"> · 合同 <b>{{ derivedProvider.activeContractTitle }}</b></template>
              <template v-else> · 暂无生效合同</template>
              <template v-if="derivedProvider.costIn != null"> · 底价 <b>{{ fmtYuan(derivedProvider.costIn) }} / {{ fmtYuan(derivedProvider.costOut) }}</b></template>
            </div>
          </el-form-item>
          <el-form-item label="品类">
            <el-select v-model="form.category" style="width: 100%">
              <el-option v-for="c in CATEGORY_OPTIONS" :key="c.value" :label="c.label" :value="c.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="系列">
            <el-input v-model="form.series" placeholder="如 GLM / Kimi / Flux" />
          </el-form-item>
          <el-form-item label="简介" class="span-2">
            <el-input v-model="form.brief" type="textarea" :rows="2" maxlength="200" show-word-limit placeholder="一句话描述模型用途" />
          </el-form-item>
          <el-form-item label="路由说明" class="span-2">
            <el-input v-model="form.routeBlurb" type="textarea" :rows="2" placeholder="展示在详情页的线路说明" />
          </el-form-item>

          <div class="form-section">能力与规格</div>
          <el-form-item label="输入模态">
            <el-select v-model="form.inputModalities" multiple collapse-tags collapse-tags-tooltip placeholder="可多选" style="width: 100%">
              <el-option v-for="o in INPUT_MODALITY_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="输出模态">
            <el-select v-model="form.outputModalities" multiple collapse-tags collapse-tags-tooltip placeholder="可多选" style="width: 100%">
              <el-option v-for="o in OUTPUT_MODALITY_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="应用场景">
            <el-select v-model="form.scenes" multiple filterable allow-create default-first-option collapse-tags collapse-tags-tooltip placeholder="选择或输入后回车" style="width: 100%">
              <el-option v-for="s in allScenes" :key="s" :label="s" :value="s" />
            </el-select>
          </el-form-item>
          <el-form-item label="支持参数">
            <el-select v-model="form.supportParams" multiple filterable allow-create default-first-option collapse-tags collapse-tags-tooltip placeholder="选择或输入后回车" style="width: 100%">
              <el-option v-for="s in allParams" :key="s" :label="s" :value="s" />
            </el-select>
          </el-form-item>
          <el-form-item label="上下文长度（tokens）">
            <el-input-number v-model="form.ctxLength" :min="0" :controls="false" placeholder="如 128000" />
          </el-form-item>
          <el-form-item label="参数备注">
            <el-input v-model="form.paramNote" placeholder="备注信息" />
          </el-form-item>

          <div class="form-section">价格与展示</div>
          <el-form-item label="输入售价 · 分 / 百万 token" required>
            <el-input-number v-model="form.priceIn" :min="0" :controls="false" />
          </el-form-item>
          <el-form-item label="输出售价 · 分 / 百万 token" required>
            <el-input-number v-model="form.priceOut" :min="0" :controls="false" />
          </el-form-item>
          <el-form-item label="官方参考价 · 输入（选填）">
            <el-input-number v-model="form.officialPriceIn" :min="0" :controls="false" placeholder="用于划线对比" />
          </el-form-item>
          <el-form-item label="官方参考价 · 输出（选填）">
            <el-input-number v-model="form.officialPriceOut" :min="0" :controls="false" placeholder="用于划线对比" />
          </el-form-item>
          <el-form-item label="角标文案">
            <el-input v-model="form.badgeText" placeholder="如 低至3折" />
          </el-form-item>
          <el-form-item label="品牌字标">
            <el-input v-model="form.markLetter" maxlength="4" placeholder="无 Logo 时的首字" />
          </el-form-item>
          <el-form-item label="排序值">
            <el-input-number v-model="form.sortNo" :controls="false" />
          </el-form-item>
          <el-form-item label="展示开关">
            <div class="form-switches">
              <el-checkbox v-model="form.hotPick" :true-value="1" :false-value="0">热门</el-checkbox>
              <el-checkbox v-model="form.visibleC" :true-value="1" :false-value="0">C 端可见</el-checkbox>
              <el-checkbox v-model="form.visibleB" :true-value="1" :false-value="0">B 端可调用</el-checkbox>
              <el-checkbox v-if="mode === 'create'" v-model="form.status" :true-value="1" :false-value="0">创建后上架</el-checkbox>
            </div>
            <div v-if="mode === 'edit'" class="form-hint">当前状态：{{ form.status === 1 ? '上架' : '下架' }}；上下架请使用列表中的操作。</div>
          </el-form-item>
          <CatalogChatConfig
            v-model:chat-enabled="form.chatEnabled"
            class="span-2 qa-config-field"
            :status="form.status"
            :visible-c="form.visibleC"
          />
        </div>
      </el-form>
    </div>
    <template #footer>
      <el-button @click="open = false">取消</el-button>
      <el-button type="primary" :loading="saving" :disabled="loadingDetail" @click="save">保存</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.qa-config-field {
  margin-bottom: 4px;
}
@media (max-width: 760px) {
  :global(.el-dialog.catalog-edit-dialog) {
    width: calc(100vw - 24px) !important;
    max-width: calc(100vw - 24px);
  }
  :global(.el-dialog.catalog-edit-dialog .el-dialog__header) {
    padding: 14px 16px 8px;
  }
  :global(.el-dialog.catalog-edit-dialog .el-dialog__body) {
    padding: 6px 16px 12px;
  }
  :global(.el-dialog.catalog-edit-dialog .el-dialog__footer) {
    padding: 10px 16px 13px;
  }
}
</style>
