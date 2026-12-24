<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { createChannelKey } from '../../api/model.js'

const open = defineModel({ type: Boolean, default: false })
const props = defineProps({
  channel: { type: Object, default: null },
})
const emit = defineEmits(['saved'])

const saving = ref(false)
const apiKey = ref('')

watch(open, (value) => {
  if (value) apiKey.value = ''
})

async function save() {
  if (!apiKey.value?.trim()) {
    ElMessage.warning('请输入上游 Key')
    return
  }
  if (!props.channel?.id) {
    ElMessage.warning('请先选择渠道')
    return
  }
  saving.value = true
  try {
    const data = await createChannelKey({
      channelId: props.channel.id,
      apiKey: apiKey.value.trim(),
      status: 1,
    })
    const plain = data?.apiKey || apiKey.value.trim()
    ElMessage.success('上游 Key 已录入')
    open.value = false
    emit('saved', plain)
  } catch (e) {
    ElMessage.error(e?.message || '录入失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <el-dialog v-model="open" title="录入上游 Key" width="460px" :close-on-click-modal="false">
    <el-form class="b-form" label-position="top" @submit.prevent="save">
      <el-form-item label="渠道">
        <el-input :model-value="channel?.name || ''" disabled />
      </el-form-item>
      <el-form-item label="上游 Key" required>
        <el-input v-model="apiKey" type="password" show-password placeholder="输入上游 Key" autocomplete="off" />
        <div class="form-hint">完整明文仅在创建后返回一次，列表只显示脱敏掩码。</div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="open = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">录入</el-button>
    </template>
  </el-dialog>
</template>
