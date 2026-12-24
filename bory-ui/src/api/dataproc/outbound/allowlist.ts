import request from '@/utils/request'
import type { AjaxResult, TableDataInfo } from '@/types'
import type {
  OutboundAllowlist,
  OutboundAllowlistQueryParams
} from '@/types/api/dataproc/outbound/allowlist'

// 查询出网域名白名单列表
export function listAllowlist(query: OutboundAllowlistQueryParams): Promise<TableDataInfo<OutboundAllowlist>> {
  return request({
    url: '/outbound/task/allowlist/list',
    method: 'get',
    params: query
  })
}

// 已登记过的租户（筛选下拉，避免手打错租户号）
export function listAllowlistTenants(): Promise<AjaxResult<string[]>> {
  return request({
    url: '/outbound/task/allowlist/tenants',
    method: 'get'
  })
}

// 新增一条域名模式，返回服务层归一化后的整行
export function addAllowlist(data: OutboundAllowlist): Promise<AjaxResult<OutboundAllowlist>> {
  return request({
    url: '/outbound/task/allowlist',
    method: 'post',
    data: data
  })
}

// 变更域名模式或启停（租户不可改）
export function updateAllowlist(data: OutboundAllowlist): Promise<AjaxResult> {
  return request({
    url: '/outbound/task/allowlist',
    method: 'put',
    data: data
  })
}

// 物理删除（要暂时收紧请改用停用）
export function removeAllowlist(allowlistIds: Array<number | string>): Promise<AjaxResult> {
  return request({
    url: '/outbound/task/allowlist/' + allowlistIds.join(','),
    method: 'delete'
  })
}

// 手工失效判定侧缓存（增删改本身已自动失效，此项用于外部直接改库后兜底）
export function refreshAllowlistCache(): Promise<AjaxResult<{ evicted: number }>> {
  return request({
    url: '/outbound/task/allowlist/refresh',
    method: 'post'
  })
}
