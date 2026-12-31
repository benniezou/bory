<script setup lang="ts" name="PmcMps">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * PMC 主生产计划（MPS）页
 *
 * 一条主线：建计划（定展望期与期间粒度）→ 净需求运算 → 调行计划量 → 审核 → 下达 → 关闭；
 * 未进入排程/建单的计划可在 DRAFT/APPROVED/RELEASED 取消，草稿期支持拆分/合并重组。
 * - 运算覆盖 DRAFT 计划的全部行，可重复执行（重算幂等）；审核后禁止再运算，改动走计划变更
 * - 明细行抽屉展示期间桶（毛需求/可用供应/净需求为运算时点快照，6 位小数展示），
 *   仅 DRAFT 行可改计划数量与备注；pegging 列回显本行挂钩的需求单号
 * - 审核前拉取明细行：存在净需求>0 的行时给二次确认，全部行计划量为 0 时提示将被后端拒绝
 */
import { ElMessageBox } from 'element-plus'
import type { AjaxResult } from '@/types/api/common'
import type { MpsCalcResult, MpsLine, MpsPlan } from '@/types/api/pmc/plan/mps'
import {
  addMpsPlan,
  approveMpsPlan,
  calcMpsPlan,
  cancelMpsPlan,
  closeMpsPlan,
  delMpsPlan,
  getMpsPlan,
  listMpsLines,
  listMpsPlan,
  mergeMpsPlan,
  releaseMpsPlan,
  splitMpsPlan,
  updateMpsLine,
  updateMpsPlan,
} from '@/api/pmc/plan/mps'

const { proxy } = getCurrentInstance()
const { erp_pmc_mps_period_type, erp_pmc_mps_plan_status, erp_pmc_mps_line_status } = useDict(
  'erp_pmc_mps_period_type',
  'erp_pmc_mps_plan_status',
  'erp_pmc_mps_line_status'
)

const loading = ref(false)
const showSearch = ref(true)
const list = ref<MpsPlan[]>([])
const total = ref(0)
const ids = ref<string[]>([])
const multiple = ref(true)

const queryParams = reactive<Record<string, any>>({
  pageNum: 1,
  pageSize: 10,
  planNo: undefined,
  planName: undefined,
  status: undefined,
})

/** 数量展示：6 位小数 */
function fmt6(v?: number): string {
  return v == null ? '-' : Number(v).toFixed(6)
}

function getList() {
  loading.value = true
  listMpsPlan(queryParams)
    .then((res) => {
      list.value = (res.rows ?? []) as unknown as MpsPlan[]
      total.value = res.total ?? 0
    })
    .finally(() => {
      loading.value = false
    })
}

function handleQuery() {
  queryParams.pageNum = 1
  getList()
}

function resetQuery() {
  proxy?.$refs['mpsQueryRef']?.resetFields()
  handleQuery()
}

function handleSelectionChange(selection: MpsPlan[]) {
  ids.value = selection.map((item) => item.id!)
  multiple.value = !selection.length
}

/** 新建/编辑对话框：展望期用 daterange 一次选，天然保证 start<=end，提交前再兜底校验 */
const formVisible = ref(false)
const formTitle = ref('新建 MPS 计划')
const submitting = ref(false)
const form = reactive<MpsPlan>({})
const horizonRange = ref<string[]>([])

const formRules = {
  planName: [{ required: true, message: '计划名称不能为空', trigger: 'blur' }],
  periodType: [{ required: true, message: '请选择期间类型', trigger: 'change' }],
}

function resetFormData() {
  form.id = undefined
  form.planNo = undefined
  form.planName = undefined
  form.periodType = undefined
  form.horizonStart = undefined
  form.horizonEnd = undefined
  form.status = undefined
  form.remark = undefined
  horizonRange.value = []
}

function handleAdd() {
  resetFormData()
  formTitle.value = '新建 MPS 计划'
  formVisible.value = true
}

function handleUpdate(row: MpsPlan) {
  resetFormData()
  formTitle.value = '修改 MPS 计划'
  formVisible.value = true
  getMpsPlan(row.id!).then((res) => {
    const data = (res.data || {}) as MpsPlan
    Object.assign(form, {
      id: data.id,
      planNo: data.planNo,
      planName: data.planName,
      periodType: data.periodType,
      horizonStart: data.horizonStart,
      horizonEnd: data.horizonEnd,
      status: data.status,
      remark: data.remark,
    })
    horizonRange.value = data.horizonStart && data.horizonEnd ? [data.horizonStart, data.horizonEnd] : []
  })
}

function submitForm() {
  proxy?.$refs['mpsFormRef']?.validate?.((valid: boolean) => {
    if (!valid) return
    const [horizonStart, horizonEnd] = horizonRange.value || []
    if (!horizonStart || !horizonEnd) {
      proxy?.$modal.msgError('请选择展望期起止日期')
      return
    }
    if (horizonEnd < horizonStart) {
      proxy?.$modal.msgError('展望期结束日期不能早于开始日期')
      return
    }
    submitting.value = true
    const payload: MpsPlan = {
      id: form.id,
      planName: form.planName,
      periodType: form.periodType,
      horizonStart,
      horizonEnd,
      remark: form.remark,
    }
    const req = payload.id ? updateMpsPlan(payload) : addMpsPlan(payload)
    req
      .then(() => {
        proxy?.$modal.msgSuccess(payload.id ? '保存成功' : '新建成功')
        if (payload.id) notifyRecalc()
        formVisible.value = false
        getList()
      })
      .finally(() => {
        submitting.value = false
      })
  })
}

/** 改了期间口径必须重算，否则行数据的期间边界与计划头不一致 */
function notifyRecalc() {
  proxy?.$modal.msgWarning('期间口径已变更，请重新执行净需求运算')
}

/** 净需求运算：行级 loading，完成后弹出统计并刷新列表（抽屉打开时同步刷新行） */
const calcId = ref<string>()
const calcResult = ref<MpsCalcResult | null>(null)
const calcResultVisible = ref(false)

function handleCalc(row: MpsPlan) {
  proxy?.$modal
    .confirm(
      `是否对计划「${row.planNo}」执行净需求运算？将按期间切桶汇总需求池毛需求并扣减可用供应，覆盖该计划全部 DRAFT 行（可重复执行）。`
    )
    .then(() => {
      calcId.value = row.id
      return calcMpsPlan(row.id!)
    })
    .then((res: AjaxResult<MpsCalcResult>) => {
      calcResult.value = res.data || null
      calcResultVisible.value = true
      proxy?.$modal.msgSuccess('净需求运算完成')
      getList()
      if (drawerVisible.value && drawerPlan.value?.id === row.id) {
        loadLines(row.id!)
      }
    })
    .finally(() => {
      calcId.value = undefined
    })
    .catch(() => {})
}

/** 明细行抽屉 */
const drawerVisible = ref(false)
const drawerLoading = ref(false)
const drawerPlan = ref<MpsPlan | null>(null)
const lines = ref<MpsLine[]>([])

function openLines(row: MpsPlan) {
  drawerPlan.value = row
  drawerVisible.value = true
  loadLines(row.id!)
}

function loadLines(planId: string) {
  drawerLoading.value = true
  listMpsLines(planId)
    .then((res) => {
      lines.value = res.data || []
    })
    .finally(() => {
      drawerLoading.value = false
    })
}

/** 行内改 planQty/remark：仅 DRAFT 行，保存后回读 */
const savingLineId = ref<string>()

function lineEditable(row: MpsLine): boolean {
  return row.lineStatus === 'DRAFT'
}

function saveLine(row: MpsLine) {
  if (row.planQty != null && Number(row.planQty) < 0) {
    proxy?.$modal.msgError('计划数量不能为负')
    return
  }
  savingLineId.value = row.id
  updateMpsLine({ id: row.id!, planQty: row.planQty, remark: row.remark })
    .then(() => {
      proxy?.$modal.msgSuccess('保存成功')
      if (drawerPlan.value?.id) loadLines(drawerPlan.value.id)
    })
    .finally(() => {
      savingLineId.value = undefined
    })
}

/** 审核：先取行统计净需求>0 的行数做二次确认；取行失败（无查询权限）时降级为基础确认 */
function handleApprove(row: MpsPlan) {
  listMpsLines(row.id!)
    .then((res) => {
      const rows = res.data || []
      const netPositive = rows.filter((l) => Number(l.netQty ?? 0) > 0).length
      const planPositive = rows.filter((l) => Number(l.planQty ?? 0) > 0).length
      if (rows.length > 0 && planPositive === 0) {
        proxy?.$modal.msgWarning('所有明细行的计划数量均为 0，后端将拒绝审核，请先调整计划数量或执行运算')
        return Promise.reject()
      }
      const extra = netPositive > 0 ? `该计划存在 ${netPositive} 条净需求大于 0 的明细行。` : ''
      return proxy?.$modal.confirm(
        `${extra}审核后计划与全部明细行转为 APPROVED，不可再运算，改动须走计划变更单，并将作为下游排程输入。是否确认审核「${row.planNo}」？`
      )
    })
    .then(() => approveMpsPlan(row.id!))
    .then(() => {
      proxy?.$modal.msgSuccess('审核成功')
      getList()
      if (drawerVisible.value && drawerPlan.value?.id === row.id) {
        loadLines(row.id!)
      }
    })
    .catch(() => {})
}

/** 生命周期/重组动作后刷新列表；抽屉正打开同一计划时同步刷新行（取消/关闭会改行状态） */
function refreshAfterAction(planId: string) {
  getList()
  if (drawerVisible.value && drawerPlan.value?.id === planId) {
    loadLines(planId)
  }
}

/** 取消入口：DRAFT/APPROVED/RELEASED 可取消（已排程/已建单行由后端拒绝） */
function canCancel(row: MpsPlan): boolean {
  return row.status === 'DRAFT' || row.status === 'APPROVED' || row.status === 'RELEASED'
}

/** 下达：APPROVED → RELEASED，明细行状态不动，作为下游排程输入 */
const releaseId = ref<string>()

function handleRelease(row: MpsPlan) {
  proxy?.$modal
    .confirm(
      `是否下达计划「${row.planNo}」？下达后计划进入执行期（APPROVED → RELEASED），明细行状态不变并作为下游排程输入，且不可撤回草稿。`
    )
    .then(() => {
      releaseId.value = row.id
      return releaseMpsPlan(row.id!)
    })
    .then(() => {
      proxy?.$modal.msgSuccess('下达成功')
      refreshAfterAction(row.id!)
    })
    .catch(() => {})
    .finally(() => {
      releaseId.value = undefined
    })
}

/** 关闭：RELEASED → CLOSED；后端校验无未建单行、无未建单排程任务，零量残留行随行关闭 */
const closeId = ref<string>()

function handleClose(row: MpsPlan) {
  proxy?.$modal
    .confirm(
      `是否关闭计划「${row.planNo}」？关闭后计划终结（RELEASED → CLOSED），要求不存在未建单行与未建单排程任务，否则会被后端拒绝。`
    )
    .then(() => {
      closeId.value = row.id
      return closeMpsPlan(row.id!)
    })
    .then(() => {
      proxy?.$modal.msgSuccess('关闭成功')
      refreshAfterAction(row.id!)
    })
    .catch(() => {})
    .finally(() => {
      closeId.value = undefined
    })
}

/** 取消：DRAFT/APPROVED/RELEASED → CANCELLED，释放 pegging 并回落需求行状态；原因选填（≤255） */
const cancelId = ref<string>()

function handleCancel(row: MpsPlan) {
  ElMessageBox.prompt(
    `是否取消计划「${row.planNo}」？取消后计划不可恢复，将释放 pegging 并把需求行覆盖状态回落；存在已排程/已建单行时会被拒绝。`,
    '取消 MPS 计划',
    {
      confirmButtonText: '确认取消',
      cancelButtonText: '再想想',
      type: 'warning',
      inputType: 'textarea',
      inputPlaceholder: '取消原因（选填，最多 255 字）',
      inputValidator: (value: string) => !value || value.trim().length <= 255 || '取消原因不能超过 255 个字符',
    }
  )
    .then(({ value }: { value: string }) => {
      cancelId.value = row.id
      return cancelMpsPlan(row.id!, value?.trim() || undefined)
    })
    .then(() => {
      proxy?.$modal.msgSuccess('已取消')
      refreshAfterAction(row.id!)
    })
    .catch(() => {})
    .finally(() => {
      cancelId.value = undefined
    })
}

/** 拆分：仅 DRAFT 计划，把所选草稿行迁入新发号的 DRAFT 计划（期间口径沿用源计划） */
const splitVisible = ref(false)
const splitLoading = ref(false)
const splitSubmitting = ref(false)
const splitPlan = ref<MpsPlan | null>(null)
const splitLines = ref<MpsLine[]>([])
const splitSelectedIds = ref<string[]>([])
const splitForm = reactive({ planName: '', remark: '' })

function splitSelectable(row: MpsLine): boolean {
  return row.lineStatus === 'DRAFT'
}

function openSplit(row: MpsPlan) {
  splitPlan.value = row
  splitLines.value = []
  splitSelectedIds.value = []
  splitForm.planName = ''
  splitForm.remark = ''
  splitVisible.value = true
  splitLoading.value = true
  listMpsLines(row.id!)
    .then((res) => {
      splitLines.value = res.data || []
    })
    .catch(() => {
      splitLines.value = []
    })
    .finally(() => {
      splitLoading.value = false
    })
}

function handleSplitSelectionChange(selection: MpsLine[]) {
  splitSelectedIds.value = selection.map((item) => item.id!).filter(Boolean)
}

function submitSplit() {
  const plan = splitPlan.value
  if (!plan?.id) return
  if (!splitSelectedIds.value.length) {
    proxy?.$modal.msgWarning('请先勾选要拆分的草稿明细行')
    return
  }
  const planName = splitForm.planName.trim()
  if (planName.length > 128) {
    proxy?.$modal.msgError('计划名称不能超过 128 个字符')
    return
  }
  splitSubmitting.value = true
  splitMpsPlan(plan.id, {
    lineIds: splitSelectedIds.value,
    planName: planName || undefined,
    remark: splitForm.remark.trim() || undefined,
  })
    .then((res) => {
      const created = res.data
      proxy?.$modal.msgSuccess(created?.planNo ? `拆分成功，已生成新计划 ${created.planNo}` : '拆分成功')
      splitVisible.value = false
      refreshAfterAction(plan.id!)
    })
    .catch(() => {})
    .finally(() => {
      splitSubmitting.value = false
    })
}

/** 合并：仅 DRAFT 计划之间，把来源计划的草稿行并入目标计划（来源迁空后逻辑删除） */
const mergeVisible = ref(false)
const mergeSubmitting = ref(false)
const mergeOptionsLoading = ref(false)
const mergeTarget = ref<MpsPlan | null>(null)
const mergeOptions = ref<MpsPlan[]>([])
const mergeForm = reactive<{ sourcePlanIds: string[] }>({ sourcePlanIds: [] })

/** 合并要求来源与目标期间类型/展望期完全一致（与后端校验同口径，提前过滤选项） */
function samePeriodScope(a?: MpsPlan | null, b?: MpsPlan | null): boolean {
  return (
    !!a &&
    !!b &&
    a.periodType === b.periodType &&
    a.horizonStart === b.horizonStart &&
    a.horizonEnd === b.horizonEnd
  )
}

function openMerge(row: MpsPlan) {
  mergeTarget.value = row
  mergeOptions.value = []
  mergeForm.sourcePlanIds = []
  mergeVisible.value = true
  searchMergeSources('')
}

/**
 * 远程搜索同口径草稿计划：计划号/名称任一模糊匹配，排除目标自身；
 * 已选项保留在选项中，避免换搜索词后标签退化成 ID
 */
function searchMergeSources(keyword: string) {
  const target = mergeTarget.value
  if (!target?.id) return
  const kw = (keyword || '').trim()
  const query = { pageNum: 1, pageSize: 20, status: 'DRAFT' }
  const reqs = kw
    ? [listMpsPlan({ ...query, planNo: kw }), listMpsPlan({ ...query, planName: kw })]
    : [listMpsPlan(query)]
  mergeOptionsLoading.value = true
  Promise.all(reqs)
    .then((results) => {
      const byId = new Map<string, MpsPlan>()
      mergeOptions.value.forEach((item: MpsPlan) => {
        if (item.id && mergeForm.sourcePlanIds.includes(item.id)) byId.set(item.id, item)
      })
      results.forEach((res) => {
        const rows = (res.rows ?? []) as unknown as MpsPlan[]
        rows.forEach((item) => {
          if (!item.id || item.id === target.id || byId.has(item.id)) return
          if (!samePeriodScope(item, target)) return
          byId.set(item.id, item)
        })
      })
      mergeOptions.value = Array.from(byId.values())
    })
    .catch(() => {
      mergeOptions.value = mergeOptions.value.filter((item: MpsPlan) => item.id && mergeForm.sourcePlanIds.includes(item.id))
    })
    .finally(() => {
      mergeOptionsLoading.value = false
    })
}

function submitMerge() {
  const target = mergeTarget.value
  if (!target?.id) return
  if (!mergeForm.sourcePlanIds.length) {
    proxy?.$modal.msgWarning('请选择要合并进来的来源计划')
    return
  }
  proxy?.$modal
    .confirm(
      `是否将选中的 ${mergeForm.sourcePlanIds.length} 个来源计划合并到「${target.planNo}」？来源计划全部草稿行将迁入目标计划（行号续排），来源计划迁空后将被删除且不可恢复。`
    )
    .then(() => {
      mergeSubmitting.value = true
      return mergeMpsPlan(target.id!, { sourcePlanIds: mergeForm.sourcePlanIds })
    })
    .then(() => {
      proxy?.$modal.msgSuccess('合并成功')
      mergeVisible.value = false
      refreshAfterAction(target.id!)
    })
    .catch(() => {})
    .finally(() => {
      mergeSubmitting.value = false
    })
}

function handleDelete(row?: MpsPlan) {
  const targetIds = row?.id ? [row.id] : ids.value
  if (!targetIds.length) {
    proxy?.$modal.msgWarning('请先选择要删除的计划')
    return
  }
  proxy?.$modal
    .confirm(`是否确认删除选中的 ${targetIds.length} 条 MPS 计划？仅草稿且无已排程/已建单行可删除，将连带清理明细行与 pegging 关系。`)
    .then(() => delMpsPlan(targetIds))
    .then(() => {
      proxy?.$modal.msgSuccess('删除成功')
      getList()
    })
    .catch(() => {})
}

/** 展望期展示 */
function formatHorizon(row: MpsPlan): string {
  if (!row.horizonStart && !row.horizonEnd) return '-'
  return `${row.horizonStart || '…'} ~ ${row.horizonEnd || '…'}`
}

getList()
</script>

<template>
  <div class="app-container">
    <!-- 查询区 -->
    <el-form :model="queryParams" ref="mpsQueryRef" :inline="true" v-show="showSearch" label-width="70px">
      <el-form-item label="计划号" prop="planNo">
        <el-input v-model="queryParams.planNo" placeholder="请输入计划号" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="计划名称" prop="planName">
        <el-input v-model="queryParams.planName" placeholder="请输入计划名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="全部状态" clearable style="width: 130px">
          <el-option v-for="item in erp_pmc_mps_plan_status" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 工具栏 -->
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['pmc:mps:add']">新建计划</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete()" v-hasPermi="['pmc:mps:remove']">删除</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <!-- 计划列表 -->
    <el-table v-loading="loading" :data="list" border @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="50" align="center" />
      <el-table-column label="计划号" prop="planNo" width="160">
        <template #default="scope">
          <el-button link type="primary" @click="openLines(scope.row)" v-hasPermi="['pmc:mps:query']">{{ scope.row.planNo }}</el-button>
        </template>
      </el-table-column>
      <el-table-column label="计划名称" prop="planName" min-width="180" show-overflow-tooltip />
      <el-table-column label="期间类型" width="100" align="center">
        <template #default="scope">
          <dict-tag :options="erp_pmc_mps_period_type" :value="scope.row.periodType" />
        </template>
      </el-table-column>
      <el-table-column label="展望期" width="200" align="center">
        <template #default="scope">{{ formatHorizon(scope.row) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100" align="center">
        <template #default="scope">
          <dict-tag :options="erp_pmc_mps_plan_status" :value="scope.row.status" />
        </template>
      </el-table-column>
      <el-table-column label="行数" prop="lineCount" width="70" align="center" />
      <el-table-column label="期间数" prop="periodCount" width="80" align="center" />
      <el-table-column label="净需求合计" width="130" align="right">
        <template #default="scope">{{ fmt6(scope.row.netQtyTotal) }}</template>
      </el-table-column>
      <el-table-column label="计划量合计" width="130" align="right">
        <template #default="scope">{{ fmt6(scope.row.planQtyTotal) }}</template>
      </el-table-column>
      <el-table-column label="审核人" prop="approvedBy" width="100" align="center">
        <template #default="scope">{{ scope.row.approvedBy || '-' }}</template>
      </el-table-column>
      <el-table-column label="审核时间" prop="approvedTime" width="160" align="center">
        <template #default="scope">{{ scope.row.approvedTime || '-' }}</template>
      </el-table-column>
      <el-table-column label="备注" prop="remark" min-width="140" show-overflow-tooltip />
      <el-table-column label="操作" align="center" width="560" fixed="right" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button
            link
            type="success"
            icon="Odometer"
            :loading="calcId === scope.row.id"
            :disabled="scope.row.status !== 'DRAFT' || !!calcId"
            @click="handleCalc(scope.row)"
            v-hasPermi="['pmc:mps:calc']"
          >
            运算
          </el-button>
          <el-button link type="primary" icon="List" @click="openLines(scope.row)" v-hasPermi="['pmc:mps:query']">明细</el-button>
          <el-button
            link
            type="primary"
            icon="Edit"
            :disabled="scope.row.status !== 'DRAFT'"
            @click="handleUpdate(scope.row)"
            v-hasPermi="['pmc:mps:edit']"
          >
            编辑
          </el-button>
          <el-button
            link
            type="warning"
            icon="Stamp"
            :disabled="scope.row.status !== 'DRAFT'"
            @click="handleApprove(scope.row)"
            v-hasPermi="['pmc:mps:approve']"
          >
            审核
          </el-button>
          <el-button
            v-if="scope.row.status === 'APPROVED'"
            link
            type="primary"
            icon="Promotion"
            :loading="releaseId === scope.row.id"
            @click="handleRelease(scope.row)"
            v-hasPermi="['pmc:mps:release']"
          >
            下达
          </el-button>
          <el-button
            v-if="scope.row.status === 'RELEASED'"
            link
            type="info"
            icon="Finished"
            :loading="closeId === scope.row.id"
            @click="handleClose(scope.row)"
            v-hasPermi="['pmc:mps:close']"
          >
            关闭
          </el-button>
          <el-button
            v-if="canCancel(scope.row)"
            link
            type="danger"
            icon="CircleClose"
            :loading="cancelId === scope.row.id"
            @click="handleCancel(scope.row)"
            v-hasPermi="['pmc:mps:cancel']"
          >
            取消
          </el-button>
          <el-button
            v-if="scope.row.status === 'DRAFT'"
            link
            type="warning"
            icon="Scissor"
            @click="openSplit(scope.row)"
            v-hasPermi="['pmc:mps:split']"
          >
            拆分
          </el-button>
          <el-button
            v-if="scope.row.status === 'DRAFT'"
            link
            type="warning"
            icon="Connection"
            @click="openMerge(scope.row)"
            v-hasPermi="['pmc:mps:merge']"
          >
            合并
          </el-button>
          <el-button link type="danger" icon="Delete" :disabled="scope.row.status !== 'DRAFT'" @click="handleDelete(scope.row)" v-hasPermi="['pmc:mps:remove']">
            删除
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />

    <!-- 新建/编辑对话框 -->
    <el-dialog :title="formTitle" v-model="formVisible" width="620px" append-to-body destroy-on-close>
      <el-form :model="form" ref="mpsFormRef" :rules="formRules" label-width="100px">
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="计划号">
              <el-input :model-value="form.planNo || '保存后自动生成'" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <dict-tag v-if="form.status" :options="erp_pmc_mps_plan_status" :value="form.status" />
              <span v-else>DRAFT（新建默认）</span>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="计划名称" prop="planName">
              <el-input v-model="form.planName" placeholder="例如：2026 年 12 月主生产计划" maxlength="128" show-word-limit />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="期间类型" prop="periodType">
              <el-select v-model="form.periodType" placeholder="请选择" style="width: 100%">
                <el-option v-for="item in erp_pmc_mps_period_type" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="展望期" prop="horizon">
              <el-date-picker
                v-model="horizonRange"
                type="daterange"
                value-format="YYYY-MM-DD"
                range-separator="至"
                start-placeholder="开始日期"
                end-placeholder="结束日期"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remark">
              <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="选填" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <BzButton @click="formVisible = false">取 消</BzButton>
        <BzButton variant="primary" :loading="submitting" @click="submitForm">确 定</BzButton>
      </template>
    </el-dialog>

    <!-- 运算结果统计 -->
    <el-dialog title="净需求运算结果" v-model="calcResultVisible" width="560px" append-to-body>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="计划号">{{ calcResult?.planNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="物料数">{{ calcResult?.materialCount ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="生成行数">{{ calcResult?.lineCount ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="期间数">{{ calcResult?.periodCount ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="毛需求合计">{{ fmt6(calcResult?.grossDemandQtyTotal) }}</el-descriptions-item>
        <el-descriptions-item label="可用供应合计">{{ fmt6(calcResult?.supplyQtyTotal) }}</el-descriptions-item>
        <el-descriptions-item label="净需求合计">{{ fmt6(calcResult?.netQtyTotal) }}</el-descriptions-item>
        <el-descriptions-item label="计划量合计">{{ fmt6(calcResult?.planQtyTotal) }}</el-descriptions-item>
        <el-descriptions-item label="参与需求行">{{ calcResult?.demandLineCount ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="跳过需求行">{{ calcResult?.skippedDemandLineCount ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="pegging 写入">{{ calcResult?.peggingCount ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="替换旧行">{{ calcResult?.replacedLineCount ?? '-' }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <BzButton variant="primary" @click="calcResultVisible = false">知道了</BzButton>
      </template>
    </el-dialog>

    <!-- 拆分：把所选草稿行迁入新发号的 DRAFT 计划 -->
    <el-dialog title="拆分 MPS 计划" v-model="splitVisible" width="960px" append-to-body destroy-on-close>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        class="mb8"
        title="仅 DRAFT 明细行可迁移到新发号的 DRAFT 计划；新计划沿用源计划的期间类型与展望期，行号按期间与原行号重排，pegging 随行迁移。"
      />
      <el-descriptions :column="3" border size="small" class="mb8">
        <el-descriptions-item label="源计划">{{ splitPlan?.planNo }} {{ splitPlan?.planName }}</el-descriptions-item>
        <el-descriptions-item label="期间类型">
          <dict-tag :options="erp_pmc_mps_period_type" :value="splitPlan?.periodType" />
        </el-descriptions-item>
        <el-descriptions-item label="展望期">{{ formatHorizon(splitPlan || {}) }}</el-descriptions-item>
      </el-descriptions>
      <el-table
        v-loading="splitLoading"
        :data="splitLines"
        border
        size="small"
        max-height="320"
        :empty-text="splitLoading ? '加载中...' : '该计划尚无明细行，请先执行净需求运算'"
        @selection-change="handleSplitSelectionChange"
      >
        <el-table-column type="selection" width="45" align="center" :selectable="splitSelectable" />
        <el-table-column label="行号" prop="lineNo" width="60" align="center" />
        <el-table-column label="物料编码" prop="materialCode" width="130" show-overflow-tooltip />
        <el-table-column label="物料名称" prop="materialName" min-width="140" show-overflow-tooltip />
        <el-table-column label="计划期间" width="190" align="center">
          <template #default="scope">{{ scope.row.periodStart }} ~ {{ scope.row.periodEnd }}</template>
        </el-table-column>
        <el-table-column label="计划数量" width="120" align="right">
          <template #default="scope">{{ fmt6(scope.row.planQty) }}</template>
        </el-table-column>
        <el-table-column label="行状态" width="100" align="center">
          <template #default="scope">
            <dict-tag :options="erp_pmc_mps_line_status" :value="scope.row.lineStatus" />
          </template>
        </el-table-column>
      </el-table>
      <el-form label-width="90px" style="margin-top: 12px">
        <el-form-item label="新计划名称">
          <el-input v-model="splitForm.planName" maxlength="128" show-word-limit placeholder="选填，缺省沿用源计划名加“-拆分”" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="splitForm.remark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="选填，缺省记录由源计划拆分而来" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="splitVisible = false">取 消</BzButton>
        <BzButton variant="primary" :loading="splitSubmitting" :disabled="!splitSelectedIds.length" @click="submitSplit">
          确认拆分（已选 {{ splitSelectedIds.length }} 行）
        </BzButton>
      </template>
    </el-dialog>

    <!-- 合并：把来源 DRAFT 计划的草稿行并入目标 DRAFT 计划 -->
    <el-dialog title="合并草稿计划" v-model="mergeVisible" width="720px" append-to-body destroy-on-close>
      <el-alert
        type="warning"
        :closable="false"
        show-icon
        class="mb8"
        title="把来源计划的全部草稿行并入目标计划（行号续排）；期间类型与展望期必须一致，同物料同期间冲突会被拒绝；来源计划迁空后将被删除。"
      />
      <el-descriptions :column="2" border size="small" class="mb8">
        <el-descriptions-item label="目标计划">{{ mergeTarget?.planNo }} {{ mergeTarget?.planName }}</el-descriptions-item>
        <el-descriptions-item label="期间口径">
          <dict-tag :options="erp_pmc_mps_period_type" :value="mergeTarget?.periodType" />
          <span class="mps-merge-scope">{{ formatHorizon(mergeTarget || {}) }}</span>
        </el-descriptions-item>
      </el-descriptions>
      <el-form label-width="90px">
        <el-form-item label="来源计划" required>
          <el-select
            v-model="mergeForm.sourcePlanIds"
            multiple
            filterable
            remote
            reserve-keyword
            :remote-method="searchMergeSources"
            :loading="mergeOptionsLoading"
            placeholder="输入计划号/名称搜索同口径草稿计划"
            style="width: 100%"
          >
            <el-option
              v-for="item in mergeOptions"
              :key="item.id"
              :label="`${item.planNo} ${item.planName}（${item.lineCount ?? 0} 行）`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="mergeVisible = false">取 消</BzButton>
        <BzButton variant="primary" :loading="mergeSubmitting" :disabled="!mergeForm.sourcePlanIds.length" @click="submitMerge">确认合并</BzButton>
      </template>
    </el-dialog>

    <!-- 明细行抽屉 -->
    <el-drawer v-model="drawerVisible" :title="`MPS 明细行 - ${drawerPlan?.planNo || ''}`" size="1080px" append-to-body>
      <el-descriptions :column="3" border size="small" class="mb8">
        <el-descriptions-item label="计划名称">{{ drawerPlan?.planName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <dict-tag :options="erp_pmc_mps_plan_status" :value="drawerPlan?.status" />
        </el-descriptions-item>
        <el-descriptions-item label="期间类型">
          <dict-tag :options="erp_pmc_mps_period_type" :value="drawerPlan?.periodType" />
        </el-descriptions-item>
        <el-descriptions-item label="展望期">{{ formatHorizon(drawerPlan || {}) }}</el-descriptions-item>
        <el-descriptions-item label="净需求合计">{{ fmt6(drawerPlan?.netQtyTotal) }}</el-descriptions-item>
        <el-descriptions-item label="计划量合计">{{ fmt6(drawerPlan?.planQtyTotal) }}</el-descriptions-item>
      </el-descriptions>

      <el-table v-loading="drawerLoading" :data="lines" border size="small" max-height="calc(100vh - 260px)">
        <el-table-column label="行号" prop="lineNo" width="60" align="center" />
        <el-table-column label="物料编码" prop="materialCode" width="130" show-overflow-tooltip />
        <el-table-column label="物料名称" prop="materialName" min-width="150" show-overflow-tooltip />
        <el-table-column label="规格型号" prop="specModel" min-width="110" show-overflow-tooltip />
        <el-table-column label="单位" prop="baseUom" width="60" align="center" />
        <el-table-column label="计划期间" width="190" align="center">
          <template #default="scope">{{ scope.row.periodStart }} ~ {{ scope.row.periodEnd }}</template>
        </el-table-column>
        <el-table-column label="毛需求" width="120" align="right">
          <template #default="scope">{{ fmt6(scope.row.grossDemandQty) }}</template>
        </el-table-column>
        <el-table-column label="可用供应" width="120" align="right">
          <template #default="scope">{{ fmt6(scope.row.supplyQty) }}</template>
        </el-table-column>
        <el-table-column label="净需求" width="120" align="right">
          <template #default="scope">
            <span :class="{ 'mps-net-positive': Number(scope.row.netQty ?? 0) > 0 }">{{ fmt6(scope.row.netQty) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="计划数量" width="170" align="center">
          <template #default="scope">
            <el-input-number
              v-if="lineEditable(scope.row)"
              v-model="scope.row.planQty"
              :min="0"
              :precision="6"
              :controls="false"
              style="width: 100%"
            />
            <span v-else>{{ fmt6(scope.row.planQty) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="最早交期" prop="requiredDate" width="105" align="center" />
        <el-table-column label="行状态" width="100" align="center">
          <template #default="scope">
            <dict-tag :options="erp_pmc_mps_line_status" :value="scope.row.lineStatus" />
          </template>
        </el-table-column>
        <el-table-column label="pegging 需求单" min-width="180">
          <template #default="scope">
            <el-tooltip v-if="(scope.row.demandNos || []).length" :content="scope.row.demandNos.join('、')" placement="top">
              <span>{{ scope.row.demandNos.slice(0, 2).join('、') }}{{ scope.row.demandNos.length > 2 ? ` 等 ${scope.row.demandNos.length} 单` : '' }}</span>
            </el-tooltip>
            <span v-else>-</span>
            <span v-if="scope.row.demandLineCount" class="mps-peg-count">({{ scope.row.demandLineCount }} 行)</span>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="130">
          <template #default="scope">
            <el-input v-if="lineEditable(scope.row)" v-model="scope.row.remark" maxlength="500" placeholder="选填" />
            <span v-else>{{ scope.row.remark || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" align="center" fixed="right">
          <template #default="scope">
            <el-button
              v-if="lineEditable(scope.row)"
              link
              type="primary"
              icon="Check"
              :loading="savingLineId === scope.row.id"
              @click="saveLine(scope.row)"
              v-hasPermi="['pmc:mps:edit']"
            >
              保存
            </el-button>
            <span v-else>-</span>
          </template>
        </el-table-column>
      </el-table>
    </el-drawer>
  </div>
</template>

<style scoped>
.mps-net-positive {
  font-weight: 600;
  color: var(--el-color-danger);
}
.mps-peg-count {
  margin-left: 4px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.mps-merge-scope {
  margin-left: 6px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
</style>
