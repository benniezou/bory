import request from '@/utils/request'
import { normalizePage, normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import type { PageResult } from '@/types/gad/common/api'
import type { InspId, InspPayload, InspRow } from '@/types/gad/insp'

const BASE = '/gad/insp'
const MAINT_BASE = '/gad/eam/maint'

function idPath(id: InspId): string {
  return encodeURIComponent(String(id))
}

function newIdempotencyKey(): string {
  const cryptoObj = (globalThis as { crypto?: Crypto }).crypto
  if (cryptoObj && typeof cryptoObj.randomUUID === 'function') {
    return cryptoObj.randomUUID()
  }
  return `bory-insp-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`
}

function idemHeaders(): Record<string, string> {
  return { 'Idempotency-Key': newIdempotencyKey() }
}

function pageParams(query: InspPayload): Record<string, unknown> {
  const params: Record<string, unknown> = {}
  Object.entries(query).forEach(([key, value]) => {
    if (value === undefined || value === null) return
    if (typeof value === 'string' && value.trim() === '') return
    params[key] = typeof value === 'string' ? value.trim() : value
  })
  return params
}

async function getPage<T = InspRow>(url: string, query: InspPayload): Promise<PageResult<T>> {
  const res = await request({ url, method: 'get', params: pageParams(query) })
  return normalizePage<T>(unwrapResponse<unknown>(res))
}

async function getOne<T = InspRow>(url: string, params?: InspPayload): Promise<T> {
  const res = await request({ url, method: 'get', params: params ? pageParams(params) : undefined })
  return unwrapResponse<T>(res)
}

async function getList<T = InspRow>(url: string, params?: InspPayload): Promise<T[]> {
  const res = await request({ url, method: 'get', params: params ? pageParams(params) : undefined })
  return normalizeRows<T>(unwrapResponse<unknown>(res))
}

async function postCreate(url: string, data: InspPayload): Promise<InspId> {
  const res = await request({ url, method: 'post', data, headers: idemHeaders() })
  return unwrapResponse<InspId>(res)
}

async function postAction(url: string, data?: InspPayload, params?: InspPayload): Promise<unknown> {
  const res = await request({
    url,
    method: 'post',
    data: data ?? {},
    params: params ? pageParams(params) : undefined,
    headers: idemHeaders()
  })
  return unwrapResponse<unknown>(res)
}

async function putAction(url: string, data: InspPayload | InspRow[]): Promise<void> {
  await request({ url, method: 'put', data, headers: idemHeaders() })
}

async function deleteAction(url: string): Promise<void> {
  await request({ url, method: 'delete', headers: idemHeaders() })
}

// ---------------------------------------------------------------- 基础库：项目
export const listInspItems = (query: InspPayload) => getPage(`${BASE}/items`, query)
export const getInspItem = (id: InspId) => getOne(`${BASE}/items/${idPath(id)}`)
export const createInspItem = (data: InspPayload) => postCreate(`${BASE}/items`, data)
export const updateInspItem = (id: InspId, data: InspPayload) => putAction(`${BASE}/items/${idPath(id)}`, data)
export const deleteInspItem = (id: InspId) => deleteAction(`${BASE}/items/${idPath(id)}`)
export const replaceInspItemOptions = (id: InspId, rows: InspRow[]) =>
  putAction(`${BASE}/items/${idPath(id)}/options`, rows)
export const replaceInspItemRules = (id: InspId, rows: InspRow[]) =>
  putAction(`${BASE}/items/${idPath(id)}/rules`, rows)

// ---------------------------------------------------------------- 基础库：API配置
export const listInspApiConfigs = (query: InspPayload) => getPage(`${BASE}/api-configs`, query)
export const getInspApiConfig = (id: InspId) => getOne(`${BASE}/api-configs/${idPath(id)}`)
export const createInspApiConfig = (data: InspPayload) => postCreate(`${BASE}/api-configs`, data)
export const updateInspApiConfig = (id: InspId, data: InspPayload) =>
  putAction(`${BASE}/api-configs/${idPath(id)}`, data)
export const deleteInspApiConfig = (id: InspId) => deleteAction(`${BASE}/api-configs/${idPath(id)}`)
export const replaceInspApiMappings = (id: InspId, rows: InspRow[]) =>
  putAction(`${BASE}/api-configs/${idPath(id)}/mappings`, rows)

// ---------------------------------------------------------------- 基础库：模板
export const listInspTemplates = (query: InspPayload) => getPage(`${BASE}/templates`, query)
export const getInspTemplate = (id: InspId) => getOne(`${BASE}/templates/${idPath(id)}`)
export const createInspTemplate = (data: InspPayload) => postCreate(`${BASE}/templates`, data)
export const updateInspTemplate = (id: InspId, data: InspPayload) => putAction(`${BASE}/templates/${idPath(id)}`, data)
export const deleteInspTemplate = (id: InspId) => deleteAction(`${BASE}/templates/${idPath(id)}`)
export const changeInspTemplateStatus = (id: InspId, targetStatus: string) =>
  postAction(`${BASE}/templates/${idPath(id)}/status`, { targetStatus })
export const replaceInspTemplateItems = (id: InspId, rows: InspRow[]) =>
  putAction(`${BASE}/templates/${idPath(id)}/items`, rows)

// ---------------------------------------------------------------- 基础库：对象配置
export const listInspObjectConfigs = (query: InspPayload) => getPage(`${BASE}/object-configs`, query)
export const getInspObjectConfig = (id: InspId) => getOne(`${BASE}/object-configs/${idPath(id)}`)
export const createInspObjectConfig = (data: InspPayload) => postCreate(`${BASE}/object-configs`, data)
export const updateInspObjectConfig = (id: InspId, data: InspPayload) =>
  putAction(`${BASE}/object-configs/${idPath(id)}`, data)
export const deleteInspObjectConfig = (id: InspId) => deleteAction(`${BASE}/object-configs/${idPath(id)}`)
export const replaceInspObjectConfigItems = (id: InspId, rows: InspRow[]) =>
  putAction(`${BASE}/object-configs/${idPath(id)}/items`, rows)

// ---------------------------------------------------------------- 巡检计划
export const listInspPlans = (query: InspPayload) => getPage(`${BASE}/plans`, query)
export const getInspPlan = (id: InspId) => getOne(`${BASE}/plans/${idPath(id)}`)
export const createInspPlan = (data: InspPayload) => postCreate(`${BASE}/plans`, data)
export const updateInspPlan = (id: InspId, data: InspPayload) => putAction(`${BASE}/plans/${idPath(id)}`, data)
export const deleteInspPlan = (id: InspId) => deleteAction(`${BASE}/plans/${idPath(id)}`)
export const changeInspPlanStatus = (id: InspId, data: InspPayload) =>
  postAction(`${BASE}/plans/${idPath(id)}/status`, data)
export const replaceInspPlanObjects = (id: InspId, rows: InspRow[]) =>
  putAction(`${BASE}/plans/${idPath(id)}/objects`, rows)
export const replaceInspPlanSchedules = (id: InspId, rows: InspRow[]) =>
  putAction(`${BASE}/plans/${idPath(id)}/schedules`, rows)
export const replaceInspPlanObjectItems = (planObjectId: InspId, rows: InspRow[]) =>
  putAction(`${BASE}/plans/object-items/${idPath(planObjectId)}`, rows)
export const generateInspPlanTasks = (id: InspId, params?: InspPayload) =>
  postAction(`${BASE}/plans/${idPath(id)}/generate`, undefined, params)
export const generateInspDuePlans = (date?: string) =>
  postAction(`${BASE}/plans/generate-due`, undefined, date ? { date } : undefined)
export const listInspGenerationLogs = (query: InspPayload) => getPage(`${BASE}/plans/generation-logs`, query)

// ---------------------------------------------------------------- 巡检记录（只读）
export const listInspRecords = (query: InspPayload) => getPage(`${BASE}/records`, query)
export const getInspRecord = (id: InspId) => getOne(`${BASE}/records/${idPath(id)}`)

// ---------------------------------------------------------------- 扫码点检
export const getInspScanDetail = (params: InspPayload) => getOne(`${BASE}/scan/detail`, params)

// ---------------------------------------------------------------- 巡检任务
export const listInspTasks = (query: InspPayload) => getPage(`${BASE}/tasks`, query)
export const getInspTask = (id: InspId) => getOne(`${BASE}/tasks/${idPath(id)}`)
export const createInspManualTask = (data: InspPayload) => postCreate(`${BASE}/tasks/manual`, data)
export const startInspTask = (id: InspId) => postAction(`${BASE}/tasks/${idPath(id)}/start`)
export const saveInspTaskDraft = (id: InspId, data: InspPayload) =>
  putAction(`${BASE}/tasks/${idPath(id)}/draft`, data)
export const submitInspTask = (id: InspId, data: InspPayload) =>
  postAction(`${BASE}/tasks/${idPath(id)}/submit`, data)
export const acceptInspTask = (id: InspId) => postAction(`${BASE}/tasks/${idPath(id)}/accept`)
export const cancelInspTask = (id: InspId, reason?: string) =>
  postAction(`${BASE}/tasks/${idPath(id)}/cancel`, { reason })
export const refreshInspOverdue = () => postAction(`${BASE}/tasks/refresh-overdue`)

// ---------------------------------------------------------------- 整改
export const listInspRectifications = (query: InspPayload) => getPage(`${BASE}/rectifications`, query)
export const getInspRectification = (id: InspId) => getOne(`${BASE}/rectifications/${idPath(id)}`)
export const assignInspRectification = (id: InspId, data: InspPayload) =>
  postAction(`${BASE}/rectifications/${idPath(id)}/assign`, data)
export const progressInspRectification = (id: InspId, data: InspPayload) =>
  putAction(`${BASE}/rectifications/${idPath(id)}/progress`, data)
export const submitInspRectification = (id: InspId, data: InspPayload) =>
  postAction(`${BASE}/rectifications/${idPath(id)}/submit`, data)
export const reviewInspRectification = (id: InspId, data: InspPayload) =>
  postAction(`${BASE}/rectifications/${idPath(id)}/review`, data)
export const cancelInspRectification = (id: InspId, reason?: string) =>
  postAction(`${BASE}/rectifications/${idPath(id)}/cancel`, { reason })
export const addInspRectificationFile = (id: InspId, data: InspPayload) =>
  postCreate(`${BASE}/rectifications/${idPath(id)}/files`, data)

// ---------------------------------------------------------------- EAM 保养标准
export const listMaintStandards = (query: InspPayload) => getPage(`${MAINT_BASE}/standards`, query)
export const getMaintStandard = (id: InspId) => getOne(`${MAINT_BASE}/standards/${idPath(id)}`)
export const createMaintStandard = (data: InspPayload) => postCreate(`${MAINT_BASE}/standards`, data)
export const updateMaintStandard = (id: InspId, data: InspPayload) =>
  putAction(`${MAINT_BASE}/standards/${idPath(id)}`, data)
export const replaceMaintStandardItems = (id: InspId, rows: InspRow[]) =>
  putAction(`${MAINT_BASE}/standards/${idPath(id)}/items`, rows)

// ---------------------------------------------------------------- EAM 保养计划
export const listMaintPlans = (query: InspPayload) => getPage(`${MAINT_BASE}/plans`, query)
export const getMaintPlan = (id: InspId) => getOne(`${MAINT_BASE}/plans/${idPath(id)}`)
export const createMaintPlan = (data: InspPayload) => postCreate(`${MAINT_BASE}/plans`, data)
export const updateMaintPlan = (id: InspId, data: InspPayload) =>
  putAction(`${MAINT_BASE}/plans/${idPath(id)}`, data)
export const changeMaintPlanStatus = (id: InspId, data: InspPayload) =>
  postAction(`${MAINT_BASE}/plans/${idPath(id)}/status`, data)
export const replaceMaintPlanEquipments = (id: InspId, rows: InspRow[]) =>
  putAction(`${MAINT_BASE}/plans/${idPath(id)}/equipments`, rows)
export const generateMaintPlanTasks = (id: InspId, date?: string) =>
  postAction(`${MAINT_BASE}/plans/${idPath(id)}/generate`, undefined, date ? { date } : undefined)
export const generateMaintDuePlans = (date?: string) =>
  postAction(`${MAINT_BASE}/plans/generate-due`, undefined, date ? { date } : undefined)

// ---------------------------------------------------------------- EAM 保养工单
export const listMaintTasks = (query: InspPayload) => getPage(`${MAINT_BASE}/tasks`, query)
export const getMaintTask = (id: InspId) => getOne(`${MAINT_BASE}/tasks/${idPath(id)}`)
export const createMaintManualTask = (data: InspPayload) => postCreate(`${MAINT_BASE}/tasks/manual`, data)
export const startMaintTask = (id: InspId) => postAction(`${MAINT_BASE}/tasks/${idPath(id)}/start`)
export const saveMaintTaskItem = (taskId: InspId, itemId: InspId, data: InspPayload) =>
  putAction(`${MAINT_BASE}/tasks/${idPath(taskId)}/items/${idPath(itemId)}`, data)
export const addMaintMaterial = (taskId: InspId, data: InspPayload) =>
  postCreate(`${MAINT_BASE}/tasks/${idPath(taskId)}/materials`, data)
export const deleteMaintMaterial = (taskId: InspId, materialId: InspId) =>
  deleteAction(`${MAINT_BASE}/tasks/${idPath(taskId)}/materials/${idPath(materialId)}`)
export const addMaintLabor = (taskId: InspId, data: InspPayload) =>
  postCreate(`${MAINT_BASE}/tasks/${idPath(taskId)}/labors`, data)
export const deleteMaintLabor = (taskId: InspId, laborId: InspId) =>
  deleteAction(`${MAINT_BASE}/tasks/${idPath(taskId)}/labors/${idPath(laborId)}`)
export const linkMaintAcceptanceInspection = (id: InspId, inspTaskId: InspId) =>
  postAction(`${MAINT_BASE}/tasks/${idPath(id)}/acceptance-inspection`, undefined, { inspTaskId })
export const completeMaintTask = (id: InspId, data: InspPayload) =>
  postAction(`${MAINT_BASE}/tasks/${idPath(id)}/complete`, data)
export const acceptMaintTask = (id: InspId, data?: InspPayload) =>
  postAction(`${MAINT_BASE}/tasks/${idPath(id)}/accept`, data)
export const cancelMaintTask = (id: InspId, reason?: string) =>
  postAction(`${MAINT_BASE}/tasks/${idPath(id)}/cancel`, { reason })
export const refreshMaintOverdue = () => postAction(`${MAINT_BASE}/tasks/refresh-overdue`)

// 供页面按需使用
export const inspApiHelpers = { getList }
