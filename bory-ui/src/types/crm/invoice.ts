/**
 * CRM-06 销售发票管理类型（开票申请 / 开票明细 / 审批记录 / ERP 发票同步 / 发票业务关联同步）。
 *
 * 字段严格对齐后端真实契约：
 * - com.bory.crm.invoice.dto.CrmInvoiceDtos（Query / SaveRequest / ItemInput / SubmitRequest / ApproveRequest / RejectRequest / SyncQuery / RelationQuery）
 * - com.bory.crm.invoice.vo.*（CrmInvoiceApplicationVO / CrmInvoiceApplicationItemVO / CrmInvoiceApprovalVO / CrmInvoiceSyncVO / CrmInvoiceRelationSyncVO）
 * Long 主键统一 string；开票金额与税额由服务端计算，列表仅展示服务端字段；ERP 同步数据只读。
 */

/** 雪花 ID / 后端 Long 字段统一字符串 */
export type CrmInvoiceId = string

/** 分页查询公共参数 */
export interface InvoicePageQuery {
  pageNum: number
  pageSize: number
}

/* ==================== 开票申请（CrmInvoiceApplicationVO） ==================== */

export interface InvoiceApplicationVO {
  id: CrmInvoiceId
  applicationNo: string
  companyId?: CrmInvoiceId | null
  customerId: CrmInvoiceId
  contractId: CrmInvoiceId
  applicationType: string
  originalInvoiceId?: CrmInvoiceId | null
  customerNameSnapshot?: string | null
  taxpayerNoSnapshot?: string | null
  invoiceAddressSnapshot?: string | null
  invoicePhoneSnapshot?: string | null
  bankNameSnapshot?: string | null
  bankAccountSnapshot?: string | null
  invoiceType: string
  invoiceTitleType?: string | null
  currencyCode: string
  /** 是否含税：0 否，1 是 */
  taxIncluded?: number | null
  /** 服务端计算的未税金额 / 税额 / 价税合计 */
  untaxedAmount?: string | number | null
  taxAmount?: string | number | null
  totalAmount?: string | number | null
  applicationReason?: string | null
  applicationStatus: string
  submittedAt?: string | null
  erpSubmittedAt?: string | null
  remarks?: string | null
  createBy?: CrmInvoiceId | null
  createTime?: string | null
  updateBy?: CrmInvoiceId | null
  updateTime?: string | null
  version: number
  /** 详情/写操作返回明细与审批记录；列表为空数组 */
  items?: InvoiceApplicationItemVO[]
  approvals?: InvoiceApprovalVO[]
}

/** 对应 CrmInvoiceApplicationItemVO */
export interface InvoiceApplicationItemVO {
  id: CrmInvoiceId
  companyId?: CrmInvoiceId | null
  applicationId?: CrmInvoiceId | null
  lineNo: number
  productId?: CrmInvoiceId | null
  productCode?: string | null
  productName: string
  specification?: string | null
  unitCode?: string | null
  quantity: string | number
  unitPrice: string | number
  untaxedAmount: string | number
  /** 税率比例（0.13 表示 13%） */
  taxRate: string | number
  taxAmount: string | number
  totalAmount: string | number
  invoiceItemCategory?: string | null
  remarks?: string | null
  createBy?: CrmInvoiceId | null
  createTime?: string | null
  updateBy?: CrmInvoiceId | null
  updateTime?: string | null
}

/** 对应 CrmInvoiceApprovalVO */
export interface InvoiceApprovalVO {
  id: CrmInvoiceId
  companyId?: CrmInvoiceId | null
  applicationId?: CrmInvoiceId | null
  approvalRound?: number | null
  approvalLevel?: number | null
  /** SUBMIT / APPROVE / REJECT / WITHDRAW */
  approvalAction: string
  approverEmployeeId?: CrmInvoiceId | null
  approvalComment?: string | null
  approvalAt?: string | null
  createBy?: CrmInvoiceId | null
  createTime?: string | null
  updateBy?: CrmInvoiceId | null
  updateTime?: string | null
}

/** 对应 CrmInvoiceDtos.Query */
export interface InvoiceApplicationQuery extends InvoicePageQuery {
  keyword?: string
  applicationNo?: string
  customerId?: CrmInvoiceId
  contractId?: CrmInvoiceId
  applicationType?: string
  invoiceType?: string
  invoiceTitleType?: string
  applicationStatus?: string
  currencyCode?: string
  ownerEmployeeId?: CrmInvoiceId
  submittedFrom?: string
  submittedTo?: string
}

/** 对应 CrmInvoiceDtos.ItemInput（金额/税额/行号由服务端计算，不接收前端传入） */
export interface InvoiceApplicationItemPayload {
  productId?: CrmInvoiceId | null
  productCode?: string | null
  productName: string
  specification?: string | null
  unitCode?: string | null
  quantity: number
  unitPrice: number
  /** 税率比例（0.13 表示 13%） */
  taxRate: number
  invoiceItemCategory?: string | null
  remarks?: string | null
}

/** 对应 CrmInvoiceDtos.SaveRequest */
export interface InvoiceApplicationSavePayload {
  customerId: CrmInvoiceId
  contractId: CrmInvoiceId
  applicationType?: string | null
  originalInvoiceId?: CrmInvoiceId | null
  customerNameSnapshot?: string | null
  taxpayerNoSnapshot?: string | null
  invoiceAddressSnapshot?: string | null
  invoicePhoneSnapshot?: string | null
  bankNameSnapshot?: string | null
  bankAccountSnapshot?: string | null
  invoiceType: string
  invoiceTitleType?: string | null
  currencyCode: string
  /** 是否含税：0 否，1 是 */
  taxIncluded: number
  applicationReason?: string | null
  remarks?: string | null
  items: InvoiceApplicationItemPayload[]
  /** 编辑时回传乐观锁版本 */
  version?: number
}

/** 对应 CrmInvoiceDtos.SubmitRequest */
export interface InvoiceApplicationSubmitPayload {
  version: number
}

/** 对应 CrmInvoiceDtos.ApproveRequest */
export interface InvoiceApplicationApprovePayload {
  approvalComment?: string | null
  approverEmployeeId?: CrmInvoiceId | null
  version: number
}

/** 对应 CrmInvoiceDtos.RejectRequest（驳回原因必填） */
export interface InvoiceApplicationRejectPayload {
  rejectReason: string
  approverEmployeeId?: CrmInvoiceId | null
  version: number
}

/* ==================== ERP 发票同步（只读，CrmInvoiceSyncVO） ==================== */

export interface InvoiceSyncVO {
  id: CrmInvoiceId
  sourceSystem?: string | null
  sourceCompanyId?: CrmInvoiceId | null
  erpDocumentId: string
  erpDocumentCode: string
  invoiceNumber?: string | null
  invoiceCode?: string | null
  companyId?: CrmInvoiceId | null
  customerId?: CrmInvoiceId | null
  contractId?: CrmInvoiceId | null
  applicationId?: CrmInvoiceId | null
  originalErpInvoiceId?: string | null
  redErpInvoiceId?: string | null
  invoiceType: string
  /** NORMAL / RED */
  invoiceDirection: string
  customerNameSnapshot?: string | null
  taxpayerNoSnapshot?: string | null
  currencyCode: string
  untaxedAmount?: string | number | null
  taxAmount?: string | number | null
  totalAmount?: string | number | null
  invoiceDate?: string | null
  /** ISSUED / RED_ISSUED / VOIDED / CANCELLED */
  invoiceStatus: string
  redReason?: string | null
  erpStatus?: string | null
  syncStatus: string
  lastSyncTime?: string | null
  sourceUpdatedAt?: string | null
  createBy?: CrmInvoiceId | null
  createTime?: string | null
  updateBy?: CrmInvoiceId | null
  updateTime?: string | null
  version?: number
}

/** 对应 CrmInvoiceDtos.SyncQuery */
export interface InvoiceSyncQuery extends InvoicePageQuery {
  keyword?: string
  applicationId?: CrmInvoiceId
  contractId?: CrmInvoiceId
  customerId?: CrmInvoiceId
  invoiceNumber?: string
  invoiceCode?: string
  invoiceType?: string
  invoiceDirection?: string
  invoiceStatus?: string
  syncStatus?: string
  sourceSystem?: string
  erpDocumentId?: string
  erpDocumentCode?: string
  originalErpInvoiceId?: string
  redErpInvoiceId?: string
  ownerEmployeeId?: CrmInvoiceId
  invoiceDateFrom?: string
  invoiceDateTo?: string
}

/* ==================== ERP 发票业务关联同步（只读，CrmInvoiceRelationSyncVO） ==================== */

export interface InvoiceRelationSyncVO {
  id: CrmInvoiceId
  sourceSystem?: string | null
  sourceCompanyId?: CrmInvoiceId | null
  erpDocumentId: string
  invoiceSyncId?: CrmInvoiceId | null
  erpInvoiceId: string
  erpInvoiceItemId?: string | null
  erpReceivableId?: string | null
  erpReceivableItemId?: string | null
  contractId?: CrmInvoiceId | null
  receivablePlanId?: CrmInvoiceId | null
  companyId?: CrmInvoiceId | null
  customerId?: CrmInvoiceId | null
  currencyCode: string
  relationAmount: string | number
  syncStatus: string
  lastSyncTime?: string | null
  sourceUpdatedAt?: string | null
  createBy?: CrmInvoiceId | null
  createTime?: string | null
  updateBy?: CrmInvoiceId | null
  updateTime?: string | null
  version?: number
}

/** 对应 CrmInvoiceDtos.RelationQuery */
export interface InvoiceRelationQuery extends InvoicePageQuery {
  keyword?: string
  invoiceSyncId?: CrmInvoiceId
  erpInvoiceId?: string
  erpInvoiceItemId?: string
  erpReceivableId?: string
  erpReceivableItemId?: string
  erpDocumentId?: string
  contractId?: CrmInvoiceId
  receivablePlanId?: CrmInvoiceId
  customerId?: CrmInvoiceId
  syncStatus?: string
  sourceSystem?: string
  bizType?: string
  ownerEmployeeId?: CrmInvoiceId
}

/** ERP 发票同步记录下拉选项（红字申请关联原发票用） */
export interface InvoiceSyncOption {
  id: CrmInvoiceId
  label: string
  erpDocumentId?: string | null
  erpDocumentCode?: string | null
  invoiceNumber?: string | null
  invoiceCode?: string | null
  customerId?: CrmInvoiceId | null
  customerNameSnapshot?: string | null
  totalAmount?: string | number | null
  currencyCode?: string | null
  invoiceDate?: string | null
  invoiceStatus?: string | null
}
