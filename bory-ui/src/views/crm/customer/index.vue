<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'

import EmployeeSelect from '@/components/gad/common/selector/EmployeeSelect.vue'
import DepartmentSelect from '@/components/gad/common/selector/DepartmentSelect.vue'
import FileAttachment from '@/components/BoryFile/FileAttachment/index.vue'

import {
  addCustomerAddress,
  addCustomerContact,
  changeCustomerStatus,
  createCustomer,
  getCustomer,
  listCustomerAddresses,
  listCustomers,
  listCustomerContacts,
  loadCustomerOptions,
  updateCustomer,
  updateCustomerAddress,
  updateCustomerContact
} from '@/api/crm/customer'
import { resolveGadRefLabel } from '@/api/gad/common/ref-label'
import type {
  CrmCustomerAddressSaveRequest,
  CrmCustomerAddressVO,
  CrmCustomerContactSaveRequest,
  CrmCustomerContactVO,
  CrmCustomerOption,
  CrmCustomerQuery,
  CrmCustomerSaveRequest,
  CrmCustomerVO
} from '@/types/crm/customer'
import { formatDateTime } from '@/utils/gad/common/display'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { useDict } from '@/utils/dict'
import { checkPermi } from '@/utils/permission'

/**
 * CRM-01 客户管理（菜单组件 crm/customer/index）。
 *
 * 后端契约：CrmCustomerController（基路径 `/crm/customer`）
 * - 查询/详情/联系人/地址：`crm:customer:list`
 * - 新增：`crm:customer:add`（POST `/crm/customer`）
 * - 编辑 + 联系人/地址维护：`crm:customer:edit`
 * - 状态变更：`crm:customer:status`（PUT `/{id}/status`，原因必填）
 * - 后端未提供客户/联系人/地址删除接口，因此本页不提供删除操作。
 */

type UiTagType = 'primary' | 'success' | 'info' | 'warning' | 'danger'

interface UiOption {
  label: string
  value: string
  tagType: UiTagType
}

const PERM = {
  list: 'crm:customer:list',
  add: 'crm:customer:add',
  edit: 'crm:customer:edit',
  status: 'crm:customer:status'
} as const

function hasPermission(code: string): boolean {
  return checkPermi([code])
}

const canEdit = computed<boolean>(() => hasPermission(PERM.edit))

function errorMessage(error: unknown): string {
  const normalized = normalizeError(error)
  return normalized.traceId === undefined
    ? normalized.message
    : `${normalized.message}（追踪号 ${normalized.traceId}）`
}

/* ------------------------------------------------------------------ */
/* 字典与兜底选项（与 20261222_crm_08_init.sql 字典初始化保持一致）      */
/* ------------------------------------------------------------------ */

const CUSTOMER_TYPE_FALLBACK: UiOption[] = [
  { value: 'ENTERPRISE', label: '企业', tagType: 'primary' },
  { value: 'INDIVIDUAL', label: '个人', tagType: 'info' },
  { value: 'GOVERNMENT', label: '政府/事业单位', tagType: 'info' },
  { value: 'OTHER', label: '其他', tagType: 'info' }
]

const CUSTOMER_STATUS_FALLBACK: UiOption[] = [
  { value: 'ACTIVE', label: '正常', tagType: 'success' },
  { value: 'INACTIVE', label: '停用', tagType: 'danger' }
]

const CUSTOMER_SOURCE_FALLBACK: UiOption[] = [
  { value: 'EXHIBITION', label: '展会', tagType: 'primary' },
  { value: 'REFERRAL', label: '客户转介绍', tagType: 'success' },
  { value: 'WEBSITE', label: '官网/线上', tagType: 'info' },
  { value: 'PHONE', label: '电话开发', tagType: 'info' },
  { value: 'VISIT', label: '拜访开发', tagType: 'info' },
  { value: 'ADVERTISING', label: '广告推广', tagType: 'info' },
  { value: 'PARTNER', label: '合作伙伴', tagType: 'primary' },
  { value: 'OTHER', label: '其他', tagType: 'info' }
]

const CUSTOMER_CATEGORY_FALLBACK: UiOption[] = [
  { value: 'MANUFACTURING', label: '制造业', tagType: 'primary' },
  { value: 'TECHNOLOGY', label: '科技业', tagType: 'success' },
  { value: 'TRADE', label: '贸易业', tagType: 'info' },
  { value: 'SERVICE', label: '服务业', tagType: 'info' },
  { value: 'OTHER', label: '其他', tagType: 'info' }
]

const CUSTOMER_LEVEL_FALLBACK: UiOption[] = [
  { value: 'A', label: 'A级-核心', tagType: 'success' },
  { value: 'B', label: 'B级-重点', tagType: 'primary' },
  { value: 'C', label: 'C级-普通', tagType: 'info' },
  { value: 'D', label: 'D级-潜在', tagType: 'warning' }
]

const PAYMENT_TERM_FALLBACK: UiOption[] = [
  { value: 'COD', label: '款到发货', tagType: 'success' },
  { value: 'NET30', label: '月结30天', tagType: 'primary' },
  { value: 'NET60', label: '月结60天', tagType: 'info' },
  { value: 'NET90', label: '月结90天', tagType: 'warning' }
]

const CONTACT_STATUS_FALLBACK: UiOption[] = [
  { value: 'ACTIVE', label: '正常', tagType: 'success' },
  { value: 'INACTIVE', label: '停用', tagType: 'danger' }
]

const DECISION_ROLE_FALLBACK: UiOption[] = [
  { value: 'DECISION', label: '决策人', tagType: 'primary' },
  { value: 'TECHNICAL', label: '技术负责人', tagType: 'primary' },
  { value: 'PURCHASING', label: '采购负责人', tagType: 'success' },
  { value: 'FINANCE', label: '财务负责人', tagType: 'warning' },
  { value: 'USER', label: '使用人', tagType: 'info' },
  { value: 'OTHER', label: '其他', tagType: 'info' }
]

const PREFERRED_METHOD_FALLBACK: UiOption[] = [
  { value: 'PHONE', label: '电话', tagType: 'primary' },
  { value: 'EMAIL', label: '邮件', tagType: 'info' },
  { value: 'WECHAT', label: '微信', tagType: 'success' },
  { value: 'OTHER', label: '其他', tagType: 'info' }
]

const ADDRESS_STATUS_FALLBACK: UiOption[] = [
  { value: 'ACTIVE', label: '正常', tagType: 'success' },
  { value: 'INACTIVE', label: '停用', tagType: 'danger' }
]

const ADDRESS_TYPE_FALLBACK: UiOption[] = [
  { value: 'REGISTERED', label: '注册地址', tagType: 'info' },
  { value: 'OFFICE', label: '办公地址', tagType: 'primary' },
  { value: 'SHIPPING', label: '收货地址', tagType: 'success' },
  { value: 'BILLING', label: '开票地址', tagType: 'warning' },
  { value: 'FACTORY', label: '工厂地址', tagType: 'primary' },
  { value: 'OTHER', label: '其他', tagType: 'info' }
]

const {
  crm_customer_type,
  crm_customer_status,
  crm_customer_source,
  crm_customer_category,
  crm_customer_level,
  crm_customer_payment_term,
  crm_contact_status,
  crm_contact_decision_role,
  crm_contact_preferred_method,
  crm_address_status,
  crm_address_type
} = useDict(
  'crm_customer_type',
  'crm_customer_status',
  'crm_customer_source',
  'crm_customer_category',
  'crm_customer_level',
  'crm_customer_payment_term',
  'crm_contact_status',
  'crm_contact_decision_role',
  'crm_contact_preferred_method',
  'crm_address_status',
  'crm_address_type'
)

function toTagType(raw: unknown): UiTagType {
  if (raw === 'primary' || raw === 'success' || raw === 'info' || raw === 'warning' || raw === 'danger') {
    return raw
  }
  return 'info'
}

function normalizeOptions(list: unknown, fallback: UiOption[]): UiOption[] {
  if (!Array.isArray(list) || list.length === 0) return fallback
  const mapped: UiOption[] = []
  list.forEach((item: unknown) => {
    if (item === null || item === undefined || typeof item !== 'object') return
    const record = item as Record<string, unknown>
    const value = record.value === null || record.value === undefined ? '' : String(record.value)
    if (value === '') return
    const label = record.label === null || record.label === undefined ? value : String(record.label)
    mapped.push({ value, label, tagType: toTagType(record.elTagType ?? record.listClass) })
  })
  return mapped.length > 0 ? mapped : fallback
}

const customerTypeOptions = computed<UiOption[]>(() => normalizeOptions(crm_customer_type.value, CUSTOMER_TYPE_FALLBACK))
const customerStatusOptions = computed<UiOption[]>(() => normalizeOptions(crm_customer_status.value, CUSTOMER_STATUS_FALLBACK))
const customerSourceOptions = computed<UiOption[]>(() => normalizeOptions(crm_customer_source.value, CUSTOMER_SOURCE_FALLBACK))
const customerCategoryOptions = computed<UiOption[]>(() => normalizeOptions(crm_customer_category.value, CUSTOMER_CATEGORY_FALLBACK))
const customerLevelOptions = computed<UiOption[]>(() => normalizeOptions(crm_customer_level.value, CUSTOMER_LEVEL_FALLBACK))
const paymentTermOptions = computed<UiOption[]>(() => normalizeOptions(crm_customer_payment_term.value, PAYMENT_TERM_FALLBACK))
const contactStatusOptions = computed<UiOption[]>(() => normalizeOptions(crm_contact_status.value, CONTACT_STATUS_FALLBACK))
const decisionRoleOptions = computed<UiOption[]>(() => normalizeOptions(crm_contact_decision_role.value, DECISION_ROLE_FALLBACK))
const preferredMethodOptions = computed<UiOption[]>(() => normalizeOptions(crm_contact_preferred_method.value, PREFERRED_METHOD_FALLBACK))
const addressStatusOptions = computed<UiOption[]>(() => normalizeOptions(crm_address_status.value, ADDRESS_STATUS_FALLBACK))
const addressTypeOptions = computed<UiOption[]>(() => normalizeOptions(crm_address_type.value, ADDRESS_TYPE_FALLBACK))

function optionLabel(options: UiOption[], value?: string | null): string {
  const key = str(value)
  if (key === '') return '—'
  const hit = options.find((item) => item.value === key)
  return hit ? hit.label : key
}

function optionTagType(options: UiOption[], value?: string | null): UiTagType {
  const key = str(value)
  const hit = options.find((item) => item.value === key)
  return hit ? hit.tagType : 'info'
}

/* ------------------------------------------------------------------ */
/* 通用小工具                                                          */
/* ------------------------------------------------------------------ */

/** 组件清空可能写回 undefined，这里统一安全取字符串 */
function str(value: unknown): string {
  if (value === null || value === undefined) return ''
  return String(value).trim()
}

function nullIfEmpty(value: unknown): string | null {
  const text = str(value)
  return text === '' ? null : text
}

function toNumberOrUndefined(value: number | string | null | undefined): number | undefined {
  if (value === null || value === undefined || value === '') return undefined
  const num = Number(value)
  return Number.isFinite(num) ? num : undefined
}

/* ------------------------------------------------------------------ */
/* 负责人 / 部门 / 上级客户名称解析（VO 只返回 ID，尽力查询 HRM 标签）    */
/* ------------------------------------------------------------------ */

const employeeLabels = reactive<Record<string, string>>({})
const deptLabels = reactive<Record<string, string>>({})
const resolvingEmployeeIds = new Set<string>()
const resolvingDeptIds = new Set<string>()

function ensureEmployeeLabel(id: unknown): void {
  const key = str(id)
  if (key === '' || employeeLabels[key] !== undefined || resolvingEmployeeIds.has(key)) return
  resolvingEmployeeIds.add(key)
  // resolveGadRefLabel 内部吞掉失败并返回 null，这里保留兜底文案，不阻塞页面
  void resolveGadRefLabel('employee', key)
    .then((label) => {
      if (label) employeeLabels[key] = label
    })
    .catch(() => undefined)
    .finally(() => {
      resolvingEmployeeIds.delete(key)
    })
}

function ensureDeptLabel(id: unknown): void {
  const key = str(id)
  if (key === '' || deptLabels[key] !== undefined || resolvingDeptIds.has(key)) return
  resolvingDeptIds.add(key)
  void resolveGadRefLabel('department', key)
    .then((label) => {
      if (label) deptLabels[key] = label
    })
    .catch(() => undefined)
    .finally(() => {
      resolvingDeptIds.delete(key)
    })
}

function employeeLabel(id?: string | null): string {
  const key = str(id)
  if (key === '') return '—'
  return employeeLabels[key] ?? `员工 ${key}`
}

function deptLabel(id?: string | null): string {
  const key = str(id)
  if (key === '') return '—'
  return deptLabels[key] ?? `部门 ${key}`
}

function collectRefIds(list: CrmCustomerVO[]): void {
  list.forEach((row) => {
    if (row.ownerEmployeeId) ensureEmployeeLabel(row.ownerEmployeeId)
    if (row.deptId) ensureDeptLabel(row.deptId)
  })
}

/* ------------------------------------------------------------------ */
/* 列表                                                                */
/* ------------------------------------------------------------------ */

const loading = ref(false)
const rows = ref<CrmCustomerVO[]>([])
const total = ref(0)
const listError = ref('')
let listSeq = 0

const query = reactive<CrmCustomerQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  customerType: '',
  customerStatus: '',
  customerLevel: ''
})

/** 重点客户筛选：''=全部，'1'=是，'0'=否（避免 number 与 '' 混绑） */
const keyCustomerFilter = ref('')

async function getList(): Promise<void> {
  if (!hasPermission(PERM.list)) {
    rows.value = []
    total.value = 0
    listError.value = `当前账号缺少客户查询权限（${PERM.list}）`
    return
  }
  const seq = listSeq + 1
  listSeq = seq
  loading.value = true
  listError.value = ''
  try {
    const result = await listCustomers({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: str(query.keyword) || undefined,
      customerType: str(query.customerType) || undefined,
      customerStatus: str(query.customerStatus) || undefined,
      customerLevel: str(query.customerLevel) || undefined,
      isKeyCustomer: keyCustomerFilter.value === '' ? undefined : Number(keyCustomerFilter.value)
    })
    if (seq !== listSeq) return
    rows.value = result.rows
    total.value = result.total
    collectRefIds(result.rows)
  } catch (error) {
    if (seq !== listSeq) return
    rows.value = []
    total.value = 0
    // 后端/HTTP 错误已由 request.ts 弹窗提示，这里保留内联错误并正确结束 loading
    listError.value = errorMessage(error)
  } finally {
    if (seq === listSeq) loading.value = false
  }
}

function refreshList(): void {
  void getList()
}

function handleQuery(): void {
  query.pageNum = 1
  void getList()
}

function resetQuery(): void {
  query.keyword = ''
  query.customerType = ''
  query.customerStatus = ''
  query.customerLevel = ''
  keyCustomerFilter.value = ''
  query.pageNum = 1
  void getList()
}

function handlePageChange(page: number): void {
  query.pageNum = page
  void getList()
}

function handleSizeChange(size: number): void {
  query.pageSize = size
  query.pageNum = 1
  void getList()
}

/* ------------------------------------------------------------------ */
/* 新增 / 编辑客户抽屉                                                  */
/* ------------------------------------------------------------------ */

interface CustomerFormModel {
  customerName: string
  customerShortName: string
  customerType: string
  customerSource: string
  customerCategory: string
  customerLevel: string
  industryCode: string
  parentCustomerId: string
  countryCode: string
  website: string
  mainPhone: string
  mainEmail: string
  taxpayerNo: string
  registrationNo: string
  legalRepresentative: string
  deptId: string
  ownerEmployeeId: string
  creditLimit: number | undefined
  creditCurrencyCode: string
  paymentTermCode: string
  isKeyCustomer: number
  firstBusinessDate: string
  remarks: string
}

function createEmptyCustomerForm(): CustomerFormModel {
  return {
    customerName: '',
    customerShortName: '',
    customerType: '',
    customerSource: '',
    customerCategory: '',
    customerLevel: '',
    industryCode: '',
    parentCustomerId: '',
    countryCode: '',
    website: '',
    mainPhone: '',
    mainEmail: '',
    taxpayerNo: '',
    registrationNo: '',
    legalRepresentative: '',
    deptId: '',
    ownerEmployeeId: '',
    creditLimit: undefined,
    creditCurrencyCode: '',
    paymentTermCode: '',
    isKeyCustomer: 0,
    firstBusinessDate: '',
    remarks: ''
  }
}

const formVisible = ref(false)
const formMode = ref<'create' | 'edit'>('create')
const formLoading = ref(false)
const formSubmitting = ref(false)
const formError = ref('')
const formModel = reactive<CustomerFormModel>(createEmptyCustomerForm())
let editCustomerId = ''
let editVersion: number | null = null
let formDetailSeq = 0

function onOwnerChange(value: unknown): void {
  formModel.ownerEmployeeId = typeof value === 'string' ? value : ''
}

function onDeptChange(value: unknown): void {
  formModel.deptId = typeof value === 'string' ? value : ''
}

function toCustomerFormModel(detail: CrmCustomerVO): CustomerFormModel {
  return {
    customerName: detail.customerName ?? '',
    customerShortName: detail.customerShortName ?? '',
    customerType: detail.customerType ?? '',
    customerSource: detail.customerSource ?? '',
    customerCategory: detail.customerCategory ?? '',
    customerLevel: detail.customerLevel ?? '',
    industryCode: detail.industryCode ?? '',
    parentCustomerId: detail.parentCustomerId ? String(detail.parentCustomerId) : '',
    countryCode: detail.countryCode ?? '',
    website: detail.website ?? '',
    mainPhone: detail.mainPhone ?? '',
    mainEmail: detail.mainEmail ?? '',
    taxpayerNo: detail.taxpayerNo ?? '',
    registrationNo: detail.registrationNo ?? '',
    legalRepresentative: detail.legalRepresentative ?? '',
    deptId: detail.deptId ? String(detail.deptId) : '',
    ownerEmployeeId: detail.ownerEmployeeId ? String(detail.ownerEmployeeId) : '',
    creditLimit: toNumberOrUndefined(detail.creditLimit),
    creditCurrencyCode: detail.creditCurrencyCode ?? '',
    paymentTermCode: detail.paymentTermCode ?? '',
    isKeyCustomer: detail.isKeyCustomer === 1 ? 1 : 0,
    firstBusinessDate: detail.firstBusinessDate ?? '',
    remarks: detail.remarks ?? ''
  }
}

/* 上级客户远程搜索 */
const parentOptions = ref<CrmCustomerOption[]>([])
const parentOptionsLoading = ref(false)
const parentOptionsError = ref('')
let parentOptionsSeq = 0

const parentSelectOptions = computed<CrmCustomerOption[]>(() =>
  parentOptions.value.filter((item: CrmCustomerOption) => item.id !== editCustomerId)
)

async function loadParentOptions(keyword: string): Promise<void> {
  if (!hasPermission(PERM.list)) return
  const seq = parentOptionsSeq + 1
  parentOptionsSeq = seq
  parentOptionsLoading.value = true
  parentOptionsError.value = ''
  try {
    const list = await loadCustomerOptions(keyword, 20)
    if (seq !== parentOptionsSeq) return
    const currentId = str(formModel.parentCustomerId)
    // 保留当前已选上级客户，避免远程搜索后回显丢失；同时排除正在编辑的客户自身
    const kept = currentId !== '' && currentId !== editCustomerId
      ? parentOptions.value.filter((item: CrmCustomerOption) => item.id === currentId)
      : []
    const merged = kept.slice()
    list.forEach((item) => {
      if (item.id === editCustomerId) return
      if (merged.some((exist: CrmCustomerOption) => exist.id === item.id)) return
      merged.push(item)
    })
    parentOptions.value = merged
  } catch (error) {
    if (seq !== parentOptionsSeq) return
    parentOptionsError.value = errorMessage(error)
  } finally {
    if (seq === parentOptionsSeq) parentOptionsLoading.value = false
  }
}

function searchParentCustomers(keyword: string): void {
  void loadParentOptions(keyword ?? '')
}

async function ensureParentOption(parentId: string): Promise<void> {
  if (parentId === '') return
  if (parentOptions.value.some((item: CrmCustomerOption) => item.id === parentId)) return
  if (hasPermission(PERM.list)) {
    try {
      const parent = await getCustomer(parentId)
      if (!parentOptions.value.some((item: CrmCustomerOption) => item.id === parentId)) {
        const name = parent.customerName ?? ''
        const code = parent.customerCode ?? ''
        parentOptions.value = [
          { id: parentId, customerName: name, customerCode: code, label: code ? `${code} - ${name}` : name },
          ...parentOptions.value
        ]
      }
      return
    } catch {
      // 回显上级客户名称失败不阻塞编辑，退化为「客户 ID」兜底（request.ts 已提示后端/HTTP 错误）
    }
  }
  if (!parentOptions.value.some((item: CrmCustomerOption) => item.id === parentId)) {
    parentOptions.value = [
      { id: parentId, customerName: '', customerCode: '', label: `客户 ${parentId}` },
      ...parentOptions.value
    ]
  }
}

function openCreateForm(): void {
  if (!hasPermission(PERM.add)) {
    ElMessage.warning(`当前账号缺少新增客户权限（${PERM.add}）`)
    return
  }
  formMode.value = 'create'
  formDetailSeq += 1
  formLoading.value = false
  editCustomerId = ''
  editVersion = null
  parentOptions.value = []
  parentOptionsError.value = ''
  Object.assign(formModel, createEmptyCustomerForm())
  formError.value = ''
  formVisible.value = true
  void loadParentOptions('')
}

async function openEditForm(row: CrmCustomerVO): Promise<void> {
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少编辑客户权限（${PERM.edit}）`)
    return
  }
  const seq = formDetailSeq + 1
  formDetailSeq = seq
  formMode.value = 'edit'
  editCustomerId = row.id
  editVersion = null
  parentOptions.value = []
  parentOptionsError.value = ''
  formError.value = ''
  Object.assign(formModel, createEmptyCustomerForm())
  formVisible.value = true
  formLoading.value = true
  try {
    const detail = await getCustomer(row.id)
    if (seq !== formDetailSeq) return
    editVersion = typeof detail.version === 'number' && Number.isFinite(detail.version)
      ? detail.version
      : toNumberOrUndefined(detail.version) ?? null
    Object.assign(formModel, toCustomerFormModel(detail))
    void loadParentOptions('')
    if (detail.parentCustomerId) void ensureParentOption(String(detail.parentCustomerId))
  } catch (error) {
    if (seq !== formDetailSeq) return
    formError.value = errorMessage(error)
  } finally {
    if (seq === formDetailSeq) formLoading.value = false
  }
}

function validateCustomerForm(): string | null {
  const name = str(formModel.customerName)
  if (name === '') return '请填写客户名称'
  if (name.length > 200) return '客户名称不能超过 200 个字符'
  if (str(formModel.customerShortName).length > 100) return '客户简称不能超过 100 个字符'
  if (str(formModel.industryCode).length > 32) return '行业编码不能超过 32 个字符'
  if (str(formModel.countryCode).length > 8) return '国家/地区代码不能超过 8 个字符'
  if (str(formModel.website).length > 255) return '官网地址不能超过 255 个字符'
  if (str(formModel.mainPhone).length > 40) return '主要电话不能超过 40 个字符'
  if (str(formModel.mainEmail).length > 160) return '主邮箱不能超过 160 个字符'
  if (str(formModel.taxpayerNo).length > 64) return '纳税人识别号不能超过 64 个字符'
  if (str(formModel.registrationNo).length > 64) return '注册号不能超过 64 个字符'
  if (str(formModel.legalRepresentative).length > 100) return '法定代表人不能超过 100 个字符'
  if (str(formModel.creditCurrencyCode).length > 12) return '授信币种不能超过 12 个字符'
  if (typeof formModel.creditLimit === 'number' && formModel.creditLimit < 0) return '授信额度不能为负数'
  if (str(formModel.remarks).length > 1000) return '备注不能超过 1000 个字符'
  return null
}

function buildCustomerPayload(): CrmCustomerSaveRequest {
  return {
    customerName: str(formModel.customerName),
    customerShortName: nullIfEmpty(formModel.customerShortName),
    customerType: nullIfEmpty(formModel.customerType),
    customerSource: nullIfEmpty(formModel.customerSource),
    customerCategory: nullIfEmpty(formModel.customerCategory),
    customerLevel: nullIfEmpty(formModel.customerLevel),
    industryCode: nullIfEmpty(formModel.industryCode),
    parentCustomerId: nullIfEmpty(formModel.parentCustomerId),
    countryCode: nullIfEmpty(formModel.countryCode),
    website: nullIfEmpty(formModel.website),
    mainPhone: nullIfEmpty(formModel.mainPhone),
    mainEmail: nullIfEmpty(formModel.mainEmail),
    taxpayerNo: nullIfEmpty(formModel.taxpayerNo),
    registrationNo: nullIfEmpty(formModel.registrationNo),
    legalRepresentative: nullIfEmpty(formModel.legalRepresentative),
    deptId: nullIfEmpty(formModel.deptId),
    ownerEmployeeId: nullIfEmpty(formModel.ownerEmployeeId),
    creditLimit: typeof formModel.creditLimit === 'number' && Number.isFinite(formModel.creditLimit)
      ? formModel.creditLimit
      : null,
    creditCurrencyCode: nullIfEmpty(formModel.creditCurrencyCode),
    paymentTermCode: nullIfEmpty(formModel.paymentTermCode),
    isKeyCustomer: formModel.isKeyCustomer === 1 ? 1 : 0,
    firstBusinessDate: nullIfEmpty(formModel.firstBusinessDate),
    remarks: nullIfEmpty(formModel.remarks),
    version: formMode.value === 'edit' ? editVersion : null
  }
}

async function submitCustomerForm(): Promise<void> {
  if (formSubmitting.value) return
  formError.value = ''
  const validation = validateCustomerForm()
  if (validation !== null) {
    formError.value = validation
    return
  }
  if (formMode.value === 'edit' && (editVersion === null || !Number.isFinite(editVersion))) {
    formError.value = '缺少版本号，请关闭后重新打开编辑'
    return
  }
  const payload = buildCustomerPayload()
  formSubmitting.value = true
  try {
    if (formMode.value === 'create') {
      await createCustomer(payload)
      ElMessage.success('客户创建成功')
      formVisible.value = false
      void getList()
    } else {
      const targetId = editCustomerId
      await updateCustomer(targetId, { ...payload, version: editVersion })
      ElMessage.success('客户保存成功')
      formVisible.value = false
      void getList()
      if (detailVisible.value && detailCustomer.value && detailCustomer.value.id === targetId) {
        void loadDetail(targetId)
      }
    }
  } catch (error) {
    // 后端错误（含 409 乐观锁冲突）已由 request.ts 弹窗提示，同时保留抽屉内联错误
    formError.value = errorMessage(error)
  } finally {
    formSubmitting.value = false
  }
}

/* ------------------------------------------------------------------ */
/* 状态变更弹窗                                                        */
/* ------------------------------------------------------------------ */

const statusDialogVisible = ref(false)
const statusSubmitting = ref(false)
const statusError = ref('')
const statusTarget = ref<CrmCustomerVO | null>(null)
const statusForm = reactive({
  customerStatus: '',
  statusReason: ''
})

function openStatusDialog(row: CrmCustomerVO): void {
  if (!hasPermission(PERM.status)) {
    ElMessage.warning(`当前账号缺少客户状态变更权限（${PERM.status}）`)
    return
  }
  statusTarget.value = row
  statusForm.customerStatus = row.customerStatus === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE'
  statusForm.statusReason = ''
  statusError.value = ''
  statusDialogVisible.value = true
}

async function submitStatusChange(): Promise<void> {
  if (statusSubmitting.value) return
  const target = statusTarget.value
  if (!target) {
    statusError.value = '未选择要变更状态的客户'
    return
  }
  statusError.value = ''
  const nextStatus = str(statusForm.customerStatus)
  const reason = str(statusForm.statusReason)
  if (nextStatus === '') {
    statusError.value = '请选择目标状态'
    return
  }
  if (nextStatus === (target.customerStatus ?? '')) {
    statusError.value = '目标状态不能与当前状态相同'
    return
  }
  if (reason === '') {
    statusError.value = '请填写状态变更原因'
    return
  }
  if (reason.length > 500) {
    statusError.value = '状态变更原因不能超过 500 个字符'
    return
  }
  statusSubmitting.value = true
  try {
    await changeCustomerStatus(target.id, {
      customerStatus: nextStatus,
      statusReason: reason
    })
    ElMessage.success('客户状态已更新')
    statusDialogVisible.value = false
    void getList()
    if (detailVisible.value && detailCustomer.value && detailCustomer.value.id === target.id) {
      void loadDetail(target.id)
    }
  } catch (error) {
    statusError.value = errorMessage(error)
  } finally {
    statusSubmitting.value = false
  }
}

/* ------------------------------------------------------------------ */
/* 详情抽屉（基本信息 / 联系人 / 地址 / 附件）                          */
/* ------------------------------------------------------------------ */

const detailVisible = ref(false)
const detailLoading = ref(false)
const detailError = ref('')
const detailCustomer = ref<CrmCustomerVO | null>(null)
const detailTab = ref<string>('basic')
const customerNameCache = reactive<Record<string, string>>({})
let detailSeq = 0
let detailCustomerId = ''

const parentCustomerText = computed<string>(() => {
  const detail = detailCustomer.value
  const parentId = detail?.parentCustomerId ? String(detail.parentCustomerId) : ''
  if (parentId === '') return '—'
  return customerNameCache[parentId] ?? `客户 ${parentId}`
})

function resolveParentCustomerName(parentId: string, seq: number): void {
  if (parentId === '' || customerNameCache[parentId] !== undefined) return
  if (!hasPermission(PERM.list)) return
  void getCustomer(parentId)
    .then((parent) => {
      if (seq !== detailSeq) return
      customerNameCache[parentId] = parent.customerName ?? `客户 ${parentId}`
    })
    .catch(() => {
      // 名称解析失败不阻塞详情展示，保留「客户 ID」兜底（request.ts 已提示后端/HTTP 错误）
    })
}

async function loadDetail(customerId: string): Promise<void> {
  detailCustomerId = customerId
  const seq = detailSeq + 1
  detailSeq = seq
  detailLoading.value = true
  detailError.value = ''
  try {
    const detail = await getCustomer(customerId)
    if (seq !== detailSeq) return
    detailCustomer.value = detail
    if (detail.ownerEmployeeId) ensureEmployeeLabel(detail.ownerEmployeeId)
    if (detail.deptId) ensureDeptLabel(detail.deptId)
    if (detail.parentCustomerId) resolveParentCustomerName(String(detail.parentCustomerId), seq)
  } catch (error) {
    if (seq !== detailSeq) return
    detailCustomer.value = null
    detailError.value = errorMessage(error)
  } finally {
    if (seq === detailSeq) detailLoading.value = false
  }
}

function openDetail(row: CrmCustomerVO): void {
  detailVisible.value = true
  detailTab.value = 'basic'
  detailCustomer.value = null
  detailError.value = ''
  contacts.value = []
  addresses.value = []
  contactsError.value = ''
  addressesError.value = ''
  void loadDetail(row.id)
  void loadContacts(row.id)
  void loadAddresses(row.id)
}

function retryDetail(): void {
  if (detailCustomerId !== '') {
    void loadDetail(detailCustomerId)
  }
}

/* ------------------------------ 联系人 ------------------------------ */

const contacts = ref<CrmCustomerContactVO[]>([])
const contactsLoading = ref(false)
const contactsError = ref('')
const contactActionId = ref('')
let contactsSeq = 0

async function loadContacts(customerId: string): Promise<void> {
  const seq = contactsSeq + 1
  contactsSeq = seq
  contactsLoading.value = true
  contactsError.value = ''
  try {
    const result = await listCustomerContacts(customerId)
    if (seq !== contactsSeq) return
    contacts.value = result
  } catch (error) {
    if (seq !== contactsSeq) return
    contacts.value = []
    contactsError.value = errorMessage(error)
  } finally {
    if (seq === contactsSeq) contactsLoading.value = false
  }
}

function refreshContacts(): void {
  const detail = detailCustomer.value
  if (!detail) return
  void loadContacts(detail.id)
}

interface ContactFormModel {
  contactName: string
  departmentName: string
  positionName: string
  mobile: string
  telephone: string
  email: string
  wechatOrMessaging: string
  decisionRole: string
  preferredContactMethod: string
  isPrimary: number
  contactStatus: string
  remarks: string
}

function createEmptyContactForm(): ContactFormModel {
  return {
    contactName: '',
    departmentName: '',
    positionName: '',
    mobile: '',
    telephone: '',
    email: '',
    wechatOrMessaging: '',
    decisionRole: '',
    preferredContactMethod: '',
    isPrimary: 0,
    contactStatus: 'ACTIVE',
    remarks: ''
  }
}

const contactDialogVisible = ref(false)
const contactDialogMode = ref<'create' | 'edit'>('create')
const contactSubmitting = ref(false)
const contactFormError = ref('')
const contactForm = reactive<ContactFormModel>(createEmptyContactForm())
let editContactId = ''

const contactPrimaryDisabled = computed<boolean>(() => str(contactForm.contactStatus) === 'INACTIVE')

function onContactStatusChange(value: unknown): void {
  const next = str(value)
  contactForm.contactStatus = next
  // 后端规则：停用联系人强制非主要联系人
  if (next === 'INACTIVE') contactForm.isPrimary = 0
}

function openContactCreate(): void {
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少维护联系人权限（${PERM.edit}）`)
    return
  }
  if (!detailCustomer.value) return
  contactDialogMode.value = 'create'
  editContactId = ''
  Object.assign(contactForm, createEmptyContactForm())
  contactFormError.value = ''
  contactDialogVisible.value = true
}

function openContactEdit(row: CrmCustomerContactVO): void {
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少维护联系人权限（${PERM.edit}）`)
    return
  }
  contactDialogMode.value = 'edit'
  editContactId = row.id
  Object.assign(contactForm, {
    contactName: row.contactName ?? '',
    departmentName: row.departmentName ?? '',
    positionName: row.positionName ?? '',
    mobile: row.mobile ?? '',
    telephone: row.telephone ?? '',
    email: row.email ?? '',
    wechatOrMessaging: row.wechatOrMessaging ?? '',
    decisionRole: row.decisionRole ?? '',
    preferredContactMethod: row.preferredContactMethod ?? '',
    isPrimary: row.isPrimary === 1 ? 1 : 0,
    contactStatus: row.contactStatus ?? 'ACTIVE',
    remarks: row.remarks ?? ''
  } satisfies ContactFormModel)
  contactFormError.value = ''
  contactDialogVisible.value = true
}

function validateContactForm(): string | null {
  const name = str(contactForm.contactName)
  if (name === '') return '请填写联系人姓名'
  if (name.length > 100) return '联系人姓名不能超过 100 个字符'
  if (str(contactForm.departmentName).length > 100) return '部门不能超过 100 个字符'
  if (str(contactForm.positionName).length > 100) return '职位不能超过 100 个字符'
  if (str(contactForm.mobile).length > 40) return '手机不能超过 40 个字符'
  if (str(contactForm.telephone).length > 40) return '电话不能超过 40 个字符'
  if (str(contactForm.email).length > 160) return '邮箱不能超过 160 个字符'
  if (str(contactForm.wechatOrMessaging).length > 100) return '微信/即时通讯不能超过 100 个字符'
  if (str(contactForm.remarks).length > 1000) return '备注不能超过 1000 个字符'
  return null
}

function buildContactPayload(source: {
  contactName: string
  departmentName: string
  positionName: string
  mobile: string
  telephone: string
  email: string
  wechatOrMessaging: string
  decisionRole: string
  preferredContactMethod: string
  isPrimary: number
  contactStatus: string
  remarks: string
}): CrmCustomerContactSaveRequest {
  const status = str(source.contactStatus) || 'ACTIVE'
  return {
    contactName: str(source.contactName),
    departmentName: nullIfEmpty(source.departmentName),
    positionName: nullIfEmpty(source.positionName),
    mobile: nullIfEmpty(source.mobile),
    telephone: nullIfEmpty(source.telephone),
    email: nullIfEmpty(source.email),
    wechatOrMessaging: nullIfEmpty(source.wechatOrMessaging),
    decisionRole: nullIfEmpty(source.decisionRole),
    preferredContactMethod: nullIfEmpty(source.preferredContactMethod),
    // 停用联系人强制非主要，与后端规则保持一致
    isPrimary: status === 'INACTIVE' ? 0 : source.isPrimary === 1 ? 1 : 0,
    contactStatus: status,
    remarks: nullIfEmpty(source.remarks)
  }
}

async function submitContactForm(): Promise<void> {
  if (contactSubmitting.value) return
  const detail = detailCustomer.value
  if (!detail) {
    contactFormError.value = '客户信息尚未加载完成'
    return
  }
  contactFormError.value = ''
  const validation = validateContactForm()
  if (validation !== null) {
    contactFormError.value = validation
    return
  }
  const payload = buildContactPayload(contactForm)
  contactSubmitting.value = true
  try {
    if (contactDialogMode.value === 'create') {
      await addCustomerContact(detail.id, payload)
      ElMessage.success('联系人已新增')
    } else {
      await updateCustomerContact(editContactId, payload)
      ElMessage.success('联系人已保存')
    }
    contactDialogVisible.value = false
    void loadContacts(detail.id)
  } catch (error) {
    // 后端错误已由 request.ts 弹窗提示，同时保留对话框内联错误
    contactFormError.value = errorMessage(error)
  } finally {
    contactSubmitting.value = false
  }
}

async function setPrimaryContact(row: CrmCustomerContactVO): Promise<void> {
  const detail = detailCustomer.value
  if (!detail) return
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少维护联系人权限（${PERM.edit}）`)
    return
  }
  if (row.isPrimary === 1) return
  if (row.contactStatus === 'INACTIVE') {
    ElMessage.warning('已停用的联系人不能设为主要联系人')
    return
  }
  contactActionId.value = row.id
  contactsError.value = ''
  try {
    await updateCustomerContact(row.id, buildContactPayload({
      contactName: row.contactName ?? '',
      departmentName: row.departmentName ?? '',
      positionName: row.positionName ?? '',
      mobile: row.mobile ?? '',
      telephone: row.telephone ?? '',
      email: row.email ?? '',
      wechatOrMessaging: row.wechatOrMessaging ?? '',
      decisionRole: row.decisionRole ?? '',
      preferredContactMethod: row.preferredContactMethod ?? '',
      isPrimary: 1,
      contactStatus: row.contactStatus ?? 'ACTIVE',
      remarks: row.remarks ?? ''
    }))
    ElMessage.success('已设为主要联系人')
    void loadContacts(detail.id)
  } catch (error) {
    contactsError.value = errorMessage(error)
  } finally {
    if (contactActionId.value === row.id) contactActionId.value = ''
  }
}

/* ------------------------------ 地址 ------------------------------ */

const addresses = ref<CrmCustomerAddressVO[]>([])
const addressesLoading = ref(false)
const addressesError = ref('')
const addressActionId = ref('')
let addressesSeq = 0

async function loadAddresses(customerId: string): Promise<void> {
  const seq = addressesSeq + 1
  addressesSeq = seq
  addressesLoading.value = true
  addressesError.value = ''
  try {
    const result = await listCustomerAddresses(customerId)
    if (seq !== addressesSeq) return
    addresses.value = result
  } catch (error) {
    if (seq !== addressesSeq) return
    addresses.value = []
    addressesError.value = errorMessage(error)
  } finally {
    if (seq === addressesSeq) addressesLoading.value = false
  }
}

function refreshAddresses(): void {
  const detail = detailCustomer.value
  if (!detail) return
  void loadAddresses(detail.id)
}

interface AddressFormModel {
  addressName: string
  addressType: string
  countryCode: string
  province: string
  city: string
  district: string
  postalCode: string
  addressLine: string
  contactName: string
  contactPhone: string
  isDefault: number
  addressStatus: string
  remarks: string
}

function createEmptyAddressForm(): AddressFormModel {
  return {
    addressName: '',
    addressType: '',
    countryCode: '',
    province: '',
    city: '',
    district: '',
    postalCode: '',
    addressLine: '',
    contactName: '',
    contactPhone: '',
    isDefault: 0,
    addressStatus: 'ACTIVE',
    remarks: ''
  }
}

const addressDialogVisible = ref(false)
const addressDialogMode = ref<'create' | 'edit'>('create')
const addressSubmitting = ref(false)
const addressFormError = ref('')
const addressForm = reactive<AddressFormModel>(createEmptyAddressForm())
let editAddressId = ''

const addressDefaultDisabled = computed<boolean>(() => str(addressForm.addressStatus) === 'INACTIVE')

function onAddressStatusChange(value: unknown): void {
  const next = str(value)
  addressForm.addressStatus = next
  // 后端规则：停用地址强制非默认地址
  if (next === 'INACTIVE') addressForm.isDefault = 0
}

function openAddressCreate(): void {
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少维护地址权限（${PERM.edit}）`)
    return
  }
  if (!detailCustomer.value) return
  addressDialogMode.value = 'create'
  editAddressId = ''
  Object.assign(addressForm, createEmptyAddressForm())
  addressFormError.value = ''
  addressDialogVisible.value = true
}

function openAddressEdit(row: CrmCustomerAddressVO): void {
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少维护地址权限（${PERM.edit}）`)
    return
  }
  addressDialogMode.value = 'edit'
  editAddressId = row.id
  Object.assign(addressForm, {
    addressName: row.addressName ?? '',
    addressType: row.addressType ?? '',
    countryCode: row.countryCode ?? '',
    province: row.province ?? '',
    city: row.city ?? '',
    district: row.district ?? '',
    postalCode: row.postalCode ?? '',
    addressLine: row.addressLine ?? '',
    contactName: row.contactName ?? '',
    contactPhone: row.contactPhone ?? '',
    isDefault: row.isDefault === 1 ? 1 : 0,
    addressStatus: row.addressStatus ?? 'ACTIVE',
    remarks: row.remarks ?? ''
  } satisfies AddressFormModel)
  addressFormError.value = ''
  addressDialogVisible.value = true
}

function validateAddressForm(): string | null {
  if (str(addressForm.addressName) === '') return '请填写地址名称'
  if (str(addressForm.addressName).length > 100) return '地址名称不能超过 100 个字符'
  if (str(addressForm.addressType) === '') return '请选择地址类型'
  if (str(addressForm.countryCode).length > 8) return '国家/地区代码不能超过 8 个字符'
  if (str(addressForm.province).length > 80) return '省份不能超过 80 个字符'
  if (str(addressForm.city).length > 80) return '城市不能超过 80 个字符'
  if (str(addressForm.district).length > 80) return '区县不能超过 80 个字符'
  if (str(addressForm.postalCode).length > 24) return '邮编不能超过 24 个字符'
  if (str(addressForm.addressLine) === '') return '请填写详细地址'
  if (str(addressForm.addressLine).length > 500) return '详细地址不能超过 500 个字符'
  if (str(addressForm.contactName).length > 100) return '联系人不能超过 100 个字符'
  if (str(addressForm.contactPhone).length > 40) return '联系电话不能超过 40 个字符'
  if (str(addressForm.remarks).length > 500) return '备注不能超过 500 个字符'
  return null
}

function buildAddressPayload(source: {
  addressName: string
  addressType: string
  countryCode: string
  province: string
  city: string
  district: string
  postalCode: string
  addressLine: string
  contactName: string
  contactPhone: string
  isDefault: number
  addressStatus: string
  remarks: string
}): CrmCustomerAddressSaveRequest {
  const status = str(source.addressStatus) || 'ACTIVE'
  return {
    addressName: str(source.addressName),
    addressType: str(source.addressType),
    countryCode: nullIfEmpty(source.countryCode),
    province: nullIfEmpty(source.province),
    city: nullIfEmpty(source.city),
    district: nullIfEmpty(source.district),
    postalCode: nullIfEmpty(source.postalCode),
    addressLine: str(source.addressLine),
    contactName: nullIfEmpty(source.contactName),
    contactPhone: nullIfEmpty(source.contactPhone),
    // 停用地址强制非默认，与后端规则保持一致
    isDefault: status === 'INACTIVE' ? 0 : source.isDefault === 1 ? 1 : 0,
    addressStatus: status,
    remarks: nullIfEmpty(source.remarks)
  }
}

async function submitAddressForm(): Promise<void> {
  if (addressSubmitting.value) return
  const detail = detailCustomer.value
  if (!detail) {
    addressFormError.value = '客户信息尚未加载完成'
    return
  }
  addressFormError.value = ''
  const validation = validateAddressForm()
  if (validation !== null) {
    addressFormError.value = validation
    return
  }
  const payload = buildAddressPayload(addressForm)
  addressSubmitting.value = true
  try {
    if (addressDialogMode.value === 'create') {
      await addCustomerAddress(detail.id, payload)
      ElMessage.success('地址已新增')
    } else {
      await updateCustomerAddress(editAddressId, payload)
      ElMessage.success('地址已保存')
    }
    addressDialogVisible.value = false
    void loadAddresses(detail.id)
  } catch (error) {
    // 后端错误已由 request.ts 弹窗提示，同时保留对话框内联错误
    addressFormError.value = errorMessage(error)
  } finally {
    addressSubmitting.value = false
  }
}

async function setDefaultAddress(row: CrmCustomerAddressVO): Promise<void> {
  const detail = detailCustomer.value
  if (!detail) return
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning(`当前账号缺少维护地址权限（${PERM.edit}）`)
    return
  }
  if (row.isDefault === 1) return
  if (row.addressStatus === 'INACTIVE') {
    ElMessage.warning('已停用的地址不能设为默认地址')
    return
  }
  addressActionId.value = row.id
  addressesError.value = ''
  try {
    await updateCustomerAddress(row.id, buildAddressPayload({
      addressName: row.addressName ?? '',
      addressType: row.addressType ?? '',
      countryCode: row.countryCode ?? '',
      province: row.province ?? '',
      city: row.city ?? '',
      district: row.district ?? '',
      postalCode: row.postalCode ?? '',
      addressLine: row.addressLine ?? '',
      contactName: row.contactName ?? '',
      contactPhone: row.contactPhone ?? '',
      isDefault: 1,
      addressStatus: row.addressStatus ?? 'ACTIVE',
      remarks: row.remarks ?? ''
    }))
    ElMessage.success('已设为默认地址')
    void loadAddresses(detail.id)
  } catch (error) {
    addressesError.value = errorMessage(error)
  } finally {
    if (addressActionId.value === row.id) addressActionId.value = ''
  }
}

/* ------------------------------------------------------------------ */
/* 初始化                                                              */
/* ------------------------------------------------------------------ */

onMounted(() => {
  void getList()
})
</script>

<template>
  <div class="app-container customer-page">
    <el-card shadow="never" class="search-card">
      <el-form :inline="true" :model="query" @submit.prevent>
        <el-form-item label="关键词">
          <el-input
            v-model="query.keyword"
            placeholder="客户名称/编号"
            clearable
            style="width: 200px"
            @keyup.enter="handleQuery"
          />
        </el-form-item>
        <el-form-item label="客户类型">
          <el-select v-model="query.customerType" placeholder="全部" clearable style="width: 140px">
            <el-option v-for="opt in customerTypeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="客户状态">
          <el-select v-model="query.customerStatus" placeholder="全部" clearable style="width: 120px">
            <el-option v-for="opt in customerStatusOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="客户等级">
          <el-select v-model="query.customerLevel" placeholder="全部" clearable style="width: 140px">
            <el-option v-for="opt in customerLevelOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="重点客户">
          <el-select v-model="keyCustomerFilter" placeholder="全部" clearable style="width: 100px">
            <el-option label="是" value="1" />
            <el-option label="否" value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleQuery">查询</el-button>
          <el-button @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" class="table-card">
      <div class="table-toolbar">
        <el-button v-hasPermi="['crm:customer:add']" type="primary" @click="openCreateForm">新增客户</el-button>
        <el-button :loading="loading" @click="refreshList">刷新</el-button>
      </div>

      <el-alert
        v-if="listError"
        :title="listError"
        type="error"
        show-icon
        :closable="false"
        class="page-alert"
      />

      <el-table v-loading="loading" :data="rows" border size="small" row-key="id" empty-text="暂无客户数据">
        <el-table-column label="客户编号" prop="customerCode" width="150" show-overflow-tooltip />
        <el-table-column label="客户名称" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="customer-name-cell">
              <span>{{ row.customerName }}</span>
              <span v-if="row.customerShortName" class="sub-text">（{{ row.customerShortName }}）</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="客户类型" width="110" align="center">
          <template #default="{ row }">{{ optionLabel(customerTypeOptions, row.customerType) }}</template>
        </el-table-column>
        <el-table-column label="客户等级" width="110" align="center">
          <template #default="{ row }">{{ optionLabel(customerLevelOptions, row.customerLevel) }}</template>
        </el-table-column>
        <el-table-column label="客户状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="optionTagType(customerStatusOptions, row.customerStatus)" size="small" effect="light">
              {{ optionLabel(customerStatusOptions, row.customerStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="负责人" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ employeeLabel(row.ownerEmployeeId) }}</template>
        </el-table-column>
        <el-table-column label="部门" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ deptLabel(row.deptId) }}</template>
        </el-table-column>
        <el-table-column label="重点客户" width="90" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.isKeyCustomer === 1" type="warning" size="small">是</el-tag>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="160" align="center">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row as CrmCustomerVO)">详情</el-button>
            <el-button
              v-hasPermi="['crm:customer:edit']"
              link
              type="primary"
              @click="openEditForm(row as CrmCustomerVO)"
            >编辑</el-button>
            <el-button
              v-hasPermi="['crm:customer:status']"
              link
              type="primary"
              @click="openStatusDialog(row as CrmCustomerVO)"
            >状态变更</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          :current-page="query.pageNum"
          :page-size="query.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handlePageChange"
        />
      </div>
    </el-card>

    <!-- 新增 / 编辑客户 -->
    <el-drawer
      v-model="formVisible"
      :title="formMode === 'create' ? '新增客户' : '编辑客户'"
      size="760px"
      :close-on-click-modal="false"
      destroy-on-close
    >
      <div v-loading="formLoading" class="drawer-body">
        <el-alert
          v-if="formError"
          :title="formError"
          type="error"
          show-icon
          :closable="false"
          class="page-alert"
        />
        <el-alert
          v-if="formMode === 'create'"
          title="新建客户默认状态为「正常」，默认为企业客户；如需停用请在创建后使用「状态变更」。"
          type="info"
          show-icon
          :closable="false"
          class="page-alert"
        />

        <el-form :model="formModel" label-width="110px" @submit.prevent>
          <el-divider content-position="left">基本信息</el-divider>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="客户名称" required>
                <el-input v-model="formModel.customerName" maxlength="200" placeholder="请输入客户名称" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="客户简称">
                <el-input v-model="formModel.customerShortName" maxlength="100" placeholder="请输入客户简称" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="客户类型">
                <el-select v-model="formModel.customerType" placeholder="请选择客户类型" clearable style="width: 100%">
                  <el-option v-for="opt in customerTypeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="客户来源">
                <el-select v-model="formModel.customerSource" placeholder="请选择客户来源" clearable style="width: 100%">
                  <el-option v-for="opt in customerSourceOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="客户分类">
                <el-select v-model="formModel.customerCategory" placeholder="请选择客户分类" clearable style="width: 100%">
                  <el-option v-for="opt in customerCategoryOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="客户等级">
                <el-select v-model="formModel.customerLevel" placeholder="请选择客户等级" clearable style="width: 100%">
                  <el-option v-for="opt in customerLevelOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>

          <el-divider content-position="left">联系与资质</el-divider>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="主要电话">
                <el-input v-model="formModel.mainPhone" maxlength="40" placeholder="请输入主要联系电话" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="主邮箱">
                <el-input v-model="formModel.mainEmail" maxlength="160" placeholder="请输入主邮箱" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="官网">
                <el-input v-model="formModel.website" maxlength="255" placeholder="请输入官网地址" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="国家/地区">
                <el-input v-model="formModel.countryCode" maxlength="8" placeholder="国家/地区代码，如 CN" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="行业编码">
                <el-input v-model="formModel.industryCode" maxlength="32" placeholder="请输入行业编码" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="法定代表人">
                <el-input v-model="formModel.legalRepresentative" maxlength="100" placeholder="请输入法定代表人" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="纳税人识别号">
                <el-input v-model="formModel.taxpayerNo" maxlength="64" placeholder="请输入纳税人识别号" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="注册号">
                <el-input v-model="formModel.registrationNo" maxlength="64" placeholder="请输入注册号" />
              </el-form-item>
            </el-col>
          </el-row>

          <el-divider content-position="left">归属与授信</el-divider>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="上级客户">
                <el-select
                  v-model="formModel.parentCustomerId"
                  filterable
                  remote
                  clearable
                  :remote-method="searchParentCustomers"
                  :loading="parentOptionsLoading"
                  placeholder="搜索并选择上级客户"
                  style="width: 100%"
                >
                  <el-option
                    v-for="opt in parentSelectOptions"
                    :key="opt.id"
                    :label="opt.label"
                    :value="opt.id"
                  />
                </el-select>
                <div v-if="parentOptionsError" class="field-error">{{ parentOptionsError }}</div>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="负责人">
                <EmployeeSelect
                  :model-value="formModel.ownerEmployeeId || null"
                  placeholder="搜索并选择负责人"
                  @update:model-value="onOwnerChange"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="所属部门">
                <DepartmentSelect
                  :model-value="formModel.deptId || null"
                  placeholder="请选择所属部门"
                  @update:model-value="onDeptChange"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="重点客户">
                <el-switch
                  v-model="formModel.isKeyCustomer"
                  :active-value="1"
                  :inactive-value="0"
                  active-text="是"
                  inactive-text="否"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="授信额度">
                <el-input-number
                  v-model="formModel.creditLimit"
                  :min="0"
                  :precision="2"
                  :controls="false"
                  placeholder="请输入授信额度"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="授信币种">
                <el-input v-model="formModel.creditCurrencyCode" maxlength="12" placeholder="如 CNY" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="付款条件">
                <el-select v-model="formModel.paymentTermCode" placeholder="请选择付款条件" clearable style="width: 100%">
                  <el-option v-for="opt in paymentTermOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="首次业务日期">
                <el-date-picker
                  v-model="formModel.firstBusinessDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  placeholder="选择日期"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
          </el-row>

          <el-divider content-position="left">备注</el-divider>
          <el-form-item label="备注">
            <el-input
              v-model="formModel.remarks"
              type="textarea"
              :rows="3"
              maxlength="1000"
              show-word-limit
              placeholder="请输入备注"
            />
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="formSubmitting" :disabled="formLoading" @click="submitCustomerForm">
          保存
        </el-button>
      </template>
    </el-drawer>

    <!-- 状态变更 -->
    <el-dialog
      v-model="statusDialogVisible"
      title="客户状态变更"
      width="520px"
      :close-on-click-modal="false"
    >
      <el-alert
        v-if="statusError"
        :title="statusError"
        type="error"
        show-icon
        :closable="false"
        class="page-alert"
      />
      <el-form :model="statusForm" label-width="100px" @submit.prevent>
        <el-form-item label="客户名称">
          <span>{{ statusTarget?.customerName ?? '—' }}</span>
        </el-form-item>
        <el-form-item label="当前状态">
          <el-tag :type="optionTagType(customerStatusOptions, statusTarget?.customerStatus)" size="small">
            {{ optionLabel(customerStatusOptions, statusTarget?.customerStatus) }}
          </el-tag>
        </el-form-item>
        <el-form-item label="目标状态" required>
          <el-select v-model="statusForm.customerStatus" placeholder="请选择目标状态" style="width: 100%">
            <el-option
              v-for="opt in customerStatusOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
              :disabled="opt.value === (statusTarget?.customerStatus ?? '')"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="变更原因" required>
          <el-input
            v-model="statusForm.statusReason"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="请填写状态变更原因（必填）"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="statusDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="statusSubmitting" @click="submitStatusChange">确认变更</el-button>
      </template>
    </el-dialog>

    <!-- 客户详情 -->
    <el-drawer v-model="detailVisible" title="客户详情" size="78%" destroy-on-close>
      <div v-loading="detailLoading" class="drawer-body">
        <el-alert
          v-if="detailError"
          :title="detailError"
          type="error"
          show-icon
          :closable="false"
          class="page-alert"
        />
        <div v-if="!detailLoading && detailError && !detailCustomer" class="detail-retry">
          <el-button type="primary" @click="retryDetail">重新加载</el-button>
        </div>

        <template v-if="detailCustomer">
          <el-tabs v-model="detailTab">
            <el-tab-pane label="基本信息" name="basic">
              <el-descriptions :column="2" border size="small">
                <el-descriptions-item label="客户编号">{{ detailCustomer.customerCode || '—' }}</el-descriptions-item>
                <el-descriptions-item label="客户名称">{{ detailCustomer.customerName || '—' }}</el-descriptions-item>
                <el-descriptions-item label="客户简称">{{ detailCustomer.customerShortName || '—' }}</el-descriptions-item>
                <el-descriptions-item label="客户类型">{{ optionLabel(customerTypeOptions, detailCustomer.customerType) }}</el-descriptions-item>
                <el-descriptions-item label="客户来源">{{ optionLabel(customerSourceOptions, detailCustomer.customerSource) }}</el-descriptions-item>
                <el-descriptions-item label="客户分类">{{ optionLabel(customerCategoryOptions, detailCustomer.customerCategory) }}</el-descriptions-item>
                <el-descriptions-item label="客户等级">{{ optionLabel(customerLevelOptions, detailCustomer.customerLevel) }}</el-descriptions-item>
                <el-descriptions-item label="重点客户">
                  <el-tag v-if="detailCustomer.isKeyCustomer === 1" type="warning" size="small">是</el-tag>
                  <span v-else>否</span>
                </el-descriptions-item>
                <el-descriptions-item label="客户状态">
                  <el-tag :type="optionTagType(customerStatusOptions, detailCustomer.customerStatus)" size="small">
                    {{ optionLabel(customerStatusOptions, detailCustomer.customerStatus) }}
                  </el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="状态变更时间">{{ formatDateTime(detailCustomer.statusChangedAt) }}</el-descriptions-item>
                <el-descriptions-item label="状态变更原因" :span="2">{{ detailCustomer.statusReason || '—' }}</el-descriptions-item>
                <el-descriptions-item label="负责人">{{ employeeLabel(detailCustomer.ownerEmployeeId) }}</el-descriptions-item>
                <el-descriptions-item label="所属部门">{{ deptLabel(detailCustomer.deptId) }}</el-descriptions-item>
                <el-descriptions-item label="上级客户">{{ parentCustomerText }}</el-descriptions-item>
                <el-descriptions-item label="行业编码">{{ detailCustomer.industryCode || '—' }}</el-descriptions-item>
                <el-descriptions-item label="国家/地区">{{ detailCustomer.countryCode || '—' }}</el-descriptions-item>
                <el-descriptions-item label="官网">
                  <span v-if="detailCustomer.website">{{ detailCustomer.website }}</span>
                  <span v-else>—</span>
                </el-descriptions-item>
                <el-descriptions-item label="主要电话">{{ detailCustomer.mainPhone || '—' }}</el-descriptions-item>
                <el-descriptions-item label="主邮箱">{{ detailCustomer.mainEmail || '—' }}</el-descriptions-item>
                <el-descriptions-item label="法定代表人">{{ detailCustomer.legalRepresentative || '—' }}</el-descriptions-item>
                <el-descriptions-item label="纳税人识别号">{{ detailCustomer.taxpayerNo || '—' }}</el-descriptions-item>
                <el-descriptions-item label="注册号">{{ detailCustomer.registrationNo || '—' }}</el-descriptions-item>
                <el-descriptions-item label="授信额度">
                  <span v-if="detailCustomer.creditLimit !== null && detailCustomer.creditLimit !== undefined && detailCustomer.creditLimit !== ''">
                    {{ detailCustomer.creditLimit }} {{ detailCustomer.creditCurrencyCode || '' }}
                  </span>
                  <span v-else>—</span>
                </el-descriptions-item>
                <el-descriptions-item label="付款条件">{{ optionLabel(paymentTermOptions, detailCustomer.paymentTermCode) }}</el-descriptions-item>
                <el-descriptions-item label="首次业务日期">{{ detailCustomer.firstBusinessDate || '—' }}</el-descriptions-item>
                <el-descriptions-item label="最近跟进时间">{{ formatDateTime(detailCustomer.lastActivityAt) }}</el-descriptions-item>
                <el-descriptions-item label="创建时间">{{ formatDateTime(detailCustomer.createTime) }}</el-descriptions-item>
                <el-descriptions-item label="更新时间">{{ formatDateTime(detailCustomer.updateTime) }}</el-descriptions-item>
                <el-descriptions-item label="版本号">{{ detailCustomer.version ?? '—' }}</el-descriptions-item>
                <el-descriptions-item label="备注" :span="2">{{ detailCustomer.remarks || '—' }}</el-descriptions-item>
              </el-descriptions>
            </el-tab-pane>

            <el-tab-pane label="联系人" name="contact">
              <div class="tab-toolbar">
                <el-button
                  v-hasPermi="['crm:customer:edit']"
                  type="primary"
                  size="small"
                  @click="openContactCreate"
                >新增联系人</el-button>
                <el-button size="small" :loading="contactsLoading" @click="refreshContacts">刷新</el-button>
              </div>
              <el-alert
                v-if="contactsError"
                :title="contactsError"
                type="error"
                show-icon
                :closable="false"
                class="page-alert"
              />
              <el-table
                v-loading="contactsLoading"
                :data="contacts"
                border
                size="small"
                row-key="id"
                empty-text="暂无联系人"
              >
                <el-table-column label="姓名" prop="contactName" min-width="100" show-overflow-tooltip />
                <el-table-column label="部门" min-width="110" show-overflow-tooltip>
                  <template #default="{ row }">{{ row.departmentName || '—' }}</template>
                </el-table-column>
                <el-table-column label="职位" min-width="110" show-overflow-tooltip>
                  <template #default="{ row }">{{ row.positionName || '—' }}</template>
                </el-table-column>
                <el-table-column label="手机" min-width="120" show-overflow-tooltip>
                  <template #default="{ row }">{{ row.mobile || '—' }}</template>
                </el-table-column>
                <el-table-column label="电话" min-width="120" show-overflow-tooltip>
                  <template #default="{ row }">{{ row.telephone || '—' }}</template>
                </el-table-column>
                <el-table-column label="邮箱" min-width="160" show-overflow-tooltip>
                  <template #default="{ row }">{{ row.email || '—' }}</template>
                </el-table-column>
                <el-table-column label="决策角色" width="115" align="center">
                  <template #default="{ row }">{{ optionLabel(decisionRoleOptions, row.decisionRole) }}</template>
                </el-table-column>
                <el-table-column label="主要联系人" width="95" align="center">
                  <template #default="{ row }">
                    <el-tag v-if="row.isPrimary === 1" type="success" size="small">是</el-tag>
                    <span v-else>—</span>
                  </template>
                </el-table-column>
                <el-table-column label="状态" width="80" align="center">
                  <template #default="{ row }">
                    <el-tag :type="optionTagType(contactStatusOptions, row.contactStatus)" size="small">
                      {{ optionLabel(contactStatusOptions, row.contactStatus) }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="170" fixed="right" align="center">
                  <template #default="{ row }">
                    <el-button
                      v-hasPermi="['crm:customer:edit']"
                      link
                      type="primary"
                      @click="openContactEdit(row as CrmCustomerContactVO)"
                    >编辑</el-button>
                    <el-button
                      v-if="row.isPrimary !== 1"
                      v-hasPermi="['crm:customer:edit']"
                      link
                      type="primary"
                      :loading="contactActionId === row.id"
                      :disabled="row.contactStatus === 'INACTIVE'"
                      @click="setPrimaryContact(row as CrmCustomerContactVO)"
                    >设为主要</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </el-tab-pane>

            <el-tab-pane label="地址" name="address">
              <div class="tab-toolbar">
                <el-button
                  v-hasPermi="['crm:customer:edit']"
                  type="primary"
                  size="small"
                  @click="openAddressCreate"
                >新增地址</el-button>
                <el-button size="small" :loading="addressesLoading" @click="refreshAddresses">刷新</el-button>
              </div>
              <el-alert
                v-if="addressesError"
                :title="addressesError"
                type="error"
                show-icon
                :closable="false"
                class="page-alert"
              />
              <el-table
                v-loading="addressesLoading"
                :data="addresses"
                border
                size="small"
                row-key="id"
                empty-text="暂无地址"
              >
                <el-table-column label="地址名称" prop="addressName" min-width="130" show-overflow-tooltip />
                <el-table-column label="地址类型" width="105" align="center">
                  <template #default="{ row }">{{ optionLabel(addressTypeOptions, row.addressType) }}</template>
                </el-table-column>
                <el-table-column label="详细地址" min-width="260" show-overflow-tooltip>
                  <template #default="{ row }">
                    {{ [row.province, row.city, row.district, row.addressLine].filter((item) => item).join(' ') || '—' }}
                  </template>
                </el-table-column>
                <el-table-column label="联系人" min-width="100" show-overflow-tooltip>
                  <template #default="{ row }">{{ row.contactName || '—' }}</template>
                </el-table-column>
                <el-table-column label="联系电话" min-width="120" show-overflow-tooltip>
                  <template #default="{ row }">{{ row.contactPhone || '—' }}</template>
                </el-table-column>
                <el-table-column label="默认地址" width="90" align="center">
                  <template #default="{ row }">
                    <el-tag v-if="row.isDefault === 1" type="success" size="small">是</el-tag>
                    <span v-else>—</span>
                  </template>
                </el-table-column>
                <el-table-column label="状态" width="80" align="center">
                  <template #default="{ row }">
                    <el-tag :type="optionTagType(addressStatusOptions, row.addressStatus)" size="small">
                      {{ optionLabel(addressStatusOptions, row.addressStatus) }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="170" fixed="right" align="center">
                  <template #default="{ row }">
                    <el-button
                      v-hasPermi="['crm:customer:edit']"
                      link
                      type="primary"
                      @click="openAddressEdit(row as CrmCustomerAddressVO)"
                    >编辑</el-button>
                    <el-button
                      v-if="row.isDefault !== 1"
                      v-hasPermi="['crm:customer:edit']"
                      link
                      type="primary"
                      :loading="addressActionId === row.id"
                      :disabled="row.addressStatus === 'INACTIVE'"
                      @click="setDefaultAddress(row as CrmCustomerAddressVO)"
                    >设为默认</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </el-tab-pane>

            <el-tab-pane label="附件" name="attachment">
              <FileAttachment
                v-if="detailTab === 'attachment'"
                :key="detailCustomer.id"
                business-type="CRM_CUSTOMER"
                :business-id="detailCustomer.id"
                :readonly="!canEdit"
                :show-upload="canEdit"
                empty-text="暂无客户附件"
              />
            </el-tab-pane>
          </el-tabs>
        </template>

        <el-empty v-else-if="!detailLoading && !detailError" description="暂无客户详情" />
      </div>
    </el-drawer>

    <!-- 联系人新增 / 编辑 -->
    <el-dialog
      v-model="contactDialogVisible"
      :title="contactDialogMode === 'create' ? '新增联系人' : '编辑联系人'"
      width="640px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        v-if="contactFormError"
        :title="contactFormError"
        type="error"
        show-icon
        :closable="false"
        class="page-alert"
      />
      <el-form :model="contactForm" label-width="110px" @submit.prevent>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="联系人姓名" required>
              <el-input v-model="contactForm.contactName" maxlength="100" placeholder="请输入联系人姓名" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="部门">
              <el-input v-model="contactForm.departmentName" maxlength="100" placeholder="请输入部门" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="职位">
              <el-input v-model="contactForm.positionName" maxlength="100" placeholder="请输入职位" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机">
              <el-input v-model="contactForm.mobile" maxlength="40" placeholder="请输入手机" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="电话">
              <el-input v-model="contactForm.telephone" maxlength="40" placeholder="请输入固定电话" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱">
              <el-input v-model="contactForm.email" maxlength="160" placeholder="请输入邮箱" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="微信/即时通讯">
              <el-input v-model="contactForm.wechatOrMessaging" maxlength="100" placeholder="微信号/其他即时通讯" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="决策角色">
              <el-select v-model="contactForm.decisionRole" placeholder="请选择决策角色" clearable style="width: 100%">
                <el-option v-for="opt in decisionRoleOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="首选联系方式">
              <el-select v-model="contactForm.preferredContactMethod" placeholder="请选择首选联系方式" clearable style="width: 100%">
                <el-option v-for="opt in preferredMethodOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系人状态">
              <el-select
                :model-value="contactForm.contactStatus"
                placeholder="请选择状态"
                style="width: 100%"
                @update:model-value="onContactStatusChange"
              >
                <el-option v-for="opt in contactStatusOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="主要联系人">
              <el-switch
                v-model="contactForm.isPrimary"
                :active-value="1"
                :inactive-value="0"
                :disabled="contactPrimaryDisabled"
                active-text="是"
                inactive-text="否"
              />
              <span v-if="contactPrimaryDisabled" class="field-hint">停用联系人不能设为主要联系人</span>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input
            v-model="contactForm.remarks"
            type="textarea"
            :rows="2"
            maxlength="1000"
            show-word-limit
            placeholder="请输入备注"
          />
        </el-form-item>
        <div class="form-hint">设为主要联系人后，该客户其他联系人将自动取消主要标记。</div>
      </el-form>
      <template #footer>
        <el-button @click="contactDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="contactSubmitting" @click="submitContactForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 地址新增 / 编辑 -->
    <el-dialog
      v-model="addressDialogVisible"
      :title="addressDialogMode === 'create' ? '新增地址' : '编辑地址'"
      width="680px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        v-if="addressFormError"
        :title="addressFormError"
        type="error"
        show-icon
        :closable="false"
        class="page-alert"
      />
      <el-form :model="addressForm" label-width="110px" @submit.prevent>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="地址名称" required>
              <el-input v-model="addressForm.addressName" maxlength="100" placeholder="请输入地址名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="地址类型" required>
              <el-select v-model="addressForm.addressType" placeholder="请选择地址类型" style="width: 100%">
                <el-option v-for="opt in addressTypeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="国家/地区">
              <el-input v-model="addressForm.countryCode" maxlength="8" placeholder="国家/地区代码，如 CN" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="省份">
              <el-input v-model="addressForm.province" maxlength="80" placeholder="请输入省份" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="城市">
              <el-input v-model="addressForm.city" maxlength="80" placeholder="请输入城市" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="区县">
              <el-input v-model="addressForm.district" maxlength="80" placeholder="请输入区县" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮编">
              <el-input v-model="addressForm.postalCode" maxlength="24" placeholder="请输入邮编" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系人">
              <el-input v-model="addressForm.contactName" maxlength="100" placeholder="请输入联系人" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话">
              <el-input v-model="addressForm.contactPhone" maxlength="40" placeholder="请输入联系电话" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="地址状态">
              <el-select
                :model-value="addressForm.addressStatus"
                placeholder="请选择状态"
                style="width: 100%"
                @update:model-value="onAddressStatusChange"
              >
                <el-option v-for="opt in addressStatusOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="默认地址">
              <el-switch
                v-model="addressForm.isDefault"
                :active-value="1"
                :inactive-value="0"
                :disabled="addressDefaultDisabled"
                active-text="是"
                inactive-text="否"
              />
              <span v-if="addressDefaultDisabled" class="field-hint">停用地址不能设为默认地址</span>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="详细地址" required>
              <el-input
                v-model="addressForm.addressLine"
                type="textarea"
                :rows="2"
                maxlength="500"
                placeholder="请输入详细地址"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input
            v-model="addressForm.remarks"
            type="textarea"
            :rows="2"
            maxlength="500"
            show-word-limit
            placeholder="请输入备注"
          />
        </el-form-item>
        <div class="form-hint">设为默认地址后，同类型地址的其他默认标记将由后端自动取消。</div>
      </el-form>
      <template #footer>
        <el-button @click="addressDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="addressSubmitting" @click="submitAddressForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.customer-page {
  padding: 12px;
}

.search-card {
  margin-bottom: 10px;
}

.search-card :deep(.el-form-item) {
  margin-bottom: 8px;
}

.table-toolbar,
.tab-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.page-alert {
  margin-bottom: 10px;
}

.customer-name-cell {
  display: flex;
  align-items: center;
}

.sub-text {
  color: #909399;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.drawer-body {
  min-height: 200px;
}

.detail-retry {
  display: flex;
  justify-content: center;
  padding: 24px 0;
}

.field-error {
  margin-top: 4px;
  color: #f56c6c;
  font-size: 12px;
  line-height: 1.4;
}

.field-hint,
.form-hint {
  color: #909399;
  font-size: 12px;
  line-height: 1.5;
}

.form-hint {
  margin-top: 4px;
}
</style>
