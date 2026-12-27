<script setup lang="ts" name="EsopExceptionCenter">
/**
 * FE-06 异常处理中心（菜单载体 mes/esop/exception/index）
 *
 * - U01 两层结构：本页受理 SOP 文件缺陷类登记与闭环；来源九类中的专业类（设备/模具/安全等）
 *   仅作筛选说明与引用跳转占位，不在 mes_esop_issue 建单
 * - U02 筛选矩阵：主状态四态 × 子状态九态（点击矩阵格 = 主+子联合过滤；
 *   注：后端当前实现分派后主状态停留 OPEN 直至 process，故 ASSIGNED 格只发子状态条件）
 * - U07：同源幂等键在登记与详情展示；FE-G53：总览统计分母口径未冻结，页首不造假数字，
 *   仅展示当前筛选命中数
 * - 权限：mes:esop:exception:list|add|assign|process|review|close|resume（resume 与 close 分权）
 */
import type { EsopIssueQuery, EsopIssueStatus, EsopIssueSubStatus, MesEsopIssue } from '@/api/mes/esop/issue'
import { listEsopIssue } from '@/api/mes/esop/issue'
import {
  ESOP_SOURCE_CATEGORIES,
  ESOP_SOURCE_FAMILIES,
  MAIN_STATUS_FILTER_MATRIX,
} from './constants'
import type { EsopActionMode } from './constants'
import IssueFormDialog from './IssueFormDialog.vue'
import IssueActionDialog from './IssueActionDialog.vue'
import IssueDetailDrawer from './IssueDetailDrawer.vue'

const { proxy } = getCurrentInstance() as any
const {
  mes_esop_issue_type,
  mes_esop_issue_status,
  mes_esop_issue_sub_status,
  mes_esop_issue_severity,
  mes_esop_blocking_level,
} = useDict(
  'mes_esop_issue_type',
  'mes_esop_issue_status',
  'mes_esop_issue_sub_status',
  'mes_esop_issue_severity',
  'mes_esop_blocking_level',
)

const loading = ref(false)
const showSearch = ref(true)
const list = ref<MesEsopIssue[]>([])
const total = ref(0)

const query = reactive<EsopIssueQuery>({
  pageNum: 1,
  pageSize: 10,
  issueNo: undefined,
  issueType: undefined,
  issueStatus: undefined,
  subStatus: undefined,
  severity: undefined,
  blockingLevel: undefined,
})

/** 来源族筛选（展示维度）：选中引用类族时给出占位提示，不改列表查询条件 */
const activeFamily = ref<string>('')
const familyIsReference = computed(
  () =>
    !!activeFamily.value &&
    ESOP_SOURCE_CATEGORIES.filter((c) => c.family === activeFamily.value).every((c) => c.carrier === 'REF'),
)
const familyRefTargets = computed(() =>
  ESOP_SOURCE_CATEGORIES.filter((c) => c.family === activeFamily.value && c.carrier === 'REF'),
)

const formDialogRef = ref()
const actionDialogRef = ref()
const detailDrawerRef = ref()

function getList() {
  loading.value = true
  listEsopIssue({ ...query })
    .then((res) => {
      list.value = res.rows || []
      total.value = res.total || 0
    })
    .finally(() => {
      loading.value = false
    })
}

function handleQuery() {
  query.pageNum = 1
  getList()
}

function resetQuery() {
  query.issueNo = undefined
  query.issueType = undefined
  query.issueStatus = undefined
  query.subStatus = undefined
  query.severity = undefined
  query.blockingLevel = undefined
  activeFamily.value = ''
  handleQuery()
}

/** 矩阵格点击：主+子联合；ASSIGNED 行只发子状态（后端主状态推进差异兜底） */
function pickMatrix(main: EsopIssueStatus, sub: EsopIssueSubStatus) {
  if (query.issueStatus === main && query.subStatus === sub) {
    query.issueStatus = undefined
    query.subStatus = undefined
  } else {
    query.subStatus = sub
    query.issueStatus = sub === 'ASSIGNED' ? undefined : main
  }
  handleQuery()
}

function isMatrixActive(main: string, sub: EsopIssueSubStatus) {
  if (query.subStatus !== sub) return false
  return query.issueStatus === main || (sub === 'ASSIGNED' && !query.issueStatus)
}

/** 行动作守卫（与后端 EsopIssueServiceImpl 状态守卫一致） */
function canAssign(row: MesEsopIssue) {
  return row.issueStatus !== 'CLOSED'
}
function canProcess(row: MesEsopIssue) {
  return row.issueStatus !== 'CLOSED'
}
function canReview(row: MesEsopIssue) {
  return row.issueStatus === 'FIXING'
}
function canClose(row: MesEsopIssue) {
  return row.subStatus === 'RESOLVED' && row.issueStatus !== 'CLOSED'
}
/** REJECTED 无效关闭：服务端口径仅要求未关闭（免 fixedVersionId、理由必填） */
function canRejectClose(row: MesEsopIssue) {
  return row.issueStatus !== 'CLOSED'
}
function canReopen(row: MesEsopIssue) {
  return row.issueStatus === 'CLOSED'
}

/** 子状态是否属于当前所选主状态（矩阵联合口径；CLOSED 子态为服务端关闭兜底值） */
function subAllowedForMain(sub: string) {
  if (!query.issueStatus) return true
  if (sub === 'CLOSED') return query.issueStatus === 'CLOSED'
  const row = MAIN_STATUS_FILTER_MATRIX.find((m: { main: string }) => m.main === query.issueStatus)
  return !!row && (row.subs as string[]).includes(sub)
}

function handleAction(row: MesEsopIssue, mode: EsopActionMode) {
  actionDialogRef.value?.open(row, mode)
}

function handleDetail(row: MesEsopIssue) {
  detailDrawerRef.value?.open(row.id)
}

getList()
</script>

<template>
  <div class="app-container">
    <!-- 查询条件 -->
    <el-form :model="query" inline v-show="showSearch">
      <el-form-item label="异常编号">
        <el-input v-model="query.issueNo" placeholder="issueNo" clearable style="width: 160px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="缺陷类型">
        <el-select v-model="query.issueType" clearable placeholder="四值" style="width: 150px">
          <el-option v-for="d in mes_esop_issue_type" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="主状态">
        <el-select v-model="query.issueStatus" clearable placeholder="四态" style="width: 130px">
          <el-option v-for="d in mes_esop_issue_status" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="子状态">
        <el-select v-model="query.subStatus" clearable placeholder="九态" style="width: 150px">
          <el-option
            v-for="d in mes_esop_issue_sub_status"
            :key="d.value"
            :label="d.label"
            :value="d.value"
            :disabled="!subAllowedForMain(d.value)"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="严重程度">
        <el-select v-model="query.severity" clearable placeholder="U08 仅筛选不授权" style="width: 120px">
          <el-option v-for="d in mes_esop_issue_severity" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="阻断级别">
        <el-select v-model="query.blockingLevel" clearable style="width: 110px">
          <el-option v-for="d in mes_esop_blocking_level" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 主状态 × 子状态筛选矩阵（U02） -->
    <el-card shadow="never" class="matrix-card">
      <div class="matrix-title">状态筛选矩阵（主状态四态 × 子状态九态，点击即过滤）</div>
      <div v-for="row in MAIN_STATUS_FILTER_MATRIX" :key="row.main" class="matrix-row">
        <span class="matrix-main">{{ row.mainLabel }}（{{ row.main }}）</span>
        <el-tag
          v-for="sub in row.subs"
          :key="sub"
          :effect="isMatrixActive(row.main, sub) ? 'dark' : 'plain'"
          class="matrix-cell"
          size="small"
          @click="pickMatrix(row.main as EsopIssueStatus, sub)"
        >
          {{ sub }}
        </el-tag>
      </div>
    </el-card>

    <!-- 来源族（九类展示位；引用类只跳转占位不建单，U01） -->
    <div class="family-bar">
      <span class="family-label">异常来源族：</span>
      <el-check-tag v-for="f in ESOP_SOURCE_FAMILIES" :key="f" :checked="activeFamily === f" @change="activeFamily = activeFamily === f ? '' : f">
        {{ f }}
      </el-check-tag>
    </div>
    <el-alert v-if="familyIsReference" type="warning" :closable="false" show-icon style="margin-bottom: 8px">
      <template #title>{{ activeFamily }} 族异常由专业处置单据承载（两层结构第二层）</template>
      引用去向（占位，目标路由落地后改为跳转）：
      <span v-for="t in familyRefTargets" :key="t.code" class="ref-chip">{{ t.name }} → {{ t.refModule }}（{{ t.owner }}）</span>
      ESOP 异常中心仅记录发现与阻断影响，不复制专业处置内容。
    </el-alert>

    <!-- 工具栏 -->
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="formDialogRef.open()" v-hasPermi="['mes:esop:exception:add']">异常登记</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList" />
    </el-row>

    <!-- 列表 -->
    <el-table v-loading="loading" :data="list">
      <el-table-column label="异常编号" prop="issueNo" width="150">
        <template #default="s">
          <el-link type="primary" @click="handleDetail(s.row)">{{ s.row.issueNo }}</el-link>
        </template>
      </el-table-column>
      <el-table-column label="缺陷类型" width="110" align="center">
        <template #default="s"><dict-tag :options="mes_esop_issue_type" :value="s.row.issueType" /></template>
      </el-table-column>
      <el-table-column label="主状态" width="90" align="center">
        <template #default="s"><dict-tag :options="mes_esop_issue_status" :value="s.row.issueStatus" /></template>
      </el-table-column>
      <el-table-column label="子状态" width="110" align="center">
        <template #default="s"><dict-tag :options="mes_esop_issue_sub_status" :value="s.row.subStatus" /></template>
      </el-table-column>
      <el-table-column label="严重程度" width="90" align="center">
        <template #default="s">
          <el-tooltip content="U08：严重程度与处理权限正交，不推导动作可用性" placement="top">
            <dict-tag :options="mes_esop_issue_severity" :value="s.row.severity" />
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column label="阻断" width="80" align="center">
        <template #default="s"><dict-tag v-if="s.row.blockingLevel" :options="mes_esop_blocking_level" :value="s.row.blockingLevel" /><span v-else>-</span></template>
      </el-table-column>
      <el-table-column label="关联（SOP/步骤）" min-width="150" show-overflow-tooltip>
        <template #default="s">{{ s.row.sopId || '-' }} / {{ s.row.executionStepId || '-' }}</template>
      </el-table-column>
      <el-table-column label="SOP 责任人" width="110" align="center">
        <template #default="s">
          <el-tooltip content="登记时 sop_master.owner_user_id 跨域只读回填（U04 默认处理人口径）" placement="top">
            <span>{{ s.row.ownerUserId || '-' }}</span>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column label="处理人" prop="handlerUserId" width="120" align="center">
        <template #default="s">{{ s.row.handlerUserId || '未分派' }}</template>
      </el-table-column>
      <el-table-column label="重开" width="70" align="center">
        <template #default="s">{{ s.row.reopenCount || 0 }}</template>
      </el-table-column>
      <el-table-column label="上报时间" prop="createTime" width="160" align="center" />
      <el-table-column label="操作" min-width="260" fixed="right">
        <template #default="s">
          <el-button link type="primary" icon="View" @click="handleDetail(s.row)" v-hasPermi="['mes:esop:exception:list']">详情</el-button>
          <el-button link type="primary" :disabled="!canAssign(s.row)" @click="handleAction(s.row, 'assign')" v-hasPermi="['mes:esop:exception:assign']">分派</el-button>
          <el-button link type="primary" :disabled="!canProcess(s.row)" @click="handleAction(s.row, 'process')" v-hasPermi="['mes:esop:exception:process']">处理</el-button>
          <el-button link type="warning" :disabled="!canReview(s.row)" @click="handleAction(s.row, 'review')" v-hasPermi="['mes:esop:exception:review']">复核</el-button>
          <el-button link type="success" :disabled="!canClose(s.row)" @click="handleAction(s.row, 'close')" v-hasPermi="['mes:esop:exception:close']">有效关闭</el-button>
          <el-tooltip content="REJECTED 无效关闭：免整改版本、理由必填（U02），仅要求未关闭" placement="top">
            <el-button link type="danger" :disabled="!canRejectClose(s.row)" @click="handleAction(s.row, 'closeRejected')" v-hasPermi="['mes:esop:exception:close']">驳回关闭</el-button>
          </el-tooltip>
          <el-button link type="danger" :disabled="!canReopen(s.row)" @click="handleAction(s.row, 'reopen')" v-hasPermi="['mes:esop:exception:resume']">重开</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="query.pageNum" v-model:limit="query.pageSize" @pagination="getList" />

    <IssueFormDialog ref="formDialogRef" @success="getList" />
    <IssueActionDialog ref="actionDialogRef" @success="getList" />
    <IssueDetailDrawer ref="detailDrawerRef" @success="getList" />
  </div>
</template>

<style scoped>
.matrix-card {
  margin-bottom: 10px;
}
.matrix-title {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-bottom: 6px;
}
.matrix-row {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 4px;
}
.matrix-main {
  width: 130px;
  font-size: 12px;
  font-weight: 600;
}
.matrix-cell {
  cursor: pointer;
}
.family-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
}
.family-label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.ref-chip {
  margin-right: 10px;
  font-size: 12px;
}
</style>
