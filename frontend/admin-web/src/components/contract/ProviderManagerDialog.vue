<script setup>
import { reactive } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createProvider, setProviderStatus, updateProvider } from '../../api/model.js'
import ModelLogo from '../ModelLogo.vue'
import LogoUpload from '../LogoUpload.vue'
import AppIcon from '../AppIcon.vue'

const open = defineModel({ type: Boolean, default: false })
const props = defineProps({
  providers: { type: Array, default: () => [] },
  canEdit: { type: Boolean, default: false },
})
const emit = defineEmits(['changed'])

const providerDialog = reactive({ open: false, mode: 'create', saving: false })
const providerForm = reactive(emptyProviderForm())

function emptyProviderForm() {
  return {
    id: null,
    name: '',
    shortName: '',
    logoUrl: '',
    contact: '',
    remark: '',
    status: 1,
  }
}

function openProviderCreate() {
  if (!props.canEdit) return
  Object.assign(providerForm, emptyProviderForm())
  providerDialog.mode = 'create'
  providerDialog.open = true
}

function openProviderEdit(row) {
  if (!props.canEdit) return
  Object.assign(providerForm, {
    id: row.id,
    name: row.name || '',
    shortName: row.shortName || '',
    logoUrl: row.logoUrl || '',
    contact: row.contact || '',
    remark: row.remark || '',
    status: row.status ?? 1,
  })
  providerDialog.mode = 'edit'
  providerDialog.open = true
}

async function saveProvider() {
  if (!providerForm.name?.trim()) {
    ElMessage.warning('请填写厂商名称')
    return
  }
  providerDialog.saving = true
  try {
    const body = {
      name: providerForm.name.trim(),
      shortName: providerForm.shortName?.trim() || null,
      logoUrl: providerForm.logoUrl || null,
      contact: providerForm.contact?.trim() || null,
      remark: providerForm.remark?.trim() || null,
      status: Number(providerForm.status),
    }
    if (providerDialog.mode === 'create') await createProvider(body)
    else await updateProvider(providerForm.id, body)
    ElMessage.success('厂商已保存')
    providerDialog.open = false
    emit('changed')
  } catch (e) {
    ElMessage.error(e?.message || '保存厂商失败')
  } finally {
    providerDialog.saving = false
  }
}

async function toggleProvider(row) {
  if (!props.canEdit) return
  const next = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(
      next === 1 ? `确认启用厂商「${row.name}」？` : `确认停用厂商「${row.name}」？`,
      next === 1 ? '启用厂商' : '停用厂商',
      { type: 'warning', confirmButtonText: next === 1 ? '启用' : '停用', cancelButtonText: '取消' },
    )
    await setProviderStatus(row.id, next)
    ElMessage.success(next === 1 ? '厂商已启用' : '厂商已停用')
    emit('changed')
  } catch (e) {
    if (e !== 'cancel' && e !== 'close' && e?.message) ElMessage.error(e.message)
  }
}
</script>

<template>
    <el-dialog v-model="open" title="厂商管理" width="840px" top="6vh" class="dialog-wide">
      <div class="pm-head">
        <span class="muted">共 {{ providers.length }} 个厂商</span>
        <el-button v-if="canEdit" type="primary" size="small" @click="openProviderCreate">
          <AppIcon name="plus" :size="13" style="margin-right: 4px" />新建厂商
        </el-button>
      </div>
      <div class="pm-table">
        <table class="btable provider-table">
          <colgroup>
            <col />
            <col style="width: 120px" />
            <col style="width: 170px" />
            <col style="width: 74px" />
            <col style="width: 104px" />
          </colgroup>
          <thead>
            <tr>
              <th>厂商</th>
              <th>联系人</th>
              <th>备注</th>
              <th>状态</th>
              <th class="right">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="p in providers" :key="p.id">
              <td>
                <div class="modelcell">
                  <ModelLogo :src="p.logoUrl" :name="p.name" :size="30" />
                  <div class="modelcell__copy">
                    <div class="modelcell__name">{{ p.name }}</div>
                    <div class="modelcell__sub"><span v-if="p.shortName">{{ p.shortName }}</span><span v-if="p.shortName && p.contact" class="sep" /><span>#{{ p.id }}</span></div>
                  </div>
                </div>
              </td>
              <td>{{ p.contact || '—' }}</td>
              <td class="ellipsis" :title="p.remark">{{ p.remark || '—' }}</td>
              <td><span class="state" :class="p.status === 1 ? 'on' : 'off'">{{ p.status === 1 ? '启用' : '停用' }}</span></td>
              <td class="right">
                <div class="row-actions">
                  <template v-if="canEdit">
                    <button type="button" class="link-btn" @click="openProviderEdit(p)">编辑</button>
                    <button type="button" class="link-btn" :class="p.status === 1 ? 'is-warn' : 'is-ok'" @click="toggleProvider(p)">{{ p.status === 1 ? '停用' : '启用' }}</button>
                  </template>
                  <span v-else class="muted">只读</span>
                </div>
              </td>
            </tr>
            <tr v-if="!providers.length">
              <td colspan="5"><div class="sheet__empty">暂无厂商</div></td>
            </tr>
          </tbody>
        </table>
      </div>
    </el-dialog>

    <el-dialog
      v-model="providerDialog.open"
      :title="providerDialog.mode === 'create' ? '新建厂商' : '编辑厂商'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form class="b-form" label-position="top" @submit.prevent="saveProvider">
        <div class="form-grid">
          <el-form-item label="厂商 Logo" class="span-2">
            <LogoUpload v-model="providerForm.logoUrl" />
          </el-form-item>
          <el-form-item label="厂商名称" required>
            <el-input v-model="providerForm.name" placeholder="厂商全称" />
          </el-form-item>
          <el-form-item label="简称">
            <el-input v-model="providerForm.shortName" placeholder="如 VZ" />
          </el-form-item>
          <el-form-item label="联系人">
            <el-input v-model="providerForm.contact" placeholder="联系人 / 联系方式" />
          </el-form-item>
          <el-form-item label="状态">
            <el-switch v-model="providerForm.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" inline-prompt />
          </el-form-item>
          <el-form-item label="备注" class="span-2">
            <el-input v-model="providerForm.remark" type="textarea" :rows="2" placeholder="备注" />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="providerDialog.open = false">取消</el-button>
        <el-button type="primary" :loading="providerDialog.saving" @click="saveProvider">保存</el-button>
      </template>
    </el-dialog>
</template>

<style scoped>
.row-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  white-space: nowrap;
}
.pm-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 10px;
}
.pm-table {
  border: 1px solid var(--zs-line);
  border-radius: 12px;
  overflow: hidden;
}
.provider-table td.ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
