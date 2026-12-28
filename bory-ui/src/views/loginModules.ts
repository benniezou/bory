export type LoginModuleGroup = 'business' | 'supply' | 'governance'

export type LoginModuleGroupFilter = 'all' | LoginModuleGroup

export interface LoginModuleItem {
  key: string
  label: string
  group: LoginModuleGroup
  redirect: string
  featured?: boolean
}

export interface LoginModuleGroupOption {
  key: LoginModuleGroup
  label: string
}

export const LOGIN_MODULE_GROUPS: LoginModuleGroupOption[] = [
  { key: 'business', label: '业务协同' },
  { key: 'supply', label: '供应链与制造' },
  { key: 'governance', label: '财务与治理' }
]

export const LOGIN_MODULES: LoginModuleItem[] = [
  { key: 'customer', label: '客户管理', group: 'business', redirect: '/customer/info', featured: true },
  { key: 'crm', label: '客户关系', group: 'business', redirect: '/crm/customer', featured: true },
  { key: 'hrm', label: '人事管理', group: 'business', redirect: '/hrm/organization', featured: true },
  { key: 'purchase', label: '采购管理', group: 'supply', redirect: '/purchase/requisition', featured: true },
  { key: 'inv', label: '仓库管理', group: 'supply', redirect: '/inv/dashboard', featured: true },
  { key: 'scm', label: '供应链管理', group: 'supply', redirect: '/scm/supplier/info' },
  { key: 'qms', label: '质量管理', group: 'supply', redirect: '/qms/workbench' },
  { key: 'fms', label: '财务管理', group: 'governance', redirect: '/fms/category' },
  { key: 'eam', label: '设备管理', group: 'supply', redirect: '/eam/dashboard' },
  { key: 'production', label: '生产管理', group: 'supply', redirect: '/production/pmc/demand', featured: true },
  { key: 'system', label: '系统管理', group: 'governance', redirect: '/system/user' },
  { key: 'monitor', label: '系统监控', group: 'governance', redirect: '/monitor/online' },
  { key: 'project', label: '项目管理', group: 'business', redirect: '/project/info' },
  { key: 'print', label: '打印中心', group: 'governance', redirect: '/print/template' },
  { key: 'gad', label: '行政管理', group: 'governance', redirect: '/gad/base/info' }
]

export const DEFAULT_LOGIN_MODULES: LoginModuleItem[] = LOGIN_MODULES.filter((item) => item.featured === true)

export function resolveLoginRedirect(
  selectedRedirect?: string | null,
  queryRedirect?: string | null
): string {
  const selected = typeof selectedRedirect === 'string' ? selectedRedirect.trim() : ''
  if (selected) return selected
  const query = typeof queryRedirect === 'string' ? queryRedirect.trim() : ''
  return query || '/index'
}
