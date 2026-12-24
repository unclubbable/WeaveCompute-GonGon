<script setup>
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { createContract, updateContract, uploadContractFile } from '../../api/model.js'

const open = defineModel({ type: Boolean, default: false })
const props = defineProps({
  mode: { type: String, default: 'create' },
  contract: { type: Object, default: null },
  providers: { type: Array, default: () => [] },
  defaultProviderId: { type: [String, Number], default: null },
})
const emit = defineEmits(['saved'])

const saving = ref(false)
const uploading = ref(false)
const form = reactive(emptyContractForm())

function emptyContractForm() {
  return {
    id: null,
    providerId: null,
    title: '',
    versionNo: 'v1.0',
    costIn: 0,
    costOut: 0,
    fileId: null,
    fileName: '',
    startAt: '',
    endAt: '',
    status: 1,
  }
}

function resetForm() {
  if (props.mode === 'edit' && props.contract) {
    const row = props.contract
    Object.assign(form, {
      id: row.id,
      providerId: row.providerId,
      title: row.title || '',
      versionNo: row.versionNo || 'v1.0',
      costIn: row.costIn ?? 0,
      costOut: row.costOut ?? 0,
      fileId: row.fileId ?? null,
      fileName: '',
      startAt: row.startAt || '',
      endAt: row.endAt || '',
      status: row.status ?? 1,
    })
    return
  }
  const defaultProvider = props.defaultProviderId || props.providers.find((p) => p.status === 1)?.id || props.providers[0]?.id || null
  Object.assign(form, emptyContractForm(), { providerId: defaultProvider })
}

watch(open, (value) => {
  if (value) resetForm()
})

async function onUpload({ file }) {
  uploading.value = true
  try {
    const data = await uploadContractFile(file)
    form.fileId = data?.id ?? null
    form.fileName = data?.fileName || file.name || ''
    ElMessage.success(`已上传：${data?.fileName || file.name || '附件'}`)
  } catch (e) {
    ElMessage.error(e?.message || '上传失败')
  } finally {
    uploading.value = false
  }
  return false
}

function clearFormFile() {
  form.fileId = null
  form.fileName = ''
}

async function saveContract() {
  if (!form.providerId || !form.title?.trim() || !form.versionNo?.trim()) {
    ElMessage.warning('请填写厂商、标题与版本')
    return
  }
  if (form.costIn == null || form.costOut == null) {
    ElMessage.warning('请填写采购进价')
    return
  }
  saving.value = true
  try {
    const body = {
      providerId: Number(form.providerId),
      title: form.title.trim(),
      versionNo: form.versionNo.trim(),
      costIn: Number(form.costIn),
      costOut: Number(form.costOut),
      fileId: form.fileId || null,
      startAt: form.startAt || null,
      endAt: form.endAt || null,
      status: Number(form.status),
    }
    if (props.mode === 'create') await createContract(body)
    else await updateContract(form.id, body)
    ElMessage.success('合同已保存')
    open.value = false
    emit('saved', { mode: props.mode })
  } catch (e) {
    ElMessage.error(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
    <el-dialog
      v-model="open"
      :title="mode === 'create' ? '新建合同' : '编辑合同'"
      width="600px"
      :close-on-click-modal="false"
    >
      <el-form class="b-form" label-position="top" @submit.prevent="saveContract">
        <div class="form-grid">
          <el-form-item label="厂商" required>
            <el-select v-model="form.providerId" :disabled="mode === 'edit'" style="width: 100%">
              <el-option v-for="p in providers" :key="p.id" :label="`${p.name}${p.status === 1 ? '' : '（停用）'}`" :value="p.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="版本" required>
            <el-input v-model="form.versionNo" placeholder="v1.0" />
          </el-form-item>
          <el-form-item label="合同标题" required class="span-2">
            <el-input v-model="form.title" placeholder="如 2026 年度采购合同" />
          </el-form-item>
          <el-form-item label="采购进价 · 输入（分 / 百万 token）" required>
            <el-input-number v-model="form.costIn" :min="0" :controls="false" />
          </el-form-item>
          <el-form-item label="采购进价 · 输出（分 / 百万 token）" required>
            <el-input-number v-model="form.costOut" :min="0" :controls="false" />
          </el-form-item>
          <el-form-item label="生效时间">
            <el-date-picker v-model="form.startAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="留空为长期" style="width: 100%" />
          </el-form-item>
          <el-form-item label="失效时间">
            <el-date-picker v-model="form.endAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="留空为长期" style="width: 100%" />
          </el-form-item>
          <el-form-item label="合同附件" class="span-2">
            <div class="file-line">
              <span>{{ form.fileId ? `已上传${form.fileName ? `：${form.fileName}` : `（#${form.fileId}）`}` : '未上传' }}</span>
              <el-upload :show-file-list="false" :before-upload="onUpload" accept=".pdf,.png,.jpg,.jpeg,.webp,.doc,.docx">
                <el-button size="small" :loading="uploading">上传附件</el-button>
              </el-upload>
              <button v-if="form.fileId" type="button" class="link-btn is-warn" @click="clearFormFile">移除</button>
            </div>
          </el-form-item>
          <el-form-item label="状态">
            <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="生效" inactive-text="失效" inline-prompt />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="open = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveContract">保存</el-button>
      </template>
    </el-dialog>
</template>
