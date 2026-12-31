<script setup name="SupplierBankPanel" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'

import {
  changeDefaultSupplierBankAccount,
  createSupplierBankAccount,
  deleteSupplierBankAccount,
  listSupplierBankAccounts,
  updateSupplierBankAccount
} from '@/api/gad/supplier'
import {
  CURRENCY_OPTIONS,
  SUPPLIER_STATUS_OPTIONS,
  bankAccountStatusTagType,
  maskBankAccount,
  supplierStatusLabel,
  type SupplierBankAccountUpsertPayload,
  type SupplierBankAccountVO
} from '@/types/gad/supplier'
import { formatDateTime } from '@/utils/gad/common/display'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{
  supplierId: string
  readonly?: boolean
}>()

const PERM = {
  list: 'gad:base:supplier:bank:list',
  add: 'gad:base:supplier:bank:add',
  edit: 'gad:base:supplier:bank:edit',
  remove: 'gad:base:supplier:bank:remove',
  default: 'gad:base:supplier:bank:default'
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

const loading = ref(false)
const rows = ref<SupplierBankAccountVO[]>([])
let loadSeq = 0

async function load(): Promise<void> {
  if (!hasPermission(PERM.list)) {
    rows.value = []
    return
  }
  const seq = ++loadSeq
  loading.value = true
  try {
    const result = await listSupplierBankAccounts(props.supplierId)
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

watch(
  () => props.supplierId,
  () => {
    void load()
  }
)

onMounted(() => {
  void load()
})

// ---------------------------------------------------------------- 表单

interface BankFormState {
  accountName: string
  bankName: string
  bankBranch: string
  bankAccountNo: string
  bankCode: string
  currency: string
  isDefault: boolean
  accountStatus: string
  remark: string
}

function emptyForm(): BankFormState {
  return {
    accountName: '',
    bankName: '',
    bankBranch: '',
    bankAccountNo: '',
    bankCode: '',
    currency: 'CNY',
    isDefault: false,
    accountStatus: 'ACTIVE',
    remark: ''
  }
}

const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit'>('create')
const editingId = ref('')
const editingMasked = ref('')
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<BankFormState>(emptyForm())

function validateBankAccountNo(
  _rule: unknown,
  value: string | undefined,
  callback: (error?: Error) => void
): void {
  const text = String(value ?? '').replace(/\s+/g, '')
  if (text === '') {
    if (dialogMode.value === 'create') {
      callback(new Error('请输入银行账号'))
      return
    }
    callback()
    return
  }
  if (text.length > 64) {
    callback(new Error('银行账号超长，最多 64 位'))
    return
  }
  callback()
}

const formRules: FormRules = {
  accountName: [
    { required: true, message: '请输入账户名称', trigger: 'blur' },
    { max: 200, message: '账户名称最长 200 个字符', trigger: 'blur' }
  ],
  bankName: [
    { required: true, message: '请输入开户银行', trigger: 'blur' },
    { max: 150, message: '开户银行最长 150 个字符', trigger: 'blur' }
  ],
  bankAccountNo: [{ validator: validateBankAccountNo, trigger: 'blur' }]
}

function resetForm(): void {
  Object.assign(form, emptyForm())
  formRef.value?.clearValidate()
}

function openCreate(): void {
  if (props.readonly) return
  if (!hasPermission(PERM.add)) {
    ElMessage.warning('当前用户没有新增供应商银行账户的权限')
    return
  }
  resetForm()
  dialogMode.value = 'create'
  editingId.value = ''
  editingMasked.value = ''
  dialogVisible.value = true
}

function openEdit(row: SupplierBankAccountVO): void {
  if (props.readonly) return
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning('当前用户没有修改供应商银行账户的权限')
    return
  }
  Object.assign(form, {
    accountName: row.accountName ?? '',
    bankName: row.bankName ?? '',
    bankBranch: row.bankBranch ?? '',
    bankAccountNo: '',
    bankCode: row.bankCode ?? '',
    currency: row.currency ?? 'CNY',
    isDefault: row.isDefault === 1,
    accountStatus: row.accountStatus ?? 'ACTIVE',
    remark: row.remark ?? ''
  })
  dialogMode.value = 'edit'
  editingId.value = row.id
  editingMasked.value = row.bankAccountMasked || maskBankAccount(row.bankAccountLast4)
  dialogVisible.value = true
}

function onStatusChange(value: string): void {
  if (value === 'DISABLED') {
    form.isDefault = false
  }
}

function buildPayload(): SupplierBankAccountUpsertPayload {
  return {
    accountName: form.accountName.trim(),
    bankName: form.bankName.trim(),
    bankBranch: form.bankBranch.trim() || null,
    bankAccountNo: form.bankAccountNo.trim() || null,
    bankCode: form.bankCode.trim() || null,
    currency: form.currency.trim() || null,
    isDefault: form.isDefault ? 1 : 0,
    accountStatus: form.accountStatus,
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
      await createSupplierBankAccount(props.supplierId, buildPayload())
      ElMessage.success('银行账户已新增')
    } else {
      await updateSupplierBankAccount(props.supplierId, editingId.value, buildPayload())
      ElMessage.success('银行账户已更新')
    }
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    saving.value = false
  }
}

async function handleSetDefault(row: SupplierBankAccountVO): Promise<void> {
  if (props.readonly) return
  if (!hasPermission(PERM.default)) {
    ElMessage.warning('当前用户没有设置默认银行账户的权限')
    return
  }
  const ok = await ElMessageBox.confirm(
    `确认将账户「${row.accountName || '—'} / ${row.bankName || '—'}」设为默认结算账户？`,
    '设为默认账户',
    { type: 'warning' }
  ).catch(() => false)
  if (!ok) return
  try {
    await changeDefaultSupplierBankAccount(props.supplierId, row.id)
    ElMessage.success('已设为默认账户')
    await load()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

async function handleDelete(row: SupplierBankAccountVO): Promise<void> {
  if (props.readonly) return
  if (!hasPermission(PERM.remove)) {
    ElMessage.warning('当前用户没有删除供应商银行账户的权限')
    return
  }
  const ok = await ElMessageBox.confirm(
    `确认删除银行账户「${row.accountName || '—'} / ${row.bankName || '—'} / ${row.bankAccountMasked || maskBankAccount(row.bankAccountLast4)}」？删除后不可恢复。`,
    '删除银行账户',
    { type: 'warning' }
  ).catch(() => false)
  if (!ok) return
  try {
    await deleteSupplierBankAccount(props.supplierId, row.id)
    ElMessage.success('银行账户已删除')
    await load()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}
</script>

<template>
  <div class="supplier-bank">
    <el-alert
      v-if="!hasPermission(PERM.list)"
      type="warning"
      :closable="false"
      show-icon
      title="当前用户没有查看供应商银行账户的权限（gad:base:supplier:bank:list）。"
    />
    <template v-else>
      <div class="supplier-bank__bar">
        <span class="supplier-bank__hint">
          银行账号明文加密存储，列表仅展示末四位；新增/修改时输入的新账号会被覆盖保存并重新脱敏。
        </span>
        <el-button
          v-if="!readonly && hasPermission(PERM.add)"
          type="primary"
          plain
          size="small"
          @click="openCreate"
        >
          新增银行账户
        </el-button>
      </div>

      <el-table v-loading="loading" :data="rows" border stripe size="small" row-key="id">
        <el-table-column label="账户名称" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">
            <span>{{ row.accountName || '—' }}</span>
            <el-tag v-if="row.isDefault === 1" size="small" type="success" class="supplier-bank__tag">默认</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="开户行" min-width="150" show-overflow-tooltip>
          <template #default="{ row }">
            {{ [row.bankName, row.bankBranch].filter(Boolean).join(' / ') || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="银行账号" width="150">
          <template #default="{ row }">{{ row.bankAccountMasked || maskBankAccount(row.bankAccountLast4) }}</template>
        </el-table-column>
        <el-table-column label="币种" width="70" align="center">
          <template #default="{ row }">{{ row.currency || '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="bankAccountStatusTagType(row.accountStatus)" size="small">
              {{ supplierStatusLabel(row.accountStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="联行号" width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ row.bankCode || '—' }}</template>
        </el-table-column>
        <el-table-column label="备注" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ row.remark || '—' }}</template>
        </el-table-column>
        <el-table-column label="更新时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.updatedAt || row.createdAt) }}</template>
        </el-table-column>
        <el-table-column v-if="!readonly" label="操作" width="190" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.accountStatus === 'ACTIVE' && row.isDefault !== 1 && hasPermission(PERM.default)"
              link
              type="success"
              size="small"
              @click="handleSetDefault(row)"
            >
              设为默认
            </el-button>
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
      <el-empty v-if="!loading && rows.length === 0" description="暂无银行账户" :image-size="60" />
    </template>

    <el-dialog
      v-model="dialogVisible"
      :title="dialogMode === 'create' ? '新增银行账户' : '编辑银行账户'"
      width="640px"
      append-to-body
      :close-on-click-modal="false"
    >
      <el-alert
        v-if="dialogMode === 'edit'"
        class="supplier-bank__dialog-alert"
        type="info"
        :closable="false"
        show-icon
        :title="`当前账号 ${editingMasked}：修改时账号留空将沿用原账号，输入新账号才会覆盖。`"
      />
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="100px" @submit.prevent>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="账户名称" prop="accountName">
              <el-input v-model="form.accountName" maxlength="200" placeholder="请输入账户名称（户名）" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="开户银行" prop="bankName">
              <el-input v-model="form.bankName" maxlength="150" placeholder="请输入开户银行" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="开户支行">
              <el-input v-model="form.bankBranch" maxlength="150" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联行号">
              <el-input v-model="form.bankCode" maxlength="30" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="银行账号" prop="bankAccountNo">
              <el-input
                v-model="form.bankAccountNo"
                maxlength="64"
                autocomplete="off"
                :placeholder="dialogMode === 'create' ? '请输入银行账号（明文仅提交写入，不落库明文）' : '留空则沿用原账号，输入新账号则覆盖'"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="币种">
              <el-select v-model="form.currency" filterable allow-create default-first-option style="width: 100%">
                <el-option v-for="item in CURRENCY_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-select v-model="form.accountStatus" style="width: 100%" @change="onStatusChange">
                <el-option v-for="item in SUPPLIER_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="默认账户">
              <el-switch
                v-model="form.isDefault"
                :disabled="form.accountStatus === 'DISABLED'"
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
.supplier-bank__bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}
.supplier-bank__hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.supplier-bank__tag {
  margin-left: 6px;
}
.supplier-bank__dialog-alert {
  margin-bottom: 12px;
}
</style>
