import type { TagType } from '@/utils/gad/common/display'

/**
 * CRM-04 销售合同类型定义。
 *
 * 已对齐后端真实代码（bory-crm contract/dto/CrmContractDtos.java、contract/vo/*.java）：
 * - 查询 CrmContractDtos.Query；创建 CreateRequest；修改草稿 UpdateRequest；
 *   从报价版本创建 FromQuoteVersionRequest；提交 SubmitRequest；审批 ApproveRequest；
 *   驳回 RejectRequest；生效 ActivateRequest；变更 ChangeCreateRequest；应用 ChangeApplyRequest。
 * - 列表/头部 CrmContractVO；详情 CrmContractDetailVO（扁平头部 + items + approvals + changes +
 *   sourceQuoteVersion）；变更列表 CrmContractChangeListVO；变更详情 CrmContractChangeVO；
 *   变更明细 CrmContractChangeItemVO；审批 CrmContractApprovalVO；来源报价版本 CrmContractQuoteVersionVO。
 *
 * Long 主键统一为 string（后端 Jackson 将包装 Long 序列化为 JSON 字符串）；
 * 金额列由服务端计算，前端不自行决定最终金额与状态。
 */

export type ContractTagType = TagType | 'primary'

/** 有效合约行选项（GET /crm/contract/line-options，销售下单选择用） */
export interface CrmContractLineOption {
  /** 合约明细ID（crm_contract_item.id） */
  id: string
  /** 合约主ID */
  contractId?: string | null
  /** 系统合约流水号（crm_contract.contract_no，迁移数据为原 ERP 系统合约号） */
  systemCode?: string | null
  /** 客户外部合同编号 */
  contractNo?: string | null
  /** 行号 */
  lineNo?: number | null
  /** 物料ID */
  materialId?: string | null
  /** 物料编码 */
  materialCode?: string | null
  /** 物料名称 */
  materialName?: string | null
  /** 规格型号 */
  specModel?: string | null
  /** 基本计量单位ID */
  baseUnitId?: string | null
  /** 基本单位名称 */
  baseUom?: string | null
  /** 合约约定总数量 */
  contractQty?: string | number | null
  /** 合约单价（含税/未税由 isTaxIncluded 标记） */
  contractPrice?: string | number | null
  /** 单价含税标记："0" 未税 / "1" 含税 */
  isTaxIncluded?: string | null
  /** 是否禁止导入销售订单："0" 允许 / "1" 禁止 */
  importForbidden?: string | null
  /** 未税单价（服务端按合约税率还原，下单直接使用） */
  unitPriceExclTax?: string | number | null
  /** 合约税率（百分比） */
  taxRate?: string | number | null
  /** 合约有效期截止日 */
  validTo?: string | null
  /** 已占用数量 */
  occupiedQty?: string | number | null
  /** 剩余可用数量 */
  availableQty?: string | number | null
}

export interface ContractOption {
  value: string
  label: string
}

/* ==================== 查询（CrmContractDtos.Query） ==================== */

/** 合同分页查询参数（分页由 pageNum/pageSize 承载） */
export interface ContractQuery {
  pageNum: number
  pageSize: number
  /** 模糊关键字（合同编号/合同名称/客户名称等，由后端解释） */
  keyword?: string
  contractNo?: string
  contractName?: string
  /** 字典 crm_contract_type：SALES/OTHER */
  contractType?: string
  /** 字典 crm_contract_status */
  contractStatus?: string
  customerId?: string
  contactId?: string
  ownerEmployeeId?: string
  deptId?: string
  sourceQuoteId?: string
  sourceQuoteVersionId?: string
  currencyCode?: string
}

/* ==================== VO（真实后端 VO 对齐） ==================== */

/** 合同列表/头部（CrmContractVO） */
export interface ContractVO {
  id: string
  contractNo?: string | null
  contractName?: string | null
  /** 字典 crm_contract_type：SALES/OTHER */
  contractType?: string | null
  companyId?: string | null
  deptId?: string | null
  ownerEmployeeId?: string | null
  customerId?: string | null
  contactId?: string | null
  sourceQuoteId?: string | null
  sourceQuoteVersionId?: string | null
  sellerNameSnapshot?: string | null
  customerNameSnapshot?: string | null
  customerContactNameSnapshot?: string | null
  customerTaxpayerNoSnapshot?: string | null
  currencyCode?: string | null
  exchangeRate?: string | number | null
  /** 是否含税：0 否，1 是 */
  taxIncluded?: number | null
  originalAmount?: string | number | null
  currentAmount?: string | number | null
  /** 合同业务版本号（变更应用后递增） */
  contractVersion?: number | null
  /** 正式合同文件 ID（sys_file.id），生效时提交/校验 */
  signedContractFileId?: string | null
  signedDate?: string | null
  effectiveDate?: string | null
  expiryDate?: string | null
  deliveryDate?: string | null
  paymentTerms?: string | null
  deliveryTerms?: string | null
  warrantyTerms?: string | null
  otherTerms?: string | null
  /** 字典 crm_contract_status：DRAFT/PENDING_APPROVAL/APPROVED/PENDING_SIGNATURE/ACTIVE/COMPLETED/TERMINATED/CANCELLED/EXPIRED */
  contractStatus?: string | null
  signedAt?: string | null
  completedAt?: string | null
  terminatedAt?: string | null
  terminationReason?: string | null
  lastChangeNo?: number | null
  remarks?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
  /** 乐观锁版本号 */
  version?: number | null
}

/** 合同明细（CrmContractItemVO），金额由服务端计算 */
export interface ContractItemVO {
  id?: string
  companyId?: string | null
  contractId?: string | null
  lineNo?: number | null
  sourceQuoteItemId?: string | null
  productId?: string | null
  productCode?: string | null
  productName?: string | null
  specification?: string | null
  unitCode?: string | null
  quantity?: string | number | null
  unitPrice?: string | number | null
  discountRate?: string | number | null
  discountAmount?: string | number | null
  taxRate?: string | number | null
  untaxedAmount?: string | number | null
  taxAmount?: string | number | null
  totalAmount?: string | number | null
  deliveryDate?: string | null
  remarks?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
}

/** 合同/变更审批记录（CrmContractApprovalVO） */
export interface ContractApprovalVO {
  id?: string
  companyId?: string | null
  contractId?: string | null
  /** 为空表示合同本身审批；非空表示合同变更审批 */
  changeId?: string | null
  approvalRound?: number | null
  /** 字典 crm_approval_action：SUBMIT/APPROVE/REJECT/WITHDRAW */
  approvalAction?: string | null
  approvalLevel?: number | null
  approverEmployeeId?: string | null
  approvalAt?: string | null
  approvalComment?: string | null
  createBy?: string | null
  createTime?: string | null
}

/** 合同变更明细（CrmContractChangeItemVO）：变更前后快照 */
export interface ContractChangeItemVO {
  id?: string
  companyId?: string | null
  changeId?: string | null
  contractItemId?: string | null
  /** 字典 crm_contract_change_action：ADD/UPDATE/REMOVE */
  changeAction?: string | null
  lineNo?: number | null
  oldProductId?: string | null
  newProductId?: string | null
  oldProductCode?: string | null
  newProductCode?: string | null
  oldProductName?: string | null
  newProductName?: string | null
  oldSpecification?: string | null
  newSpecification?: string | null
  oldUnitCode?: string | null
  newUnitCode?: string | null
  oldQuantity?: string | number | null
  newQuantity?: string | number | null
  oldUnitPrice?: string | number | null
  newUnitPrice?: string | number | null
  oldDiscountRate?: string | number | null
  newDiscountRate?: string | number | null
  oldDiscountAmount?: string | number | null
  newDiscountAmount?: string | number | null
  oldTaxRate?: string | number | null
  newTaxRate?: string | number | null
  oldUntaxedAmount?: string | number | null
  newUntaxedAmount?: string | number | null
  oldTaxAmount?: string | number | null
  newTaxAmount?: string | number | null
  oldTotalAmount?: string | number | null
  newTotalAmount?: string | number | null
  oldDeliveryDate?: string | null
  newDeliveryDate?: string | null
  remarks?: string | null
  createBy?: string | null
  createTime?: string | null
}

/** 合同变更列表项（CrmContractChangeListVO，不含变更明细） */
export interface ContractChangeListVO {
  id: string
  companyId?: string | null
  changeNo?: string | null
  contractId?: string | null
  changeSeq?: number | null
  /** 字典 crm_contract_change_type：AMOUNT/QUANTITY/PRICE/DELIVERY/PAYMENT/TERMS/OTHER */
  changeType?: string | null
  changeTitle?: string | null
  changeReason?: string | null
  contractVersionBefore?: number | null
  contractVersionAfter?: number | null
  oldAmount?: string | number | null
  newAmount?: string | number | null
  oldCurrencyCode?: string | null
  newCurrencyCode?: string | null
  effectiveDate?: string | null
  /** 字典 crm_contract_change_status：DRAFT/PENDING_APPROVAL/APPROVED/REJECTED/APPLIED/CANCELLED */
  changeStatus?: string | null
  submittedAt?: string | null
  approvedAt?: string | null
  appliedBy?: string | null
  appliedAt?: string | null
  remarks?: string | null
  createBy?: string | null
  createTime?: string | null
  updateBy?: string | null
  updateTime?: string | null
  /** 乐观锁版本号（应用变更时回传为 changeVersion） */
  version?: number | null
}

/** 合同变更详情（CrmContractChangeVO，含变更明细） */
export interface ContractChangeVO extends ContractChangeListVO {
  items?: ContractChangeItemVO[]
}

/** 来源报价版本信息（CrmContractQuoteVersionVO） */
export interface ContractQuoteVersionVO {
  quoteVersionId?: string | null
  quoteId?: string | null
  quoteNo?: string | null
  versionNo?: number | null
  versionCode?: string | null
  versionStatus?: string | null
  customerId?: string | null
  customerNameSnapshot?: string | null
  currencyCode?: string | null
  taxIncluded?: number | null
  totalAmount?: string | number | null
  /** 已占用（已转合同）金额 */
  occupiedAmount?: string | number | null
  /** 剩余可转金额 */
  remainingAmount?: string | number | null
  validFrom?: string | null
  validUntil?: string | null
}

/**
 * 合同详情（CrmContractDetailVO：扁平头部 + 明细 + 审批记录 + 变更历史 + 来源报价版本信息）。
 * 头部字段与 ContractVO 一致，直接内联展开。
 */
export interface ContractDetailVO extends ContractVO {
  items: ContractItemVO[]
  approvals: ContractApprovalVO[]
  changes: ContractChangeListVO[]
  sourceQuoteVersion?: ContractQuoteVersionVO | null
}

/* ==================== 请求体（CrmContractDtos 对齐） ==================== */

/** 合同明细输入（ContractItemRequest；金额列由服务端重算） */
export interface ContractItemInput {
  lineNo: number
  productId?: string | null
  productCode: string
  productName: string
  specification?: string | null
  unitCode: string
  quantity: string | number
  unitPrice: string | number
  discountRate?: string | number | null
  taxRate?: string | number | null
  /** yyyy-MM-dd */
  deliveryDate?: string | null
  remarks?: string | null
}

/** 直接创建合同（POST /crm/contract，CreateRequest） */
export interface ContractCreatePayload {
  customerId: string
  contactId?: string | null
  contractName: string
  contractType?: string | null
  deptId?: string | null
  ownerEmployeeId: string
  sellerNameSnapshot?: string | null
  currencyCode: string
  exchangeRate?: string | number | null
  taxIncluded?: number | null
  /** yyyy-MM-dd */
  signedDate?: string | null
  /** yyyy-MM-dd */
  effectiveDate?: string | null
  /** yyyy-MM-dd */
  expiryDate?: string | null
  /** yyyy-MM-dd */
  deliveryDate?: string | null
  paymentTerms?: string | null
  deliveryTerms?: string | null
  warrantyTerms?: string | null
  otherTerms?: string | null
  remarks?: string | null
  items: ContractItemInput[]
}

/** 修改合同草稿（PUT /crm/contract/{id}，UpdateRequest，携带乐观锁 version） */
export interface ContractUpdatePayload extends ContractCreatePayload {
  version: number
  sourceQuoteId?: string | null
  sourceQuoteVersionId?: string | null
}

/** 从报价版本创建合同时选择的报价明细（QuoteItemRequest，可选） */
export interface ContractQuoteItemInput {
  sourceQuoteItemId: string
  quantity?: string | number | null
  /** yyyy-MM-dd */
  deliveryDate?: string | null
  remarks?: string | null
}

/** 从报价版本创建合同（POST /crm/contract/from-quote-version，FromQuoteVersionRequest） */
export interface ContractFromQuoteVersionPayload {
  sourceQuoteVersionId: string
  customerId?: string | null
  contactId?: string | null
  contractName: string
  contractType?: string | null
  deptId?: string | null
  ownerEmployeeId: string
  sellerNameSnapshot?: string | null
  /** yyyy-MM-dd */
  signedDate?: string | null
  /** yyyy-MM-dd */
  effectiveDate?: string | null
  /** yyyy-MM-dd */
  expiryDate?: string | null
  /** yyyy-MM-dd */
  deliveryDate?: string | null
  paymentTerms?: string | null
  deliveryTerms?: string | null
  warrantyTerms?: string | null
  otherTerms?: string | null
  remarks?: string | null
  /** 不传时后端默认整版复制已确认报价版本的明细 */
  items?: ContractQuoteItemInput[]
}

/** 提交审批（POST /crm/contract/{id}/submit，SubmitRequest） */
export interface ContractSubmitPayload {
  comment?: string | null
  version?: number | null
}

/** 审批通过（POST /crm/contract/{id}/approve，ApproveRequest） */
export interface ContractApprovePayload {
  approverEmployeeId?: string | null
  comment?: string | null
  version?: number | null
}

/** 驳回（POST /crm/contract/{id}/reject，RejectRequest）：驳回原因必填 */
export interface ContractRejectPayload {
  rejectReason: string
  approverEmployeeId?: string | null
  version?: number | null
}

/** 生效（POST /crm/contract/{id}/activate，ActivateRequest）：后端校验审批/签署/附件 */
export interface ContractActivatePayload {
  signedContractFileId?: string | null
  /** yyyy-MM-dd */
  signedDate?: string | null
  /** yyyy-MM-dd HH:mm:ss */
  signedAt?: string | null
  /** yyyy-MM-dd */
  effectiveDate?: string | null
  version?: number | null
}

/** 合同变更明细输入（ChangeItemRequest；后端按变更后字段重算金额） */
export interface ContractChangeItemInput {
  /** 字典 crm_contract_change_action：ADD/UPDATE/REMOVE */
  changeAction: string
  contractItemId?: string | null
  newProductId?: string | null
  newProductCode?: string | null
  newProductName?: string | null
  newSpecification?: string | null
  newUnitCode?: string | null
  newQuantity?: string | number | null
  newUnitPrice?: string | number | null
  newDiscountRate?: string | number | null
  newTaxRate?: string | number | null
  /** yyyy-MM-dd */
  newDeliveryDate?: string | null
  remarks?: string | null
}

/** 发起合同变更（POST /crm/contract/{id}/change，ChangeCreateRequest） */
export interface ContractChangeCreatePayload {
  version?: number | null
  changeType: string
  changeTitle: string
  changeReason: string
  newCurrencyCode?: string | null
  /** yyyy-MM-dd */
  effectiveDate?: string | null
  remarks?: string | null
  items: ContractChangeItemInput[]
}

/** 应用合同变更（POST /crm/contract/change/{changeId}/apply，ChangeApplyRequest） */
export interface ContractChangeApplyPayload {
  /** 合同乐观锁 version */
  version?: number | null
  /** 合同业务版本号 contractVersion */
  contractVersion?: number | null
  /** 变更乐观锁 version */
  changeVersion?: number | null
}

/* ==================== 本地字典 fallback ==================== */

export const CONTRACT_TYPE_OPTIONS: ContractOption[] = [
  { value: 'SALES', label: '销售合同' },
  { value: 'OTHER', label: '其他合同' }
]

export const CONTRACT_STATUS_OPTIONS: ContractOption[] = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'PENDING_APPROVAL', label: '待审批' },
  { value: 'APPROVED', label: '已审批' },
  { value: 'PENDING_SIGNATURE', label: '待签署' },
  { value: 'ACTIVE', label: '生效中' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'TERMINATED', label: '已终止' },
  { value: 'CANCELLED', label: '已取消' },
  { value: 'EXPIRED', label: '已过期' }
]

export const CONTRACT_CHANGE_TYPE_OPTIONS: ContractOption[] = [
  { value: 'AMOUNT', label: '金额变更' },
  { value: 'QUANTITY', label: '数量变更' },
  { value: 'PRICE', label: '价格变更' },
  { value: 'DELIVERY', label: '交付变更' },
  { value: 'PAYMENT', label: '付款变更' },
  { value: 'TERMS', label: '条款变更' },
  { value: 'OTHER', label: '其他' }
]

export const CONTRACT_CHANGE_STATUS_OPTIONS: ContractOption[] = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'PENDING_APPROVAL', label: '待审批' },
  { value: 'APPROVED', label: '已批准' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'APPLIED', label: '已应用' },
  { value: 'CANCELLED', label: '已取消' }
]

export const CONTRACT_CHANGE_ACTION_OPTIONS: ContractOption[] = [
  { value: 'ADD', label: '新增明细' },
  { value: 'UPDATE', label: '修改明细' },
  { value: 'REMOVE', label: '删除明细' }
]

export const CONTRACT_APPROVAL_ACTION_OPTIONS: ContractOption[] = [
  { value: 'SUBMIT', label: '提交' },
  { value: 'APPROVE', label: '批准' },
  { value: 'REJECT', label: '驳回' },
  { value: 'WITHDRAW', label: '撤回' }
]

export const CONTRACT_CURRENCY_OPTIONS: ContractOption[] = ['CNY', 'USD', 'EUR', 'HKD', 'JPY', 'GBP'].map(
  (value) => ({ value, label: value })
)

export const CONTRACT_TAX_INCLUDED_OPTIONS: ContractOption[] = [
  { value: '1', label: '含税' },
  { value: '0', label: '不含税' }
]

const CONTRACT_FALLBACK_LABEL_MAPS: Record<string, Record<string, string>> = {
  crm_contract_type: toLabelMap(CONTRACT_TYPE_OPTIONS),
  crm_contract_status: toLabelMap(CONTRACT_STATUS_OPTIONS),
  crm_contract_change_type: toLabelMap(CONTRACT_CHANGE_TYPE_OPTIONS),
  crm_contract_change_status: toLabelMap(CONTRACT_CHANGE_STATUS_OPTIONS),
  crm_contract_change_action: toLabelMap(CONTRACT_CHANGE_ACTION_OPTIONS),
  crm_approval_action: toLabelMap(CONTRACT_APPROVAL_ACTION_OPTIONS)
}

function toLabelMap(options: ContractOption[]): Record<string, string> {
  const map: Record<string, string> = {}
  options.forEach((item) => {
    map[item.value] = item.label
  })
  return map
}

/**
 * 字典优先：传入 useDict 取回的字典项（label/value），为空或未命中时回退到本地固定枚举。
 */
export function contractDictLabel(
  dictItems: Array<{ label?: string; value?: string }> | undefined,
  dictType: string,
  value?: string | null
): string {
  if (!value) return '—'
  const hit = (dictItems || []).find((item) => item.value === value)
  if (hit?.label) return hit.label
  return CONTRACT_FALLBACK_LABEL_MAPS[dictType]?.[value] || value
}

export function contractStatusTagType(status?: string | null): ContractTagType {
  switch (status) {
    case 'ACTIVE':
      return 'success'
    case 'COMPLETED':
      return 'success'
    case 'APPROVED':
      return 'primary'
    case 'PENDING_APPROVAL':
    case 'PENDING_SIGNATURE':
    case 'EXPIRED':
      return 'warning'
    case 'TERMINATED':
    case 'CANCELLED':
      return 'danger'
    case 'DRAFT':
    default:
      return 'info'
  }
}

export function contractChangeStatusTagType(status?: string | null): ContractTagType {
  switch (status) {
    case 'APPLIED':
      return 'success'
    case 'APPROVED':
      return 'primary'
    case 'PENDING_APPROVAL':
      return 'warning'
    case 'REJECTED':
    case 'CANCELLED':
      return 'danger'
    case 'DRAFT':
    default:
      return 'info'
  }
}

export function contractChangeActionTagType(action?: string | null): ContractTagType {
  switch (action) {
    case 'ADD':
      return 'success'
    case 'UPDATE':
      return 'primary'
    case 'REMOVE':
      return 'danger'
    default:
      return 'info'
  }
}

export function contractApprovalActionTagType(action?: string | null): ContractTagType {
  switch (action) {
    case 'APPROVE':
      return 'success'
    case 'REJECT':
      return 'danger'
    case 'WITHDRAW':
      return 'warning'
    case 'SUBMIT':
      return 'primary'
    default:
      return 'info'
  }
}

/* ==================== 状态口径（服务端校验为准，前端仅控制动作显隐） ==================== */

/** 允许编辑/提交的合同状态 */
export const CONTRACT_DRAFT_STATUSES: string[] = ['DRAFT']

/** 允许生效动作的合同状态（后端仍会校验审批/签署/附件） */
export const CONTRACT_ACTIVATABLE_STATUSES: string[] = ['APPROVED', 'PENDING_SIGNATURE']

/** 允许发起变更的合同状态 */
export const CONTRACT_CHANGEABLE_STATUSES: string[] = ['ACTIVE']

export type ContractActionCode = 'EDIT' | 'SUBMIT' | 'APPROVE' | 'REJECT' | 'ACTIVATE' | 'CHANGE'

export function contractActionsForStatus(status?: string | null): ContractActionCode[] {
  if (!status) return []
  const actions: ContractActionCode[] = []
  if (CONTRACT_DRAFT_STATUSES.includes(status)) {
    actions.push('EDIT', 'SUBMIT')
  }
  if (status === 'PENDING_APPROVAL') {
    actions.push('APPROVE', 'REJECT')
  }
  if (CONTRACT_ACTIVATABLE_STATUSES.includes(status)) {
    actions.push('ACTIVATE')
  }
  if (CONTRACT_CHANGEABLE_STATUSES.includes(status)) {
    actions.push('CHANGE')
  }
  return actions
}

/** 允许应用变更的状态（仅已批准未应用的变更可应用，最终由后端校验） */
export const CONTRACT_CHANGE_APPLICABLE_STATUSES: string[] = ['APPROVED']

export function contractChangeCanApply(changeStatus?: string | null): boolean {
  return Boolean(changeStatus && CONTRACT_CHANGE_APPLICABLE_STATUSES.includes(changeStatus))
}

/** 允许提交变更审批的状态 */
export const CONTRACT_CHANGE_SUBMITTABLE_STATUSES: string[] = ['DRAFT']

export function contractChangeCanSubmit(changeStatus?: string | null): boolean {
  return Boolean(changeStatus && CONTRACT_CHANGE_SUBMITTABLE_STATUSES.includes(changeStatus))
}

/** 允许审批/驳回变更的状态 */
export const CONTRACT_CHANGE_APPROVABLE_STATUSES: string[] = ['PENDING_APPROVAL']

export function contractChangeCanApprove(changeStatus?: string | null): boolean {
  return Boolean(changeStatus && CONTRACT_CHANGE_APPROVABLE_STATUSES.includes(changeStatus))
}
