<script setup name="SupplierContactPanel" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'

import {
  createSupplierContact,
  deleteSupplierContact,
  listSupplierContacts,
  updateSupplierContact
} from '@/api/gad/supplier'
import {
  CONTACT_ROLE_OPTIONS,
  SUPPLIER_STATUS_OPTIONS,
  contactRoleLabel,
  contactStatusTagType,
  supplierStatusLabel,
  type SupplierContactUpsertPayload,
  type SupplierContactVO
} from '@/types/gad/supplier'
import { formatDateTime } from '@/utils/gad/common/display'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{
  supplierId: string
  readonly?: boolean
}>()

const PERM = {
  list: 'gad:base:supplier:contact:list',
  add: 'gad:base:supplier:contact:add',
  edit: 'gad:base:supplier:contact:edit',
  remove: 'gad:base:supplier:contact:remove',
  unmask: 'gad:base:supplier:contact:unmask'
} as const

function hasPermission(code: string): boolean {
  return checkPermi([code])
}

function errorMessage(error: unknown): string {
  const normalized = normalizeError(error)
  return normalized.traceId === undefined
    ? normalized.message
    : `${normalized.message}（追踪号 ${normalized.traceId}）`
}

const canUnmask = computed(() => hasPermission(PERM.unmask))
const loading = ref(false)
const rows = ref<SupplierContactVO[]>([])
const showPlaintext = ref(false)
let loadSeq = 0

async function load(): Promise<void> {
  if (!hasPermission(PERM.list)) {
    rows.value = []
    return
  }
  const seq = ++loadSeq
  loading.value = true
  try {
    const plaintext = showPlaintext.value && canUnmask.value
    const result = await listSupplierContacts(props.supplierId, plaintext)
    if (seq !== loadSeq) return
    rows.value = result
  } catch (error) {
    if (seq !== loadSeq) return
    rows.value = []
    ElMessage.error(errorMessage(error))
  } finally {
    if (seq === loadSeq) loading.value = false
  }
}

watch(showPlaintext, () => {
  void load()
})

watch(
  () => props.supplierId,
  () => {
    showPlaintext.value = false
    void load()
  }
)

onMounted(() => {
  void load()
})

// ---------------------------------------------------------------- 表单

interface ContactFormState {
  contactName: string
  contactPosition: string
  contactRole: string
  departmentName: string
  phone: string
  mobile: string
  email: string
  fax: string
  isPrimary: boolean
  contactStatus: string
  remark: string
}

function emptyForm(): ContactFormState {
  return {
    contactName: '',
    contactPosition: '',
    contactRole: '',
    departmentName: '',
    phone: '',
    mobile: '',
    email: '',
    fax: '',
    isPrimary: false,
    contactStatus: 'ACTIVE',
    remark: ''
  }
}

const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit'>('create')
const editingId = ref('')
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<ContactFormState>(emptyForm())

function validateEmail(
  _rule: unknown,
  value: string | undefined,
  callback: (error?: Error) => void
): void {
  const text = String(value ?? '').trim()
  if (text === '' || text.includes('***')) {
    callback()
    return
  }
  if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(text)) {
    callback(new Error('邮箱格式不正确'))
    return
  }
  callback()
}

const formRules: FormRules = {
  contactName: [
    { required: true, message: '请输入联系人姓名', trigger: 'blur' },
    { max: 80, message: '联系人姓名最长 80 个字符', trigger: 'blur' }
  ],
  email: [{ validator: validateEmail, trigger: 'blur' }]
}

function resetForm(): void {
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
}

function openCreate(): void {
  if (props.readonly) return
  if (!hasPermission(PERM.add)) {
    ElMessage.warning('当前用户没有新增供应商联系人的权限')
    return
  }
  resetForm()
  dialogMode.value = 'create'
  editingId.value = ''
  dialogVisible.value = true
}

function openEdit(row: SupplierContactVO): void {
  if (props.readonly) return
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning('当前用户没有修改供应商联系人的权限')
    return
  }
  Object.assign(form, {
    contactName: row.contactName ?? '',
    contactPosition: row.contactPosition ?? '',
    contactRole: row.contactRole ?? '',
    departmentName: row.departmentName ?? '',
    phone: row.phone ?? '',
    mobile: row.mobile ?? '',
    email: row.email ?? '',
    fax: row.fax ?? '',
    isPrimary: row.isPrimary === 1,
    contactStatus: row.contactStatus ?? 'ACTIVE',
    remark: row.remark ?? ''
  })
  dialogMode.value = 'edit'
  editingId.value = row.id
  dialogVisible.value = true
}

function onStatusChange(value: string): void {
  if (value === 'DISABLED') {
    form.isPrimary = false
  }
}

function buildPayload(): SupplierContactUpsertPayload {
  return {
    contactName: form.contactName.trim(),
    contactPosition: form.contactPosition.trim() || null,
    contactRole: form.contactRole.trim() || null,
    departmentName: form.departmentName.trim() || null,
    phone: form.phone.trim() || null,
    mobile: form.mobile.trim() || null,
    email: form.email.trim() || null,
    fax: form.fax.trim() || null,
    isPrimary: form.isPrimary ? 1 : 0,
    contactStatus: form.contactStatus,
    remark: form.remark.trim() || null
  }
}

async function submit(): Promise<void> {
  if (saving.value || !formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    if (dialogMode.value === 'create') {
      await createSupplierContact(props.supplierId, buildPayload())
      ElMessage.success('联系人已新增')
    } else {
      await updateSupplierContact(props.supplierId, editingId.value, buildPayload())
      ElMessage.success('联系人已更新')
    }
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    saving.value = false
  }
}

async function handleDelete(row: SupplierContactVO): Promise<void> {
  if (props.readonly) return
  if (!hasPermission(PERM.remove)) {
    ElMessage.warning('当前用户没有删除供应商联系人的权限')
    return
  }
  const ok = await ElMessageBox.confirm(
    `确认删除联系人「${row.contactName || '—'}」？删除后不可恢复。`,
    '删除联系人',
    { type: 'warning' }
  ).catch(() => false)
  if (!ok) return
  try {
    await deleteSupplierContact(props.supplierId, row.id)
    ElMessage.success('联系人已删除')
    await load()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}
</script>

<template>
  <div class="supplier-contact">
    <el-alert
      v-if="!hasPermission(PERM.list)"
      type="warning"
      :closable="false"
      show-icon
      title="当前用户没有查看供应商联系人的权限（gad:base:supplier:contact:list）。"
    />
    <template v-else>
      <div class="supplier-contact__bar">
        <div class="supplier-contact__tips">
          <el-switch
            v-model="showPlaintext"
            size="small"
            :disabled="!canUnmask"
            active-text="显示联系方式明文"
          />
          <span class="supplier-contact__hint">
            {{ canUnmask ? '默认脱敏展示；切换明文将记录敏感数据查看审计。' : '当前默认脱敏；明文查看需独立权限 gad:base:supplier:contact:unmask。' }}
          </span>
        </div>
        <el-button
          v-if="!readonly && hasPermission(PERM.add)"
          type="primary"
          plain
          size="small"
          @click="openCreate"
        >
          新增联系人
        </el-button>
      </div>

      <el-table v-loading="loading" :data="rows" border stripe size="small" row-key="id">
        <el-table-column label="姓名" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">
            <span>{{ row.contactName || '—' }}</span>
            <el-tag v-if="row.isPrimary === 1" size="small" type="success" class="supplier-contact__tag">主要</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="角色" width="80">
          <template #default="{ row }">{{ contactRoleLabel(row.contactRole) }}</template>
        </el-table-column>
        <el-table-column label="职务/部门" min-width="130" show-overflow-tooltip>
          <template #default="{ row }">
            {{ [row.contactPosition, row.departmentName].filter(Boolean).join(' / ') || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="手机" width="130">
          <template #default="{ row }">{{ row.mobile || '—' }}</template>
        </el-table-column>
        <el-table-column label="邮箱" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">{{ row.email || '—' }}</template>
        </el-table-column>
        <el-table-column label="固话/传真" min-width="130" show-overflow-tooltip>
          <template #default="{ row }">
            {{ [row.phone, row.fax].filter(Boolean).join(' / ') || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="contactStatusTagType(row.contactStatus)" size="small">
              {{ supplierStatusLabel(row.contactStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.updatedAt || row.createdAt) }}</template>
        </el-table-column>
        <el-table-column v-if="!readonly" label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="hasPermission(PERM.edit)"
              link
              type="primary"
              size="small"
              @click="openEdit(row)"
            >
              编辑
            </el-button>
            <el-button
              v-if="hasPermission(PERM.remove)"
              link
              type="danger"
              size="small"
              @click="handleDelete(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && rows.length === 0" description="暂无联系人" :image-size="60" />
    </template>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'create' ? '新增联系人' : '编辑联系人'"
      width="640px"
      append-to-body
      :close-on-click-modal="false"
    >
      <el-alert
        v-if="dialogMode === 'edit' && !showPlaintext"
        class="supplier-contact__dialog-alert"
        type="info"
        :closable="false"
        show-icon
        title="当前为脱敏展示：手机号/邮箱保持掩码不变将保留原值，重新输入则覆盖原值。"
      />
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="100px" @submit.prevent>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="姓名" prop="contactName">
              <el-input v-model="form.contactName" maxlength="80" placeholder="请输入联系人姓名" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="角色">
              <el-select
                v-model="form.contactRole"
                clearable
                filterable
                allow-create
                default-first-option
                placeholder="请选择联系人角色"
                style="width: 100%"
              >
                <el-option v-for="item in CONTACT_ROLE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="职务">
              <el-input v-model="form.contactPosition" maxlength="80" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属部门">
              <el-input v-model="form.departmentName" maxlength="100" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号">
              <el-input v-model="form.mobile" maxlength="30" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" maxlength="120" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="固话">
              <el-input v-model="form.phone" maxlength="30" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="传真">
              <el-input v-model="form.fax" maxlength="30" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-select v-model="form.contactStatus" style="width: 100%" @change="onStatusChange">
                <el-option v-for="item in SUPPLIER_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="主要联系人">
              <el-switch
                v-model="form.isPrimary"
                :disabled="form.contactStatus === 'DISABLED'"
                active-text="是"
                inactive-text="否"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="选填" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <BzButton @click="dialogVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="saving" @click="submit">保存</BzButton>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.supplier-contact__bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}
.supplier-contact__tips {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.supplier-contact__hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.supplier-contact__tag {
  margin-left: 6px;
}
.supplier-contact__dialog-alert {
  margin-bottom: 12px;
}
</style>
