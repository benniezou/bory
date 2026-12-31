<script setup name="GadEamMaintStandard" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  createMaintStandard,
  getMaintStandard,
  listMaintStandards,
  replaceMaintStandardItems,
  updateMaintStandard
} from '@/api/eam/insp'
import {
  MAINT_TYPE_OPTIONS,
  OPERATION_TYPE_OPTIONS,
  optionLabel,
  type InspRow
} from '@/types/eam/insp'
import { checkPermi } from '@/utils/permission'
import {
  buildKvConfig,
  clearReactive,
  emptyKvState,
  emptyToNull,
  flagInt,
  nextLocalKey,
  passThroughJson,
  readKvState,
  safeNumber,
  type InspKvState,
  type RowCollectResult
} from '../../insp/config'
import { detailArray, detailRecord, notifyError } from '../../insp/shared'
import InspKvEditor from '../../insp/components/InspKvEditor.vue'
import InspLegacyNotice from '../../insp/components/InspLegacyNotice.vue'
import InspRemoteSelect from '../../insp/components/InspRemoteSelect.vue'

const PERM = {
  list: 'eam:maint:list',
  query: 'eam:maint:query',
  edit: 'eam:maint:edit'
} as const

const STANDARD_TEMPLATE_PARAMS = { businessDomain: 'EAM', itemUsage: 'MAINTENANCE' }
const STANDARD_ITEM_PARAMS = { businessDomain: 'EAM', itemUsage: 'MAINTENANCE' }
const OPERATION_TYPES = OPERATION_TYPE_OPTIONS.map((item) => String(item.value))

const loading = ref(false)
const rows = ref<InspRow[]>([])
const total = ref(0)
const query = reactive<Record<string, any>>({
  pageNum: 1,
  pageSize: 10,
  status: '',
  maintenanceType: '',
  keyword: ''
})

function can(code: string): boolean {
  return checkPermi([code])
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await listMaintStandards(query)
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
  query.status = ''
  query.maintenanceType = ''
  query.keyword = ''
  query.pageNum = 1
  void load()
}

const editVisible = ref(false)
const saving = ref(false)
const editId = ref('')
const originalStatus = ref('')
const form = reactive<Record<string, any>>({})
const standardItems = ref<InspRow[]>([])
const toolCfg = reactive<InspKvState>(emptyKvState())
const materialCfg = reactive<InspKvState>(emptyKvState())

const DEFAULTS = {
  standardCode: '',
  standardName: '',
  templateId: '',
  equipmentCategoryId: '',
  equipmentModel: '',
  maintenanceType: 'ROUTINE',
  estimatedMinutes: 60,
  safetyRequirement: '',
  toolRequirement: '',
  materialRequirement: '',
  status: 'DRAFT',
  effectiveFrom: '',
  effectiveTo: '',
  remark: ''
}

// 启用中的标准后端禁止替换项目；仅当原状态与目标状态都为 ACTIVE 时锁定项目
const itemsLocked = computed(
  () => !!editId.value && originalStatus.value === 'ACTIVE' && String(form.status || '').toUpperCase() === 'ACTIVE'
)

function hasRawOverride(value: unknown): boolean {
  if (value === null || value === undefined) return false
  if (typeof value === 'string') return value.trim() !== ''
  if (typeof value === 'object') return Object.keys(value as Record<string, unknown>).length > 0
  return true
}

function newStandardItemRow(raw: InspRow = {}, fallbackSort = 1): InspRow {
  const operationType = String(raw.operationType || 'CHECK').trim().toUpperCase()
  return {
    _key: nextLocalKey('sitem'),
    itemId: raw.itemId === null || raw.itemId === undefined ? '' : String(raw.itemId),
    operationType: OPERATION_TYPES.includes(operationType) ? operationType : 'CHECK',
    operationDescription: raw.operationDescription === null || raw.operationDescription === undefined
      ? ''
      : String(raw.operationDescription),
    acceptanceCriteria: raw.acceptanceCriteria === null || raw.acceptanceCriteria === undefined
      ? ''
      : String(raw.acceptanceCriteria),
    estimatedMinutes: raw.estimatedMinutes === null || raw.estimatedMinutes === undefined || raw.estimatedMinutes === ''
      ? 0
      : safeNumber(raw.estimatedMinutes, 0),
    isRequired: flagInt(raw.isRequired, 0),
    requirePhoto: flagInt(raw.requirePhoto, 0),
    safetyNotice: raw.safetyNotice === null || raw.safetyNotice === undefined ? '' : String(raw.safetyNotice),
    sortNo: raw.sortNo === null || raw.sortNo === undefined || raw.sortNo === ''
      ? fallbackSort
      : safeNumber(raw.sortNo, fallbackSort),
    itemOverride: raw.itemOverride ?? null
  }
}

function resetForm(): void {
  editId.value = ''
  originalStatus.value = ''
  clearReactive(form)
  Object.assign(form, { ...DEFAULTS })
  standardItems.value = []
  Object.assign(toolCfg, emptyKvState())
  Object.assign(materialCfg, emptyKvState())
}

async function openEdit(row?: InspRow): Promise<void> {
  resetForm()
  if (row?.id) {
    try {
      const detail = detailRecord(await getMaintStandard(row.id))
      const standard = detailRecord(detail.standard)
      Object.assign(form, standard)
      form.standardCode = standard.standardCode === null || standard.standardCode === undefined ? '' : String(standard.standardCode)
      form.standardName = standard.standardName === null || standard.standardName === undefined ? '' : String(standard.standardName)
      form.templateId = standard.templateId === null || standard.templateId === undefined ? '' : String(standard.templateId)
      form.equipmentCategoryId = standard.equipmentCategoryId === null || standard.equipmentCategoryId === undefined
        ? ''
        : String(standard.equipmentCategoryId)
      form.equipmentModel = standard.equipmentModel === null || standard.equipmentModel === undefined ? '' : String(standard.equipmentModel)
      form.maintenanceType = standard.maintenanceType ? String(standard.maintenanceType).toUpperCase() : 'ROUTINE'
      form.estimatedMinutes = standard.estimatedMinutes === null || standard.estimatedMinutes === undefined
        ? 60
        : safeNumber(standard.estimatedMinutes, 60)
      form.safetyRequirement = standard.safetyRequirement === null || standard.safetyRequirement === undefined
        ? ''
        : String(standard.safetyRequirement)
      form.status = standard.status ? String(standard.status).toUpperCase() : 'DRAFT'
      form.effectiveFrom = standard.effectiveFrom ? String(standard.effectiveFrom) : ''
      form.effectiveTo = standard.effectiveTo ? String(standard.effectiveTo) : ''
      form.remark = standard.remark === null || standard.remark === undefined ? '' : String(standard.remark)
      originalStatus.value = form.status
      editId.value = String(row.id)
      standardItems.value = detailArray(detail.items)
        .map((item, index) => newStandardItemRow(item, index + 1))
      Object.assign(toolCfg, readKvState(standard.toolRequirement))
      Object.assign(materialCfg, readKvState(standard.materialRequirement))
    } catch (error) {
      notifyError(error)
      return
    }
  }
  editVisible.value = true
}

function addStandardItem(): void {
  standardItems.value = [...standardItems.value, newStandardItemRow({}, standardItems.value.length + 1)]
}

function removeStandardItem(index: number): void {
  standardItems.value = standardItems.value.filter((_row: InspRow, idx: number) => idx !== index)
}

function collectStandardItems(): RowCollectResult {
  const seen = new Set<string>()
  const result: InspRow[] = []
  for (let index = 0; index < standardItems.value.length; index += 1) {
    const row = standardItems.value[index]
    const label = `第 ${index + 1} 个保养项目`
    const itemId = String(row.itemId ?? '').trim()
    if (!itemId) {
      return { ok: false, message: `${label}请选择共享检查项目`, rows: [] }
    }
    if (seen.has(itemId)) {
      return { ok: false, message: `保养项目重复`, rows: [] }
    }
    seen.add(itemId)
    const operationType = String(row.operationType || '').trim().toUpperCase()
    if (!OPERATION_TYPES.includes(operationType)) {
      return { ok: false, message: `${label}作业类型不合法`, rows: [] }
    }
    const operationDescription = String(row.operationDescription ?? '').trim()
    if (operationDescription.length > 2000) {
      return { ok: false, message: `${label}作业说明不能超过 2000 个字符`, rows: [] }
    }
    const acceptanceCriteria = String(row.acceptanceCriteria ?? '').trim()
    if (acceptanceCriteria.length > 1000) {
      return { ok: false, message: `${label}验收标准不能超过 1000 个字符`, rows: [] }
    }
    const safetyNotice = String(row.safetyNotice ?? '').trim()
    if (safetyNotice.length > 500) {
      return { ok: false, message: `${label}安全提示不能超过 500 个字符`, rows: [] }
    }
    const estimatedMinutes = safeNumber(row.estimatedMinutes, 0)
    if (!Number.isInteger(estimatedMinutes) || estimatedMinutes < 0) {
      return { ok: false, message: `${label}预计工时必须为非负整数`, rows: [] }
    }
    const sortNo = safeNumber(row.sortNo, index + 1)
    if (!Number.isInteger(sortNo)) {
      return { ok: false, message: `${label}排序号必须为整数`, rows: [] }
    }
    result.push({
      itemId,
      operationType,
      operationDescription: emptyToNull(operationDescription),
      acceptanceCriteria: emptyToNull(acceptanceCriteria),
      estimatedMinutes,
      isRequired: flagInt(row.isRequired, 0),
      requirePhoto: flagInt(row.requirePhoto, 0),
      safetyNotice: emptyToNull(safetyNotice),
      sortNo,
      itemOverride: passThroughJson(row.itemOverride)
    })
  }
  return { ok: true, message: '', rows: result }
}

function standardPayload(status: string, toolJson: string | null, materialJson: string | null): Record<string, any> {
  const equipmentCategoryId = String(form.equipmentCategoryId ?? '').trim()
  return {
    standardCode: String(form.standardCode ?? '').trim() || undefined,
    standardName: String(form.standardName ?? '').trim(),
    templateId: String(form.templateId ?? '').trim() || null,
    equipmentCategoryId: equipmentCategoryId || null,
    equipmentModel: emptyToNull(form.equipmentModel),
    maintenanceType: String(form.maintenanceType || 'ROUTINE').trim().toUpperCase(),
    estimatedMinutes: safeNumber(form.estimatedMinutes, 60),
    safetyRequirement: emptyToNull(form.safetyRequirement),
    toolRequirement: toolJson,
    materialRequirement: materialJson,
    status,
    effectiveFrom: emptyToNull(form.effectiveFrom),
    effectiveTo: emptyToNull(form.effectiveTo),
    remark: emptyToNull(form.remark)
  }
}

async function save(): Promise<void> {
  const standardName = String(form.standardName ?? '').trim()
  if (!standardName) {
    ElMessage.warning('请填写保养标准名称')
    return
  }
  if (standardName.length > 200) {
    ElMessage.warning('保养标准名称不能超过 200 个字符')
    return
  }
  const standardCode = String(form.standardCode ?? '').trim()
  if (standardCode.length > 64) {
    ElMessage.warning('保养标准编码不能超过 64 个字符')
    return
  }
  const equipmentModel = String(form.equipmentModel ?? '').trim()
  if (equipmentModel.length > 128) {
    ElMessage.warning('设备型号不能超过 128 个字符')
    return
  }
  const safetyRequirement = String(form.safetyRequirement ?? '').trim()
  if (safetyRequirement.length > 2000) {
    ElMessage.warning('安全要求不能超过 2000 个字符')
    return
  }
  const remark = String(form.remark ?? '').trim()
  if (remark.length > 500) {
    ElMessage.warning('备注不能超过 500 个字符')
    return
  }
  const equipmentCategoryId = String(form.equipmentCategoryId ?? '').trim()
  if (equipmentCategoryId && !/^\d+$/.test(equipmentCategoryId)) {
    ElMessage.warning('设备分类ID必须为数字')
    return
  }
  const estimatedMinutes = safeNumber(form.estimatedMinutes, 60)
  if (!Number.isInteger(estimatedMinutes) || estimatedMinutes < 0) {
    ElMessage.warning('预计工时必须为非负整数')
    return
  }
  const effectiveFrom = String(form.effectiveFrom ?? '').trim()
  const effectiveTo = String(form.effectiveTo ?? '').trim()
  if (effectiveFrom && effectiveTo && effectiveTo < effectiveFrom) {
    ElMessage.warning('失效日期不能早于生效日期')
    return
  }
  const toolBuild = buildKvConfig(toolCfg, '工具要求')
  if (!toolBuild.ok) {
    ElMessage.error(toolBuild.message)
    return
  }
  const materialBuild = buildKvConfig(materialCfg, '物料要求')
  if (!materialBuild.ok) {
    ElMessage.error(materialBuild.message)
    return
  }
  let itemPayloads: InspRow[] = []
  if (!itemsLocked.value) {
    const itemsResult = collectStandardItems()
    if (!itemsResult.ok) {
      ElMessage.error(itemsResult.message)
      return
    }
    itemPayloads = itemsResult.rows
  }
  const toolJson = toolBuild.json || null
  const materialJson = materialBuild.json || null
  const targetStatus = ['DRAFT', 'ACTIVE', 'INACTIVE'].includes(String(form.status || '').toUpperCase())
    ? String(form.status).toUpperCase()
    : 'DRAFT'
  const deferredActivation = targetStatus === 'ACTIVE' && originalStatus.value !== 'ACTIVE'
  const mainStatus = deferredActivation ? (originalStatus.value || 'DRAFT') : targetStatus

  saving.value = true
  try {
    let savedId = editId.value
    if (savedId) {
      await updateMaintStandard(savedId, standardPayload(mainStatus, toolJson, materialJson))
    } else {
      savedId = String(await createMaintStandard(standardPayload(mainStatus, toolJson, materialJson)))
    }
    if (!itemsLocked.value) {
      await replaceMaintStandardItems(savedId, itemPayloads)
    }
    if (deferredActivation) {
      await updateMaintStandard(savedId, standardPayload('ACTIVE', toolJson, materialJson))
    }
    ElMessage.success('保存成功')
    editVisible.value = false
    await load()
  } catch (error) {
    notifyError(error)
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="app-container">
    <el-form :inline="true" class="query-form">
      <el-form-item label="状态">
        <el-select v-model="query.status" clearable placeholder="全部" style="width: 130px">
          <el-option label="草稿" value="DRAFT" />
          <el-option label="启用" value="ACTIVE" />
          <el-option label="停用" value="INACTIVE" />
        </el-select>
      </el-form-item>
      <el-form-item label="保养类型">
        <el-select v-model="query.maintenanceType" clearable placeholder="全部" style="width: 140px">
          <el-option v-for="o in MAINT_TYPE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" clearable placeholder="编码/名称" style="width: 180px" @keyup.enter="search" />
      </el-form-item>
      <el-form-item>
        <BzButton variant="primary" @click="search">查询</BzButton>
        <BzButton @click="resetQuery">重置</BzButton>
        <el-button v-if="can(PERM.edit)" type="success" @click="openEdit()">新增保养标准</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="standardCode" label="标准编码" width="170" />
      <el-table-column prop="standardName" label="标准名称" min-width="170" />
      <el-table-column label="保养类型" width="120">
        <template #default="{ row }">{{ optionLabel(MAINT_TYPE_OPTIONS, row.maintenanceType) }}</template>
      </el-table-column>
      <el-table-column prop="equipmentModel" label="设备型号" width="120" />
      <el-table-column prop="standardVersion" label="版本" width="70" />
      <el-table-column prop="estimatedMinutes" label="预计工时(分)" width="110" />
      <el-table-column prop="templateId" label="共享模板ID" width="180" />
      <el-table-column prop="status" label="状态" width="90" />
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button v-if="can(PERM.edit)" link type="primary" @click="openEdit(row)">编辑</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      class="pager"
      v-model:current-page="query.pageNum"
      v-model:page-size="query.pageSize"
      :total="total"
      layout="total, sizes, prev, pager, next"
      @current-change="load"
      @size-change="search"
    />

    <el-dialog v-model="editVisible" :title="editId ? '编辑保养标准' : '新增保养标准'" width="1120px" top="5vh">
      <el-alert
        v-if="itemsLocked"
        class="cfg-alert"
        type="warning"
        :closable="false"
        show-icon
        title="启用中的保养标准不可修改保养项目，如需调整请先将状态改为草稿或停用"
      />
      <el-form label-width="130px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="标准编码">
              <el-input v-model="form.standardCode" :disabled="!!editId" placeholder="留空自动生成" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="标准名称" required>
              <el-input v-model="form.standardName" placeholder="请输入保养标准名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="共享检查模板">
              <InspRemoteSelect
                v-model="form.templateId"
                kind="TEMPLATE"
                :params="STANDARD_TEMPLATE_PARAMS"
                :clearable="!editId"
                placeholder="可选，仅显示 EAM/MAINTENANCE 模板"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="设备分类ID">
              <el-input v-model="form.equipmentCategoryId" placeholder="可选，数字ID" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="设备型号">
              <el-input v-model="form.equipmentModel" placeholder="可选" clearable />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="保养类型">
              <el-select v-model="form.maintenanceType" style="width: 100%">
                <el-option v-for="o in MAINT_TYPE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="预计工时(分)">
              <el-input-number v-model="form.estimatedMinutes" :min="0" :precision="0" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-select v-model="form.status" style="width: 100%">
                <el-option label="草稿" value="DRAFT" />
                <el-option label="启用" value="ACTIVE" />
                <el-option label="停用" value="INACTIVE" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="生效日期">
              <el-date-picker v-model="form.effectiveFrom" type="date" value-format="YYYY-MM-DD" style="width: 100%" placeholder="可选" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="失效日期">
              <el-date-picker v-model="form.effectiveTo" type="date" value-format="YYYY-MM-DD" style="width: 100%" placeholder="可选" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="安全要求">
              <el-input v-model="form.safetyRequirement" type="textarea" :rows="2" placeholder="可选" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="工具要求">
              <div class="kv-field">
                <InspLegacyNotice v-if="toolCfg.legacyRaw" :raw="toolCfg.legacyRaw" @clear="toolCfg.legacyRaw = ''" />
                <InspKvEditor
                  v-model="toolCfg.rows"
                  key-placeholder="工具名称/参数"
                  value-placeholder="要求值"
                  add-label="添加工具要求"
                />
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="物料要求">
              <div class="kv-field">
                <InspLegacyNotice v-if="materialCfg.legacyRaw" :raw="materialCfg.legacyRaw" @clear="materialCfg.legacyRaw = ''" />
                <InspKvEditor
                  v-model="materialCfg.rows"
                  key-placeholder="物料名称/参数"
                  value-placeholder="要求值"
                  add-label="添加物料要求"
                />
              </div>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="可选" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div class="cfg-area" :class="{ 'cfg-locked': itemsLocked }" :inert="itemsLocked || undefined">
        <div class="cfg-section-header">
          <span class="cfg-section-title">保养项目</span>
          <el-button type="primary" link @click="addStandardItem">+ 添加保养项目</el-button>
        </div>
        <div v-if="standardItems.length === 0" class="cfg-empty">暂无保养项目，点击“添加保养项目”配置作业内容</div>
        <div v-for="(item, itemIndex) in standardItems" :key="item._key" class="cfg-card">
          <div class="cfg-card-header">
            <span>保养项目 #{{ Number(itemIndex) + 1 }}</span>
            <el-button type="danger" link @click="removeStandardItem(Number(itemIndex))">删除项目</el-button>
          </div>
          <el-form label-width="92px" size="small">
            <el-row :gutter="8">
              <el-col :span="12">
                <el-form-item label="共享项目" required>
                  <InspRemoteSelect
                    v-model="item.itemId"
                    kind="ITEM"
                    :params="STANDARD_ITEM_PARAMS"
                    placeholder="请选择 EAM/MAINTENANCE 检查项目"
                  />
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="作业类型" required>
                  <el-select v-model="item.operationType" style="width: 100%">
                    <el-option v-for="o in OPERATION_TYPE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="3">
                <el-form-item label="必做">
                  <el-select v-model="item.isRequired" style="width: 100%">
                    <el-option label="否" :value="0" />
                    <el-option label="是" :value="1" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="3">
                <el-form-item label="需照片">
                  <el-select v-model="item.requirePhoto" style="width: 100%">
                    <el-option label="否" :value="0" />
                    <el-option label="是" :value="1" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="作业说明">
                  <el-input v-model="item.operationDescription" type="textarea" :rows="2" placeholder="可选" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="验收标准">
                  <el-input v-model="item.acceptanceCriteria" type="textarea" :rows="2" placeholder="可选" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="安全提示">
                  <el-input v-model="item.safetyNotice" placeholder="可选" clearable />
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="预计工时(分)">
                  <el-input-number v-model="item.estimatedMinutes" :min="0" :precision="0" controls-position="right" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="6">
                <el-form-item label="排序">
                  <el-input-number v-model="item.sortNo" :precision="0" controls-position="right" style="width: 100%" />
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>
          <div v-if="hasRawOverride(item.itemOverride)" class="cfg-hint">该项目包含扩展配置，保存时原样保留。</div>
        </div>
      </div>

      <template #footer>
        <BzButton @click="editVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="saving" @click="save">保存</BzButton>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.query-form { margin-bottom: 8px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.cfg-alert { margin-bottom: 12px; }
.cfg-area { margin-top: 4px; }
.cfg-area.cfg-locked { opacity: .65; pointer-events: none; }
.cfg-section-header { display: flex; align-items: center; justify-content: space-between; margin: 12px 0 8px; }
.cfg-section-title { font-size: 14px; font-weight: 600; color: var(--el-text-color-primary); }
.cfg-card { border: 1px solid var(--el-border-color-lighter); border-radius: 6px; padding: 12px; margin-bottom: 10px; background: #fafafa; }
.cfg-card-header { display: flex; align-items: center; justify-content: space-between; margin-bottom: 8px; font-size: 13px; font-weight: 600; color: var(--el-text-color-regular); }
.cfg-empty { color: var(--el-text-color-secondary); font-size: 12px; padding: 4px 0; }
.cfg-hint { color: var(--el-text-color-secondary); font-size: 12px; margin-top: 4px; }
.kv-field { width: 100%; }
</style>
