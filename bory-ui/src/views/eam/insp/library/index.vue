<script setup name="GadInspLibrary" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  changeInspTemplateStatus,
  createInspTemplate,
  deleteInspTemplate,
  getInspTemplate,
  listInspTemplates,
  updateInspTemplate
} from '@/api/eam/insp'
import {
  FORM_STYLE_OPTIONS,
  OBJECT_TYPE_OPTIONS,
  STANDARD_ITEM_TYPE_OPTIONS,
  TEMPLATE_STATUS_OPTIONS,
  optionLabel,
  optionTagType,
  type InspPayload,
  type InspRow,
  type InspStandardDetail,
  type InspStandardItemInput,
  type InspStandardItemView,
  type InspStandardOptionInput,
  type InspStandardSaveRequest
} from '@/types/eam/insp'
import { checkPermi } from '@/utils/permission'
import { detailArray, detailRecord, notifyError } from '../shared'

const PERM = {
  list: 'eam:insp:library:list',
  edit: 'eam:insp:library:edit'
} as const

function can(code: string): boolean {
  return checkPermi([code])
}

const loading = ref(false)
const rows = ref<InspRow[]>([])
const total = ref(0)
const query = reactive<Record<string, any>>({
  pageNum: 1,
  pageSize: 10,
  status: '',
  objectType: '',
  categoryCode: '',
  formStyle: '',
  keyword: ''
})

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await listInspTemplates(query)
    rows.value = page.rows
    total.value = page.total
  } catch (error) {
    rows.value = []
    total.value = 0
    notifyError(error)
  } finally {
    loading.value = false
  }
}

function search(): void {
  query.pageNum = 1
  void load()
}

function resetQuery(): void {
  Object.assign(query, {
    pageNum: 1,
    status: '',
    objectType: '',
    categoryCode: '',
    formStyle: '',
    keyword: ''
  })
  void load()
}

function changePage(page: number): void {
  query.pageNum = page
  void load()
}

function changeSize(size: number): void {
  query.pageSize = size
  query.pageNum = 1
  void load()
}

// ---------------------------------------------------------------- 编辑

interface EditableItem {
  key: string
  itemId: string | number | null
  itemCode: string
  itemName: string
  itemType: string
  required: number
  requirePhoto: number
  sortNo: number
  maxLength: number | null
  maxCount: number | null
  unit: string
  precision: number | null
  minValue: string
  maxValue: string
  trueLabel: string
  falseLabel: string
  options: EditableOption[]
}

interface EditableOption {
  key: string
  optionLabel: string
  optionValue: string
  isAbnormal: number
  isDefault: number
  sortNo: number
}

let keySeq = 0
function nextKey(): string {
  keySeq += 1
  return `ik-${Date.now()}-${keySeq}`
}

const drawerVisible = ref(false)
const drawerLoading = ref(false)
const saving = ref(false)
const isEdit = ref(false)
const editingId = ref<string | number | null>(null)
const formRef = ref()
const form = reactive<Record<string, any>>({
  templateCode: '',
  templateName: '',
  objectType: '',
  categoryCode: '',
  formStyle: 'STANDARD',
  status: 'DRAFT',
  description: ''
})
const formItems = ref<EditableItem[]>([])
const statusOptions = computed(() => {
  if (!isEdit.value) return TEMPLATE_STATUS_OPTIONS
  if (form.status === 'DRAFT') return TEMPLATE_STATUS_OPTIONS
  if (form.status === 'ACTIVE') {
    return TEMPLATE_STATUS_OPTIONS.filter((o) => o.value !== 'DRAFT')
  }
  return TEMPLATE_STATUS_OPTIONS.filter((o) => o.value !== 'DRAFT')
})

const rules = {
  templateName: [{ required: true, message: '请输入巡检名称', trigger: 'blur' }],
  objectType: [{ required: true, message: '请选择对象类型', trigger: 'change' }],
  formStyle: [{ required: true, message: '请选择表单样式', trigger: 'change' }]
}

function defaultItem(): EditableItem {
  return {
    key: nextKey(),
    itemId: null,
    itemCode: '',
    itemName: '',
    itemType: 'BOOLEAN',
    required: 1,
    requirePhoto: 0,
    sortNo: formItems.value.length + 1,
    maxLength: 200,
    maxCount: 4,
    unit: '',
    precision: null,
    minValue: '',
    maxValue: '',
    trueLabel: '正常',
    falseLabel: '异常',
    options: []
  }
}

function defaultOption(index: number): EditableOption {
  return {
    key: nextKey(),
    optionLabel: '',
    optionValue: '',
    isAbnormal: 0,
    isDefault: 0,
    sortNo: index + 1
  }
}

function normalizeItemType(view: InspStandardItemView): string {
  const raw = String(view.itemType || '').toUpperCase()
  if (raw === 'REMARK') return 'REMARK'
  if (['TEXT', 'NUMBER', 'BOOLEAN', 'SELECT', 'DATETIME', 'IMAGE'].includes(raw)) return raw
  const dataType = String(view.dataType || '').toUpperCase()
  if (dataType === 'NUMBER') return 'NUMBER'
  if (dataType === 'BOOLEAN') return 'BOOLEAN'
  if (dataType === 'SINGLE_SELECT') return 'SELECT'
  if (dataType === 'DATETIME' || dataType === 'DATE') return 'DATETIME'
  if (dataType === 'FILE') return 'IMAGE'
  return 'TEXT'
}

function toEditableItem(view: InspStandardItemView, index: number): EditableItem {
  const itemType = normalizeItemType(view)
  const options = Array.isArray(view.options)
    ? view.options.map((opt, idx) => ({
        key: nextKey(),
        optionLabel: String(opt.optionLabel ?? ''),
        optionValue: String(opt.optionValue ?? ''),
        isAbnormal: Number(opt.isAbnormal ?? 0) === 1 ? 1 : 0,
        isDefault: Number(opt.isDefault ?? 0) === 1 ? 1 : 0,
        sortNo: Number(opt.sortNo ?? idx + 1)
      }))
    : []
  return {
    key: nextKey(),
    itemId: view.itemId ?? null,
    itemCode: String(view.itemCode ?? ''),
    itemName: String(view.itemName ?? ''),
    itemType,
    required: Number(view.required ?? 0) === 1 ? 1 : 0,
    requirePhoto: Number(view.requirePhoto ?? 0) === 1 ? 1 : 0,
    sortNo: Number(view.sortNo ?? index + 1),
    maxLength: view.maxLength === null || view.maxLength === undefined ? (itemType === 'REMARK' ? 500 : 200) : Number(view.maxLength),
    maxCount: view.maxCount === null || view.maxCount === undefined ? 4 : Number(view.maxCount),
    unit: String(view.unit ?? ''),
    precision: view.precision === null || view.precision === undefined ? null : Number(view.precision),
    minValue: view.minValue === null || view.minValue === undefined ? '' : String(view.minValue),
    maxValue: view.maxValue === null || view.maxValue === undefined ? '' : String(view.maxValue),
    trueLabel: String(view.trueLabel ?? '正常'),
    falseLabel: String(view.falseLabel ?? '异常'),
    options
  }
}

function resetForm(): void {
  form.templateCode = ''
  form.templateName = ''
  form.objectType = ''
  form.categoryCode = ''
  form.formStyle = 'STANDARD'
  form.status = 'DRAFT'
  form.description = ''
  formItems.value = []
}

async function openCreate(): Promise<void> {
  resetForm()
  isEdit.value = false
  editingId.value = null
  formItems.value = [defaultItem()]
  drawerVisible.value = true
  formRef.value?.clearValidate?.()
}

async function openEdit(row: InspRow): Promise<void> {
  resetForm()
  isEdit.value = true
  editingId.value = row.id
  drawerVisible.value = true
  drawerLoading.value = true
  try {
    const detail = (await getInspTemplate(row.id)) as unknown as InspStandardDetail
    const template = detailRecord(detail.template)
    const rawItems = detailArray(detail.items) as InspStandardItemView[]
    form.templateCode = String(template.templateCode ?? '')
    form.templateName = String(template.templateName ?? '')
    form.objectType = String(detail.objectType || template.objectType || '')
    form.categoryCode = String(template.categoryCode ?? '')
    form.formStyle = String(template.formStyle || 'STANDARD')
    form.status = String(template.status || 'DRAFT')
    form.description = String(template.description ?? '')
    formItems.value = rawItems.map((view, index) => toEditableItem(view, index))
    if (formItems.value.length === 0) formItems.value = [defaultItem()]
  } catch (error) {
    drawerVisible.value = false
    notifyError(error)
  } finally {
    drawerLoading.value = false
  }
}

function addItem(): void {
  formItems.value.push(defaultItem())
}

function removeItem(index: number): void {
  formItems.value.splice(index, 1)
  formItems.value.forEach((item: EditableItem, idx: number) => {
    if (!item.sortNo) item.sortNo = idx + 1
  })
}

function moveItem(index: number, delta: number): void {
  const target = index + delta
  if (target < 0 || target >= formItems.value.length) return
  const list = [...formItems.value]
  const [moved] = list.splice(index, 1)
  list.splice(target, 0, moved)
  formItems.value = list.map((item, idx) => ({ ...item, sortNo: idx + 1 }))
}

function onItemTypeChange(item: EditableItem): void {
  if (item.itemType === 'TEXT') {
    item.maxLength = item.maxLength ?? 200
  } else if (item.itemType === 'REMARK') {
    item.maxLength = 500
  } else if (item.itemType === 'IMAGE') {
    item.maxCount = item.maxCount ?? 4
  } else if (item.itemType === 'BOOLEAN') {
    if (!item.trueLabel) item.trueLabel = '正常'
    if (!item.falseLabel) item.falseLabel = '异常'
  } else if (item.itemType === 'SELECT') {
    if (item.options.length === 0) item.options = [defaultOption(0)]
  }
}

function addOption(item: EditableItem): void {
  item.options.push(defaultOption(item.options.length))
}

function removeOption(item: EditableItem, index: number): void {
  item.options.splice(index, 1)
}

function optionalNumber(value: unknown): number | null {
  if (value === null || value === undefined || value === '') return null
  const num = Number(value)
  return Number.isFinite(num) ? num : null
}

function textOrNull(value: unknown): string | null {
  const text = String(value ?? '').trim()
  return text === '' ? null : text
}

function validateForm(): string | null {
  if (!String(form.templateName || '').trim()) return '请输入巡检名称'
  if (!form.objectType) return '请选择对象类型'
  if (!form.formStyle) return '请选择表单样式'
  if (formItems.value.length === 0) return '巡检标准至少需要 1 个巡检项'
  for (let i = 0; i < formItems.value.length; i += 1) {
    const item = formItems.value[i]
    const label = `第 ${i + 1} 个巡检项`
    if (!item.itemName.trim()) return `${label}请输入名称`
    if (!item.itemType) return `${label}请选择类型`
    if (item.itemType === 'SELECT') {
      if (item.options.length === 0) return `巡检项「${item.itemName}」至少需要一个选项`
      for (let j = 0; j < item.options.length; j += 1) {
        if (!item.options[j].optionLabel.trim()) {
          return `巡检项「${item.itemName}」第 ${j + 1} 个选项名称不能为空`
        }
      }
    }
    if (item.itemType === 'BOOLEAN') {
      const trueLabel = (item.trueLabel || '正常').trim()
      const falseLabel = (item.falseLabel || '异常').trim()
      if (!trueLabel || !falseLabel) return `巡检项「${item.itemName}」是否标签不能为空`
      if (trueLabel === falseLabel) return `巡检项「${item.itemName}」正常标签与异常标签不能相同`
      if (trueLabel.length > 32 || falseLabel.length > 32) return `巡检项「${item.itemName}」是否标签不能超过 32 字`
    }
    if (item.itemType === 'NUMBER' && item.minValue !== '' && item.maxValue !== '') {
      const min = Number(item.minValue)
      const max = Number(item.maxValue)
      if (!Number.isFinite(min) || !Number.isFinite(max)) return `巡检项「${item.itemName}」数值范围不是有效数字`
      if (min > max) return `巡检项「${item.itemName}」最小值不能大于最大值`
    }
  }
  return null
}

function buildPayload(): InspStandardSaveRequest {
  const items: InspStandardItemInput[] = formItems.value.map((item: EditableItem, index: number) => {
    const input: InspStandardItemInput = {
      itemId: item.itemId,
      itemName: item.itemName.trim(),
      itemType: item.itemType,
      required: item.required ? 1 : 0,
      requirePhoto: item.requirePhoto ? 1 : 0,
      sortNo: index + 1
    }
    if (item.itemType === 'TEXT') {
      input.maxLength = optionalNumber(item.maxLength) ?? 200
    } else if (item.itemType === 'REMARK') {
      input.maxLength = optionalNumber(item.maxLength) ?? 500
    } else if (item.itemType === 'NUMBER') {
      input.unit = textOrNull(item.unit)
      input.precision = optionalNumber(item.precision)
      input.minValue = textOrNull(item.minValue)
      input.maxValue = textOrNull(item.maxValue)
    } else if (item.itemType === 'BOOLEAN') {
      input.trueLabel = item.trueLabel.trim() || '正常'
      input.falseLabel = item.falseLabel.trim() || '异常'
    } else if (item.itemType === 'SELECT') {
      const options: InspStandardOptionInput[] = item.options.map((opt: EditableOption, idx: number) => ({
        optionLabel: opt.optionLabel.trim(),
        optionValue: opt.optionValue.trim() || null,
        isAbnormal: opt.isAbnormal ? 1 : 0,
        isDefault: opt.isDefault ? 1 : 0,
        sortNo: idx + 1
      }))
      input.options = options
    } else if (item.itemType === 'IMAGE') {
      input.maxCount = optionalNumber(item.maxCount) ?? 4
    }
    return input
  })
  return {
    templateName: form.templateName.trim(),
    objectType: form.objectType,
    categoryCode: textOrNull(form.categoryCode),
    formStyle: form.formStyle,
    status: form.status,
    description: textOrNull(form.description),
    versionNo: null,
    items
  }
}

async function save(): Promise<void> {
  const message = validateForm()
  if (message) {
    ElMessage.warning(message)
    return
  }
  await formRef.value?.validate?.().catch(() => Promise.reject(new Error('validate')))
  saving.value = true
  try {
    const payload = buildPayload()
    if (isEdit.value && editingId.value !== null) {
      await updateInspTemplate(editingId.value, payload as unknown as InspPayload)
      ElMessage.success('巡检标准已保存')
    } else {
      await createInspTemplate(payload as unknown as InspPayload)
      ElMessage.success('巡检标准已创建')
    }
    drawerVisible.value = false
    await load()
  } catch (error) {
    if ((error as Error)?.message !== 'validate') notifyError(error)
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: InspRow, target: string): Promise<void> {
  const actionText = target === 'ACTIVE' ? '启用' : '停用'
  try {
    await ElMessageBox.confirm(`确认${actionText}巡检标准「${row.templateName}」？`, `${actionText}确认`, {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    await changeInspTemplateStatus(row.id, target)
    ElMessage.success(`已${actionText}`)
    await load()
  } catch (error) {
    notifyError(error)
  }
}

async function removeRow(row: InspRow): Promise<void> {
  try {
    await ElMessageBox.confirm(`确认删除巡检标准「${row.templateName}」？删除后不可恢复。`, '删除确认', {
      type: 'warning'
    })
  } catch {
    return
  }
  try {
    await deleteInspTemplate(row.id)
    ElMessage.success('巡检标准已删除')
    await load()
  } catch (error) {
    notifyError(error)
  }
}

function itemTypeSummary(item: EditableItem): string {
  const parts: string[] = []
  if (item.itemType === 'TEXT') parts.push(`最大长度 ${item.maxLength ?? 200}`)
  if (item.itemType === 'REMARK') parts.push(`多行备注，最大长度 ${item.maxLength ?? 500}`)
  if (item.itemType === 'NUMBER') {
    if (item.unit) parts.push(`单位 ${item.unit}`)
    if (item.precision !== null && item.precision !== undefined) parts.push(`精度 ${item.precision}`)
    if (item.minValue !== '' || item.maxValue !== '') {
      parts.push(`范围 ${item.minValue || '-∞'} ~ ${item.maxValue || '+∞'}`)
    }
  }
  if (item.itemType === 'BOOLEAN') parts.push(`正常「${item.trueLabel || '正常'}」/ 异常「${item.falseLabel || '异常'}」`)
  if (item.itemType === 'SELECT') parts.push(`${item.options.length} 个选项`)
  if (item.itemType === 'IMAGE') parts.push(`最多 ${item.maxCount ?? 4} 张`)
  if (item.itemType === 'DATETIME') parts.push('日期时间选择')
  return parts.join('；') || '无额外配置'
}

onMounted(() => {
  void load()
})
</script>

<template>
  <div class="insp-page">
    <el-card shadow="never" class="toolbar-card">
      <div class="toolbar">
        <div class="filters">
          <el-input v-model="query.keyword" clearable placeholder="编码 / 名称" style="width: 200px" @keyup.enter="search" />
          <el-select v-model="query.status" clearable placeholder="状态" style="width: 120px">
            <el-option v-for="opt in TEMPLATE_STATUS_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
          <el-select v-model="query.objectType" clearable placeholder="对象类型" style="width: 130px">
            <el-option v-for="opt in OBJECT_TYPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
          <el-select v-model="query.formStyle" clearable placeholder="表单样式" style="width: 130px">
            <el-option v-for="opt in FORM_STYLE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
          <el-input v-model="query.categoryCode" clearable placeholder="巡检分类" style="width: 140px" @keyup.enter="search" />
          <BzButton variant="primary" @click="search">查询</BzButton>
          <BzButton @click="resetQuery">重置</BzButton>
        </div>
        <div class="actions">
          <BzButton v-if="can(PERM.edit)" variant="primary" @click="openCreate">新增巡检标准</BzButton>
        </div>
      </div>
    </el-card>

    <el-card shadow="never" class="table-card">
      <el-table v-loading="loading" :data="rows" border stripe size="small" empty-text="暂无巡检标准">
        <el-table-column prop="templateCode" label="标准编码" width="150" />
        <el-table-column prop="templateName" label="巡检名称" min-width="180" show-overflow-tooltip />
        <el-table-column label="对象类型" width="96">
          <template #default="{ row }">
            {{ optionLabel(OBJECT_TYPE_OPTIONS, row.objectType) }}
          </template>
        </el-table-column>
        <el-table-column prop="categoryCode" label="巡检分类" width="120">
          <template #default="{ row }">{{ row.categoryCode || '-' }}</template>
        </el-table-column>
        <el-table-column label="表单样式" width="104">
          <template #default="{ row }">
            {{ optionLabel(FORM_STYLE_OPTIONS, row.formStyle) }}
          </template>
        </el-table-column>
        <el-table-column prop="itemCount" label="项次数" width="80" align="center" />
        <el-table-column label="状态" width="84">
          <template #default="{ row }">
            <el-tag size="small" :type="optionTagType(TEMPLATE_STATUS_OPTIONS, row.status)">
              {{ optionLabel(TEMPLATE_STATUS_OPTIONS, row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="updateTime" label="更新时间" width="160" show-overflow-tooltip />
        <el-table-column label="操作" width="184" fixed="right">
          <template #default="{ row }">
            <el-button v-if="can(PERM.edit)" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button
              v-if="can(PERM.edit) && row.status !== 'ACTIVE'"
              link
              type="success"
              @click="toggleStatus(row, 'ACTIVE')"
            >
              启用
            </el-button>
            <el-button
              v-if="can(PERM.edit) && row.status === 'ACTIVE'"
              link
              type="warning"
              @click="toggleStatus(row, 'INACTIVE')"
            >
              停用
            </el-button>
            <el-button
              v-if="can(PERM.edit) && row.status === 'DRAFT'"
              link
              type="danger"
              @click="removeRow(row)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          :current-page="query.pageNum"
          :page-size="query.pageSize"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          @current-change="changePage"
          @size-change="changeSize"
        />
      </div>
    </el-card>

    <el-drawer v-model="drawerVisible" :title="isEdit ? '编辑巡检标准' : '新增巡检标准'" size="880px" destroy-on-close>
      <div v-loading="drawerLoading" class="drawer-body">
        <el-form ref="formRef" :model="form" :rules="rules" label-width="96px" size="small">
          <el-row :gutter="12">
            <el-col :span="12">
              <el-form-item label="标准编码">
                <el-input :model-value="form.templateCode || '保存后自动生成'" disabled />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="巡检名称" prop="templateName">
                <el-input v-model="form.templateName" maxlength="128" placeholder="请输入巡检名称" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="对象类型" prop="objectType">
                <el-select v-model="form.objectType" placeholder="请选择对象类型" style="width: 100%">
                  <el-option v-for="opt in OBJECT_TYPE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="表单样式" prop="formStyle">
                <el-select v-model="form.formStyle" placeholder="请选择表单样式" style="width: 100%">
                  <el-option v-for="opt in FORM_STYLE_OPTIONS" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="巡检分类">
                <el-input v-model="form.categoryCode" maxlength="64" placeholder="可选" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="状态">
                <el-select v-model="form.status" placeholder="请选择状态" style="width: 100%">
                  <el-option v-for="opt in statusOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="备注">
                <el-input v-model="form.description" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="可选" />
              </el-form-item>
            </el-col>
          </el-row>
        </el-form>

        <div class="section-header">
          <div class="section-title">巡检项次（{{ formItems.length }}）</div>
          <el-button size="small" type="primary" plain @click="addItem">添加项次</el-button>
        </div>
        <el-empty v-if="formItems.length === 0" description="至少添加 1 个巡检项次" :image-size="60" />
        <div v-for="(item, index) in formItems" :key="item.key" class="item-card">
          <div class="item-card-head">
            <div class="item-index">项次 {{ Number(index) + 1 }}</div>
            <div class="item-head-actions">
              <el-button link size="small" :disabled="index === 0" @click="moveItem(index, -1)">上移</el-button>
              <el-button link size="small" :disabled="index === formItems.length - 1" @click="moveItem(index, 1)">下移</el-button>
              <el-button link type="danger" size="small" @click="removeItem(index)">移除</el-button>
            </div>
          </div>
          <el-row :gutter="12">
            <el-col :span="10">
              <div class="field">
                <label class="field-label">项次名称</label>
                <el-input v-model="item.itemName" size="small" maxlength="128" placeholder="请输入项次名称" />
              </div>
            </el-col>
            <el-col :span="7">
              <div class="field">
                <label class="field-label">类型</label>
                <el-select v-model="item.itemType" size="small" style="width: 100%" @change="onItemTypeChange(item)">
                  <el-option
                    v-for="opt in STANDARD_ITEM_TYPE_OPTIONS"
                    :key="opt.value"
                    :label="opt.label"
                    :value="opt.value"
                  />
                </el-select>
              </div>
            </el-col>
            <el-col :span="3">
              <div class="field">
                <label class="field-label">必填</label>
                <el-switch v-model="item.required" :active-value="1" :inactive-value="0" />
              </div>
            </el-col>
            <el-col :span="4">
              <div class="field">
                <label class="field-label">异常要求照片</label>
                <el-switch v-model="item.requirePhoto" :active-value="1" :inactive-value="0" />
              </div>
            </el-col>
          </el-row>

          <div class="item-config">
            <template v-if="item.itemType === 'TEXT'">
              <div class="config-field">
                <span class="config-label">最大长度</span>
                <el-input-number v-model="item.maxLength" size="small" :min="1" :max="2000" :controls="false" />
              </div>
            </template>
            <template v-else-if="item.itemType === 'REMARK'">
              <div class="config-field">
                <span class="config-label">最大长度</span>
                <el-input-number v-model="item.maxLength" size="small" :min="1" :max="5000" :controls="false" />
              </div>
            </template>
            <template v-else-if="item.itemType === 'NUMBER'">
              <div class="config-field">
                <span class="config-label">单位</span>
                <el-input v-model="item.unit" size="small" maxlength="32" placeholder="如 ℃、MPa" style="width: 120px" />
              </div>
              <div class="config-field">
                <span class="config-label">精度</span>
                <el-input-number v-model="item.precision" size="small" :min="0" :max="6" :controls="false" placeholder="0~6" />
              </div>
              <div class="config-field">
                <span class="config-label">最小值</span>
                <el-input v-model="item.minValue" size="small" placeholder="可选" style="width: 120px" />
              </div>
              <div class="config-field">
                <span class="config-label">最大值</span>
                <el-input v-model="item.maxValue" size="small" placeholder="可选" style="width: 120px" />
              </div>
            </template>
            <template v-else-if="item.itemType === 'BOOLEAN'">
              <div class="config-field">
                <span class="config-label">正常标签</span>
                <el-input v-model="item.trueLabel" size="small" maxlength="32" placeholder="正常" style="width: 140px" />
              </div>
              <div class="config-field">
                <span class="config-label">异常标签</span>
                <el-input v-model="item.falseLabel" size="small" maxlength="32" placeholder="异常" style="width: 140px" />
              </div>
            </template>
            <template v-else-if="item.itemType === 'IMAGE'">
              <div class="config-field">
                <span class="config-label">最大张数</span>
                <el-input-number v-model="item.maxCount" size="small" :min="1" :max="9" :controls="false" />
              </div>
            </template>
            <template v-else-if="item.itemType === 'DATETIME'">
              <span class="config-hint">日期时间选择，无额外配置</span>
            </template>
          </div>

          <div v-if="item.itemType === 'SELECT'" class="option-box">
            <div class="option-head">
              <span class="config-label">选项配置</span>
              <el-button link type="primary" size="small" @click="addOption(item)">添加选项</el-button>
            </div>
            <div v-if="item.options.length === 0" class="option-empty">至少添加 1 个选项</div>
            <div v-for="(opt, optIndex) in item.options" :key="opt.key" class="option-row">
              <el-input v-model="opt.optionLabel" size="small" maxlength="128" placeholder="选项名称" style="width: 200px" />
              <el-input v-model="opt.optionValue" size="small" maxlength="128" placeholder="选项值（默认同名称）" style="width: 180px" />
              <span class="option-flag">
                异常选项
                <el-switch v-model="opt.isAbnormal" :active-value="1" :inactive-value="0" size="small" />
              </span>
              <span class="option-flag">
                默认
                <el-switch v-model="opt.isDefault" :active-value="1" :inactive-value="0" size="small" />
              </span>
              <el-button link type="danger" size="small" :disabled="item.options.length <= 1" @click="removeOption(item, optIndex)">
                删除
              </el-button>
            </div>
          </div>
          <div class="item-summary">{{ itemTypeSummary(item) }}</div>
        </div>
      </div>
      <template #footer>
        <div class="drawer-footer">
          <BzButton @click="drawerVisible = false">取消</BzButton>
          <BzButton variant="primary" :loading="saving" @click="save">保存</BzButton>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped lang="scss">
@use '@/assets/styles/tokens.scss' as t;

.insp-page {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  flex-wrap: wrap;
}

.filters {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.pager {
  margin-top: 8px;
  display: flex;
  justify-content: flex-end;
}

.drawer-body {
  padding-right: 4px;
}

.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 4px 0 8px;
}

.section-title {
  font-size: t.$font-base;
  font-weight: 600;
  color: t.$heading;
}

.item-card {
  border: 1px solid t.$border-light;
  border-radius: t.$radius-card;
  background: t.$surface-2;
  padding: 10px 12px;
  margin-bottom: 10px;
}

.item-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.item-index {
  font-size: t.$font-sm;
  font-weight: 600;
  color: t.$text-2;
}

.item-head-actions {
  display: flex;
  align-items: center;
  gap: 4px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin-bottom: 8px;
}

.field-label {
  font-size: t.$font-xs;
  color: t.$text-3;
}

.item-config {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  padding: 8px 10px;
  border-radius: t.$radius;
  background: t.$surface;
  border: 1px solid t.$border-light;
}

.config-field {
  display: flex;
  align-items: center;
  gap: 6px;
}

.config-label {
  font-size: t.$font-sm;
  color: t.$text-2;
  white-space: nowrap;
}

.config-hint {
  font-size: t.$font-sm;
  color: t.$text-3;
}

.option-box {
  margin-top: 8px;
  padding: 8px 10px;
  border-radius: t.$radius;
  background: t.$surface;
  border: 1px solid t.$border-light;
}

.option-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.option-empty {
  font-size: t.$font-sm;
  color: t.$danger;
}

.option-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  margin-bottom: 6px;
}

.option-flag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: t.$font-sm;
  color: t.$text-2;
}

.item-summary {
  margin-top: 8px;
  font-size: t.$font-xs;
  color: t.$text-3;
}

.drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
