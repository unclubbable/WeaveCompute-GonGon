<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import AppIcon from './AppIcon.vue'

const props = defineProps({
  disabled: { type: Boolean, default: false },
})
const model = defineModel({ type: String, default: '' })

const MAX_LENGTH = 200 * 1024
const MAX_FILE = 10 * 1024 * 1024
const inputRef = ref(null)
const processing = ref(false)
const error = ref('')
const broken = ref(false)

watch(model, () => {
  broken.value = false
  error.value = ''
})

function pick() {
  if (props.disabled || processing.value) return
  inputRef.value?.click()
}

function clear() {
  if (props.disabled) return
  model.value = ''
  error.value = ''
  broken.value = false
}

async function sniffImageType(file) {
  const head = new Uint8Array(await file.slice(0, 12).arrayBuffer())
  const at = (i) => head[i] ?? -1
  if (head.length >= 8 && at(0) === 0x89 && at(1) === 0x50 && at(2) === 0x4e && at(3) === 0x47 && at(4) === 0x0d && at(5) === 0x0a && at(6) === 0x1a && at(7) === 0x0a) {
    return 'image/png'
  }
  if (head.length >= 3 && at(0) === 0xff && at(1) === 0xd8 && at(2) === 0xff) return 'image/jpeg'
  if (head.length >= 12 && at(0) === 0x52 && at(1) === 0x49 && at(2) === 0x46 && at(3) === 0x46 && at(8) === 0x57 && at(9) === 0x45 && at(10) === 0x42 && at(11) === 0x50) {
    return 'image/webp'
  }
  return ''
}

function loadImage(file) {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file)
    const img = new Image()
    img.onload = () => {
      URL.revokeObjectURL(url)
      resolve(img)
    }
    img.onerror = () => {
      URL.revokeObjectURL(url)
      reject(new Error('图片无法解码，请更换 PNG / JPEG / WebP 文件'))
    }
    img.src = url
  })
}

function drawSquare(img, size, whiteBg = false) {
  const canvas = document.createElement('canvas')
  canvas.width = size
  canvas.height = size
  const ctx = canvas.getContext('2d')
  if (!ctx) throw new Error('当前浏览器不支持图片处理')
  if (whiteBg) {
    ctx.fillStyle = '#ffffff'
    ctx.fillRect(0, 0, size, size)
  }
  ctx.imageSmoothingEnabled = true
  ctx.imageSmoothingQuality = 'high'
  const w = img.naturalWidth || img.width
  const h = img.naturalHeight || img.height
  const side = Math.min(w, h)
  const sx = (w - side) / 2
  const sy = (h - side) / 2
  ctx.drawImage(img, sx, sy, side, side, 0, 0, size, size)
  return canvas
}

function encodeUnderLimit(img, type, size, qualities, whiteBg) {
  let canvas
  try {
    canvas = drawSquare(img, size, whiteBg)
  } catch {
    return ''
  }
  for (const q of qualities) {
    const url = canvas.toDataURL(type, q)
    if (!url.startsWith(`data:${type};base64,`)) return ''
    if (url.length <= MAX_LENGTH) return url
  }
  return ''
}

async function compress(img) {
  const sizes = [256, 240, 224, 208, 192, 176, 160, 144, 128, 112, 96]
  const qualities = [0.92, 0.86, 0.8, 0.74, 0.68, 0.62, 0.56, 0.5, 0.44, 0.38, 0.32]
  for (const size of sizes) {
    const webp = encodeUnderLimit(img, 'image/webp', size, qualities, false)
    if (webp) return webp
    const jpeg = encodeUnderLimit(img, 'image/jpeg', size, qualities, true)
    if (jpeg) return jpeg
  }
  return ''
}

async function onFile(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  error.value = ''
  if (file.size > MAX_FILE) {
    error.value = '图片文件不能超过 10 MB'
    return
  }
  processing.value = true
  try {
    const type = await sniffImageType(file)
    if (!type) {
      throw new Error('仅支持 PNG / JPEG / WebP 图片（不支持 SVG）')
    }
    const img = await loadImage(file)
    if (!img.naturalWidth || !img.naturalHeight) {
      throw new Error('图片尺寸无效')
    }
    const dataUrl = await compress(img)
    if (!dataUrl || dataUrl.length > MAX_LENGTH) {
      throw new Error('图片压缩后仍超过 200 KB，请更换更简单的图片')
    }
    if (!/^data:image\/(png|jpeg|webp);base64,[A-Za-z0-9+/=]+$/.test(dataUrl)) {
      throw new Error('图片格式校验失败，仅支持 PNG / JPEG / WebP')
    }
    model.value = dataUrl
    broken.value = false
    ElMessage.success('Logo 已处理为 256×256 方图')
  } catch (e) {
    error.value = e?.message || '图片处理失败'
  } finally {
    processing.value = false
  }
}
</script>

<template>
  <div class="logo-up">
    <div class="logo-up__preview" :class="{ 'is-empty': !model || broken }">
      <img v-if="model && !broken" :src="model" alt="Logo 预览" @error="broken = true" />
      <AppIcon v-else name="image" :size="22" />
    </div>
    <div class="logo-up__content">
      <div class="logo-up__actions">
        <el-button size="small" :loading="processing" :disabled="disabled" @click="pick">
          <AppIcon name="upload" :size="14" style="margin-right: 5px" />
          {{ model ? '替换图片' : '上传 Logo' }}
        </el-button>
        <el-button v-if="model" size="small" link :disabled="disabled || processing" @click="clear">清除</el-button>
        <input
          ref="inputRef"
          class="logo-up__input"
          type="file"
          accept="image/png,image/jpeg,image/webp"
          aria-label="选择 Logo 图片"
          @change="onFile"
        />
      </div>
      <p class="logo-up__hint">PNG / JPEG / WebP · 方图裁至 256×256 · 不超过 200 KB</p>
      <p v-if="error" class="logo-up__error" role="alert">{{ error }}</p>
    </div>
  </div>
</template>

<style scoped>
.logo-up {
  display: flex;
  align-items: flex-start;
  gap: 11px;
  width: 100%;
  min-width: 0;
}
.logo-up__preview {
  width: 58px;
  height: 58px;
  flex: none;
  overflow: hidden;
  display: grid;
  place-items: center;
  border-radius: 10px;
  border: 1px solid var(--zs-line);
  background: #f8fbff;
  color: #6f89a6;
}
.logo-up__preview.is-empty {
  border-style: dashed;
}
.logo-up__preview img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.logo-up__content {
  min-width: 0;
  flex: 1;
  padding-top: 2px;
}
.logo-up__actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px;
}
.logo-up__actions :deep(.el-button + .el-button) {
  margin-left: 4px;
}
.logo-up__input {
  display: none;
}
.logo-up__hint {
  margin: 5px 0 0;
  font-size: 12px;
  line-height: 1.55;
  color: var(--zs-text-muted);
}
.logo-up__error {
  margin: 5px 0 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--zs-red);
}
</style>
