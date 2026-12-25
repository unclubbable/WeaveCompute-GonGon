<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { Download, FileText, Image as ImageIcon, LoaderCircle, X } from 'lucide-vue-next'
import { fetchChatFileBlob } from '../../../api/chat.js'
import { formatBytes } from '../chat-helpers.js'

const props = defineProps({
  attachment: { type: Object, required: true },
  context: { type: String, default: 'composer' }, // composer | message
  removable: { type: Boolean, default: false },
})
const emit = defineEmits(['remove', 'notify'])

const isImage = computed(() =>
  props.attachment?.kind === 'image' || String(props.attachment?.contentType || '').startsWith('image/')
)
const sizeLabel = computed(() => formatBytes(props.attachment?.sizeBytes))
const previewUrl = ref('')
const previewLoading = ref(false)
const previewFailed = ref(false)
let objectUrl = ''
let loadToken = 0

function revokePreview() {
  if (objectUrl) {
    URL.revokeObjectURL(objectUrl)
    objectUrl = ''
  }
  previewUrl.value = ''
}

async function loadPreview() {
  const token = ++loadToken
  revokePreview()
  previewFailed.value = false
  previewLoading.value = false
  if (!isImage.value || !props.attachment?.id) return
  previewLoading.value = true
  try {
    const blob = await fetchChatFileBlob(props.attachment.id)
    if (token !== loadToken) return
    objectUrl = URL.createObjectURL(blob)
    previewUrl.value = objectUrl
  } catch {
    if (token === loadToken) previewFailed.value = true
  } finally {
    if (token === loadToken) previewLoading.value = false
  }
}

watch(() => [props.attachment?.id, isImage.value], loadPreview, { immediate: true })

onBeforeUnmount(() => {
  loadToken += 1
  revokePreview()
})

function openImage() {
  if (previewUrl.value) window.open(previewUrl.value, '_blank', 'noopener')
}

async function downloadFile() {
  try {
    const blob = await fetchChatFileBlob(props.attachment.id)
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = props.attachment?.fileName || 'download'
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.setTimeout(() => URL.revokeObjectURL(url), 2000)
  } catch (e) {
    emit('notify', e.message || '附件下载失败')
  }
}

function remove() {
  emit('remove', props.attachment.id)
}
</script>

<template>
  <span class="chat-att" :class="[`chat-att--${context}`, isImage ? 'is-image' : 'is-file']">
    <template v-if="isImage">
      <button
        v-if="context === 'message'"
        type="button"
        class="chat-att__thumb"
        :aria-label="`查看图片 ${attachment.fileName}`"
        :title="attachment.fileName"
        @click="openImage"
      >
        <img v-if="previewUrl" :src="previewUrl" :alt="attachment.fileName">
        <span v-else class="chat-att__placeholder">
          <LoaderCircle v-if="previewLoading" :size="18" class="chat-att__spin" aria-hidden="true" />
          <ImageIcon v-else :size="18" aria-hidden="true" />
        </span>
      </button>
      <span v-else class="chat-att__thumb" :title="attachment.fileName">
        <img v-if="previewUrl" :src="previewUrl" :alt="attachment.fileName">
        <span v-else class="chat-att__placeholder">
          <LoaderCircle v-if="previewLoading" :size="16" class="chat-att__spin" aria-hidden="true" />
          <ImageIcon v-else :size="16" aria-hidden="true" />
        </span>
      </span>
      <span v-if="context === 'composer'" class="chat-att__name chat-att__name--image">{{ attachment.fileName }}</span>
    </template>

    <template v-else>
      <button
        v-if="context === 'message'"
        type="button"
        class="chat-att__file-main"
        :aria-label="`下载 ${attachment.fileName}`"
        :title="`下载 ${attachment.fileName}`"
        @click="downloadFile"
      >
        <FileText :size="17" :stroke-width="1.8" aria-hidden="true" />
        <span class="chat-att__name">{{ attachment.fileName }}</span>
        <span v-if="sizeLabel" class="chat-att__size">{{ sizeLabel }}</span>
        <Download :size="14" :stroke-width="1.8" aria-hidden="true" />
      </button>
      <span v-else class="chat-att__file-main is-static" :title="attachment.fileName">
        <FileText :size="16" :stroke-width="1.8" aria-hidden="true" />
        <span class="chat-att__name">{{ attachment.fileName }}</span>
        <span v-if="sizeLabel" class="chat-att__size">{{ sizeLabel }}</span>
      </span>
    </template>

    <button
      v-if="removable"
      type="button"
      class="chat-att__remove"
      :aria-label="`移除附件 ${attachment.fileName}`"
      title="移除附件"
      @click="remove"
    >
      <X :size="13" :stroke-width="2" aria-hidden="true" />
    </button>
  </span>
</template>
