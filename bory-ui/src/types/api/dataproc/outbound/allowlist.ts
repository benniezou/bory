import type { PageDomain } from "../../common"

/** 白名单状态：与后端 ApiOutboundAllowlist.STATUS_* 同值（0 启用、1 停用） */
export type OutboundAllowlistStatus = "0" | "1"

/** 白名单分页查询参数（后端以实体字段作为查询条件，hostPattern 为包含匹配） */
export interface OutboundAllowlistQueryParams extends PageDomain {
  /** 租户，精确匹配 */
  tenantId?: string
  /** 域名模式，包含匹配（* 按普通字符处理） */
  hostPattern?: string
  /** 0 启用 / 1 停用，精确匹配 */
  status?: string
}

/** 出网域名白名单行（后端 ApiOutboundAllowlist，主键经 ToStringSerializer 下发为字符串） */
export interface OutboundAllowlist {
  /** 雪花主键（JSON 为字符串） */
  allowlistId?: number | string
  /** 租户标识，新增后不可变更 */
  tenantId?: string
  /** 归一化后的主机名模式，可写成 *.example.com */
  hostPattern?: string
  /** 0 启用 / 1 停用 */
  status?: OutboundAllowlistStatus
  /** 备注（登记理由，审计要看的就是这一列） */
  remark?: string
  createBy?: string
  /** BaseEntity 的创建时间 JSON 名是 gmtCreate，不是 createTime */
  gmtCreate?: string
  updateBy?: string
  gmtModified?: string
}
