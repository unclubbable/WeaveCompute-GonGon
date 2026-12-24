<script setup>
import { reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { createChannel, updateChannel } from '../../api/model.js'

const open = defineModel({ type: Boolean, default: false })
const props = defineProps({
  mode: { type: String, default: 'create' },
  channel: { type: Object, default: null },
  providers: { type: Array, default: () => [] },
  defaultProviderId: { type: [String, Number], default: null },
})
const emit = defineEmits(['saved'])

const saving = ref(false)
const form = reactive({
  id: null,
  providerId: null,
  name: '',
  remark: '',
  baseUrl: '',
  protocol: 'openai',
  priority: 10,
  status: 1,
})

function resetForm() {
  if (props.mode === 'edit' && props.channel) {
    const row = props.channel
    Object.assign(form, {
      id: row.id,
      providerId: row.providerId,
      name: row.name,
      remark: row.remark || '',
      baseUrl: row.baseUrl || '',
      protocol: row.protocol || 'openai',
      priority: row.priority ?? 0,
      status: row.status ?? 1,
    })
    return
  }
  const defaultProvider = props.defaultProviderId || props.providers.find((p) => p.status === 1)?.id || props.providers[0]?.id || null
  Object.assign(form, {
    id: null,
    providerId: defaultProvider,
    name: '',
    remark: '',
    baseUrl: '',
    protocol: 'openai',
    priority: 10,
    status: 1,
  })
}

watch(open, (value) => {
  if (value) resetForm()
})

async function save() {
  if (!form.providerId || !form.name?.trim() || !form.baseUrl?.trim()) {
    ElMessage.warning('请填写厂商、名称与 Base URL')
    return
  }
  saving.value = true
  try {
    const body = {
      providerId: Number(form.providerId),
      name: form.name.trim(),
      remark: form.remark?.trim() || null,
      baseUrl: form.baseUrl.trim(),
      protocol: form.protocol?.trim() || 'openai',
      priority: Number(form.priority || 0),
      status: Number(form.status),
    }
    let created = null
    if (props.mode === 'create') created = await createChannel(body)
    else await updateChannel(form.id, body)
    ElMessage.success('渠道已保存')
    open.value = false
    emit('saved', { mode: props.mode, data: created })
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
    :title="mode === 'create' ? '新建渠道' : '编辑渠道'"
    width="560px"
    :close-on-click-modal="false"
  >
    <el-form class="b-form" label-position="top" @submit.prevent="save">
      <div class="form-grid">
        <el-form-item label="厂商" required>
          <el-select v-model="form.providerId" :disabled="mode === 'edit'" style="width: 100%">
            <el-option v-for="p in providers" :key="p.id" :label="`${p.name}${p.status === 1 ? '' : '（停用）'}`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="名称" required>
          <el-input v-model="form.name" placeholder="渠道名称" />
        </el-form-item>
        <el-form-item label="Base URL" required class="span-2">
          <el-input v-model="form.baseUrl" placeholder="https://api.example.com/v1" />
        </el-form-item>
        <el-form-item label="协议">
          <el-input v-model="form.protocol" placeholder="openai" />
        </el-form-item>
        <el-form-item label="优先级">
          <el-input-number v-model="form.priority" :controls="false" />
        </el-form-item>
        <el-form-item label="描述" class="span-2">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="用途、区域或线路备注" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" inline-prompt />
        </el-form-item>
      </div>
    </el-form>
    <template #footer>
      <el-button @click="open = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </template>
  </el-dialog>
</template>
