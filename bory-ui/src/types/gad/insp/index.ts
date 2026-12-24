/** 统一巡检/点检/EAM保养引擎前端类型契约（对应 `/gad/insp` 与 `/gad/eam/maint`）。 */

export type InspId = string | number
export type InspRow = Record<string, any>
export type InspPayload = Record<string, any>

export interface InspPageQuery {
  pageNum: number
  pageSize: number
  keyword?: string
}

export interface OptionItem {
  label: string
  value: string
  tagType?: 'primary' | 'success' | 'info' | 'warning' | 'danger'
}

export const DOMAIN_OPTIONS: OptionItem[] = [
  { label: '行政管理', value: 'ADM', tagType: 'primary' },
  { label: '设备管理', value: 'EAM', tagType: 'success' }
]

export const USAGE_OPTIONS: OptionItem[] = [
  { label: '巡检', value: 'INSPECTION', tagType: 'primary' },
  { label: '专项检查', value: 'SPECIAL', tagType: 'warning' },
  { label: '保养', value: 'MAINTENANCE', tagType: 'success' }
]

export const PLAN_USAGE_OPTIONS: OptionItem[] = [
  { label: '巡检', value: 'INSPECTION', tagType: 'primary' },
  { label: '专项检查', value: 'SPECIAL', tagType: 'warning' }
]

export const TEMPLATE_STATUS_OPTIONS: OptionItem[] = [
  { label: '草稿', value: 'DRAFT', tagType: 'info' },
  { label: '启用', value: 'ACTIVE', tagType: 'success' },
  { label: '停用', value: 'INACTIVE', tagType: 'danger' }
]

export const RULE_TYPE_OPTIONS: OptionItem[] = [
  { label: '选项判定', value: 'OPTION' },
  { label: '数值范围', value: 'NUMBER' },
  { label: '表达式比较', value: 'EXPRESSION' }
]

export const RULE_OPERATOR_OPTIONS: OptionItem[] = [
  { label: '大于 (GT)', value: 'GT' },
  { label: '大于等于 (GTE)', value: 'GTE' },
  { label: '小于 (LT)', value: 'LT' },
  { label: '小于等于 (LTE)', value: 'LTE' },
  { label: '等于 (EQ)', value: 'EQ' },
  { label: '不等于 (NE)', value: 'NE' },
  { label: '区间内 (BETWEEN)', value: 'BETWEEN' },
  { label: '区间外 (NOT_BETWEEN)', value: 'NOT_BETWEEN' }
]

export const CONFIG_ACTION_OPTIONS: OptionItem[] = [
  { label: '新增', value: 'ADD', tagType: 'success' },
  { label: '覆盖', value: 'OVERRIDE', tagType: 'warning' },
  { label: '移除', value: 'REMOVE', tagType: 'danger' }
]

export const CONFIG_SOURCE_OPTIONS: OptionItem[] = [
  { label: '模板', value: 'TEMPLATE', tagType: 'primary' },
  { label: '对象配置', value: 'OBJECT', tagType: 'warning' },
  { label: '自定义', value: 'CUSTOM', tagType: 'info' }
]

export const NULL_POLICY_OPTIONS: OptionItem[] = [
  { label: '报错', value: 'ERROR', tagType: 'danger' },
  { label: '置空', value: 'EMPTY', tagType: 'info' },
  { label: '默认值', value: 'DEFAULT', tagType: 'warning' }
]

export const API_AUTH_OPTIONS: OptionItem[] = [
  { label: '无', value: 'NONE' },
  { label: 'Bearer', value: 'BEARER' },
  { label: 'API Key', value: 'API_KEY' }
]

export const HTTP_METHOD_OPTIONS: OptionItem[] = [
  { label: 'GET', value: 'GET' },
  { label: 'POST', value: 'POST' }
]

export const SCHEDULE_TYPE_OPTIONS: OptionItem[] = [
  { label: '每天', value: 'DAILY' },
  { label: '每周', value: 'WEEKLY' },
  { label: '每月', value: 'MONTHLY' },
  { label: '间隔', value: 'INTERVAL' },
  { label: '单次', value: 'ONCE' }
]

export const WEEKDAY_OPTIONS: { label: string; value: number }[] = [
  { label: '周一', value: 1 },
  { label: '周二', value: 2 },
  { label: '周三', value: 3 },
  { label: '周四', value: 4 },
  { label: '周五', value: 5 },
  { label: '周六', value: 6 },
  { label: '周日', value: 7 }
]

export const MONTH_DAY_OPTIONS: { label: string; value: number }[] = Array.from(
  { length: 31 },
  (_, index) => ({ label: `${index + 1} 号`, value: index + 1 })
)

export const TIMEZONE_OPTIONS: string[] = [
  'Asia/Shanghai',
  'Asia/Tokyo',
  'Asia/Singapore',
  'Asia/Kolkata',
  'Europe/London',
  'Europe/Berlin',
  'America/New_York',
  'America/Los_Angeles',
  'UTC'
]

export const OBJECT_TYPE_OPTIONS: OptionItem[] = [
  { label: '地点', value: 'LOCATION', tagType: 'primary' },
  { label: '设备', value: 'EQUIPMENT', tagType: 'success' }
]

export const DATA_TYPE_OPTIONS: OptionItem[] = [
  { label: '是否', value: 'BOOLEAN' },
  { label: '数值', value: 'NUMBER' },
  { label: '单选', value: 'SINGLE_SELECT' },
  { label: '多选', value: 'MULTI_SELECT' },
  { label: '文本', value: 'TEXT' },
  { label: '日期', value: 'DATE' },
  { label: '日期时间', value: 'DATETIME' },
  { label: '文件', value: 'FILE' }
]

export const DATA_SOURCE_OPTIONS: OptionItem[] = [
  { label: '手工录入', value: 'MANUAL' },
  { label: '接口采集', value: 'API' },
  { label: '系统取值', value: 'SYSTEM' }
]

export const COLLECTION_STRATEGY_OPTIONS: OptionItem[] = [
  { label: '可编辑', value: 'EDITABLE' },
  { label: '只读', value: 'READ_ONLY' }
]

export const PLAN_STATUS_OPTIONS: OptionItem[] = [
  { label: '草稿', value: 'DRAFT', tagType: 'info' },
  { label: '启用', value: 'ACTIVE', tagType: 'success' },
  { label: '暂停', value: 'SUSPENDED', tagType: 'warning' },
  { label: '关闭', value: 'CLOSED', tagType: 'danger' }
]

export const TASK_STATUS_OPTIONS: OptionItem[] = [
  { label: '待执行', value: 'PENDING', tagType: 'info' },
  { label: '执行中', value: 'IN_PROGRESS', tagType: 'warning' },
  { label: '待验收', value: 'PENDING_ACCEPTANCE', tagType: 'primary' },
  { label: '已完成', value: 'COMPLETED', tagType: 'success' },
  { label: '已取消', value: 'CANCELLED', tagType: 'danger' }
]

export const RECT_STATUS_OPTIONS: OptionItem[] = [
  { label: '待处理', value: 'PENDING', tagType: 'info' },
  { label: '整改中', value: 'IN_PROGRESS', tagType: 'warning' },
  { label: '待复查', value: 'PENDING_REVIEW', tagType: 'primary' },
  { label: '已关闭', value: 'CLOSED', tagType: 'success' },
  { label: '已取消', value: 'CANCELLED', tagType: 'danger' }
]

export const LEVEL_OPTIONS: OptionItem[] = [
  { label: '一般', value: 'LOW', tagType: 'info' },
  { label: '较重', value: 'MEDIUM', tagType: 'warning' },
  { label: '严重', value: 'HIGH', tagType: 'danger' }
]

export const RESULT_STATUS_OPTIONS: OptionItem[] = [
  { label: '合格', value: 'PASS', tagType: 'success' },
  { label: '不合格', value: 'FAIL', tagType: 'danger' },
  { label: '不适用', value: 'NOT_APPLICABLE', tagType: 'info' }
]

export const MAINT_TYPE_OPTIONS: OptionItem[] = [
  { label: '日常保养', value: 'ROUTINE', tagType: 'primary' },
  { label: '预防性保养', value: 'PREVENTIVE', tagType: 'success' },
  { label: '大修', value: 'OVERHAUL', tagType: 'danger' }
]

export const TRIGGER_MODE_OPTIONS: OptionItem[] = [
  { label: '日历周期', value: 'CALENDAR', tagType: 'primary' },
  { label: '运行时长', value: 'RUN_HOURS', tagType: 'warning' },
  { label: '生产数量', value: 'PRODUCTION_QTY', tagType: 'warning' },
  { label: '复合触发', value: 'COMBINED', tagType: 'info' },
  { label: '手动', value: 'MANUAL', tagType: 'info' }
]

export const OPERATION_TYPE_OPTIONS: OptionItem[] = [
  { label: '检查', value: 'CHECK' },
  { label: '清洁', value: 'CLEAN' },
  { label: '润滑', value: 'LUBRICATE' },
  { label: '更换', value: 'REPLACE' },
  { label: '调整', value: 'ADJUST' },
  { label: '测试', value: 'TEST' },
  { label: '其他', value: 'OTHER' }
]

export const ISSUE_STATUS_OPTIONS: OptionItem[] = [
  { label: '待发料', value: 'PENDING', tagType: 'info' },
  { label: '已发料', value: 'ISSUED', tagType: 'success' }
]

export const MAIN_FORM_STYLE_OPTIONS: OptionItem[] = [
  { label: '标准表单', value: 'STANDARD', tagType: 'primary' },
  { label: '检查清单', value: 'CHECKLIST', tagType: 'success' }
]

export const FORM_STYLE_OPTIONS: OptionItem[] = MAIN_FORM_STYLE_OPTIONS

export const OVERDUE_POLICY_OPTIONS: OptionItem[] = [
  { label: '允许逾期后继续执行', value: 'KEEP_OPEN', tagType: 'warning' }
]

export const INTERVAL_UNIT_OPTIONS: OptionItem[] = [
  { label: '小时', value: 'HOUR', tagType: 'primary' },
  { label: '天', value: 'DAY', tagType: 'info' }
]

export const STANDARD_ITEM_TYPE_OPTIONS: OptionItem[] = [
  { label: '文本', value: 'TEXT', tagType: 'primary' },
  { label: '数值', value: 'NUMBER', tagType: 'success' },
  { label: '是否', value: 'BOOLEAN', tagType: 'info' },
  { label: '单选', value: 'SELECT', tagType: 'warning' },
  { label: '日期时间', value: 'DATETIME', tagType: 'primary' },
  { label: '图片', value: 'IMAGE', tagType: 'success' },
  { label: '备注', value: 'REMARK', tagType: 'info' }
]

export const INSP_TASK_STATUS_OPTIONS: OptionItem[] = [
  { label: '待执行', value: 'PENDING', tagType: 'info' },
  { label: '执行中', value: 'IN_PROGRESS', tagType: 'warning' },
  { label: '已完成', value: 'COMPLETED', tagType: 'success' },
  { label: '已取消', value: 'CANCELLED', tagType: 'danger' }
]

export const RECORD_RESULT_OPTIONS: OptionItem[] = [
  { label: '正常', value: 'PASS', tagType: 'success' },
  { label: '异常', value: 'FAIL', tagType: 'danger' }
]

export const PLAN_PERIOD_OPTIONS: OptionItem[] = [
  { label: '每天', value: 'DAILY' },
  { label: '每隔几小时/天', value: 'INTERVAL' },
  { label: '每周', value: 'WEEKLY' },
  { label: '每月', value: 'MONTHLY' }
]

export const PLAN_ACTIVE_SCHEDULE_TYPES: string[] = ['DAILY', 'WEEKLY', 'MONTHLY', 'INTERVAL']

export interface InspStandardOptionInput {
  optionLabel: string
  optionValue?: string | null
  isAbnormal?: number
  isDefault?: number
  sortNo?: number
}

export interface InspStandardOptionView {
  optionLabel: string
  optionValue?: string | null
  isAbnormal?: number
  isDefault?: number
  sortNo?: number
}

export interface InspStandardItemInput {
  itemId?: string | number | null
  itemName: string
  itemType: string
  required?: number
  requirePhoto?: number
  sortNo?: number
  maxLength?: number | null
  maxCount?: number | null
  unit?: string | null
  precision?: number | null
  minValue?: string | number | null
  maxValue?: string | number | null
  trueLabel?: string | null
  falseLabel?: string | null
  options?: InspStandardOptionInput[]
}

export interface InspStandardItemView extends InspStandardItemInput {
  itemId?: string | number | null
  itemCode?: string
  dataType?: string
  versionNo?: number
  options?: InspStandardOptionView[]
}

export interface InspStandardSaveRequest {
  templateName: string
  objectType: string
  categoryCode?: string | null
  formStyle: string
  status?: string | null
  description?: string | null
  versionNo?: number | null
  items: InspStandardItemInput[]
}

export interface InspStandardDetail {
  template: InspRow
  objectType: string
  items: InspStandardItemView[]
}

export interface InspRecordRow {
  id: string
  taskId: string
  taskCode: string
  businessDomain?: string
  itemUsage?: string
  planId?: string | null
  planName?: string | null
  templateId?: string | null
  templateName?: string | null
  templateCode?: string | null
  formStyle?: string | null
  objectType?: string | null
  objectId?: string
  objectCodeSnapshot?: string | null
  objectNameSnapshot?: string | null
  assigneeId?: string | null
  assigneeNameSnapshot?: string | null
  departmentNameSnapshot?: string | null
  scheduledDate?: string | null
  scheduledAt?: string | null
  dueAt?: string | null
  startedAt?: string | null
  submittedAt?: string | null
  completedAt?: string | null
  isOverdue?: number | null
  overdueMinutes?: number | null
  taskStatus?: string | null
  resultStatus?: string | null
  abnormalCount?: number | null
  filledCount?: number | null
}

export interface InspTaskFileView {
  id?: string | number
  fileId?: string | number
  fileNameSnapshot?: string | null
  sortNo?: number | null
}

export interface InspTaskItemView {
  item: InspRow
  result: InspRow | null
  files: InspTaskFileView[]
}

export interface InspTaskDetail {
  task: InspRow
  snapshot: InspRow
  items: InspTaskItemView[]
  editable?: boolean
  assignee?: boolean
  record?: InspRow
}

export function optionLabel(options: OptionItem[], value?: string | null): string {
  if (!value) return '-'
  return options.find((item) => item.value === value)?.label ?? value
}

export function optionTagType(
  options: OptionItem[],
  value?: string | null
): 'primary' | 'success' | 'info' | 'warning' | 'danger' {
  return options.find((item) => item.value === value)?.tagType ?? 'info'
}
