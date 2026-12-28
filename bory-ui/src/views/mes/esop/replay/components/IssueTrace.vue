<script setup lang="ts" name="EsopReplayIssueTrace">
/**
 * FE-07-07 异常处理追溯 —— 异常/处理/复核/恢复全过程，每次阻断与解除的时间与依据
 * - 数据源：GET /mes/esop/exception/list（reportId/sopId/类型/状态过滤）+ /{issueId} 详情
 * - 多轮处理历史（每轮 assign/process/review 追加记录）与恢复确认记录当前【无载体端点】（FE-G47/G49/G63）：
 *   主记录仅保留最近一轮字段（reassignTime/handledTime/reviewTime/closedTime + reopenCount），
 *   页面对此显式声明，不将「最近一轮」冒充「全过程」。
 * - 硬规则上屏：没有异常记录 ≠ 作业合格（K11）；已关闭不删除、重开独立留痕（H06）；责任人身份保留（H07）。
 */
import type { EsopIssueRow } from '@/api/mes/esop/replay'
import { replayGetIssue, replayListIssues } from '@/api/mes/esop/replay'
import GapCard from './GapCard.vue'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{ reportId?: string }>()

const { mes_esop_issue_type, mes_esop_issue_status, mes_esop_issue_severity, mes_esop_blocking_level } = useDict(
  'mes_esop_issue_type',
  'mes_esop_issue_status',
  'mes_esop_issue_severity',
  'mes_esop_blocking_level',
)

const canQueryIssues = computed(() =>
  checkPermi(['mes:esop:exception:list', 'mes:esop:replay:query', 'mes:esop:dashboard:query']),
)
const canOpenIssueDetail = computed(() => checkPermi(['mes:esop:exception:list', 'mes:esop:replay:query']))

const loading = ref(false)
const rows = ref<EsopIssueRow[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const filterType = ref('')
const filterStatus = ref('')

const current = ref<EsopIssueRow>()

async function load() {
  if (!canQueryIssues.value) {
    rows.value = []
    total.value = 0
    current.value = undefined
    return
  }
  loading.value = true
  try {
    const res = await replayListIssues({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      reportId: props.reportId || undefined,
      issueType: filterType.value || undefined,
      issueStatus: filterStatus.value || undefined,
    })
    rows.value = res.rows || []
    total.value = Number(res.total) || 0
  } finally {
    loading.value = false
  }
}

async function openDetail(row: EsopIssueRow) {
  if (!canOpenIssueDetail.value) return
  const res = await replayGetIssue(row.id)
  current.value = res.data || row
}

/** 最近一轮处置时间线（非全过程——过程明细为缺口，横幅声明） */
const timeline = computed(() => {
  const it = current.value
  if (!it) return []
  const items: Array<{ time?: string; title: string; desc: string; type: string }> = [
    { title: '异常上报', desc: `上报人 ${it.reporterId || '-'} · 级别 ${it.severity || '-'} · 阻断 ${it.blockingLevel || '-'} · 描述：${it.issueDesc || '-'}`, type: 'danger' },
  ]
  if (it.reassignTime) items.push({ time: it.reassignTime, title: '转派处理人', desc: `由 ${it.reassignBy || '-'} 转派给 ${it.handlerUserId || '-'}；理由：${it.reassignReason || '-'}`, type: 'primary' })
  if (it.handledTime) items.push({ time: it.handledTime, title: '处理完成', desc: `处理人 ${it.handledBy || it.handlerUserId || '-'} · 根因：${it.rootCause || '-'} · 措施：${it.actionTaken || '-'}`, type: 'warning' })
  if (it.reviewTime) items.push({ time: it.reviewTime, title: '复核', desc: `复核人 ${it.reviewerId || '-'} · 意见：${it.reviewComment || '-'}`, type: 'primary' })
  if (it.closedTime) items.push({ time: it.closedTime, title: '关闭', desc: `关闭人 ${it.closedBy || '-'} · 修复版本 ${it.fixedVersionId || '-'} · 重开次数 ${it.reopenCount || 0}`, type: 'success' })
  return items
})

function fmtTime(t?: string) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : '-'
}

watch(() => props.reportId, () => {
  pageNum.value = 1
  load()
})
onMounted(load)
</script>

<template>
  <div>
    <el-alert type="warning" :closable="false" class="mb8">
      <template #title>
        <b>没有异常记录 ≠ 作业合格（K11）</b>；已关闭异常不删除、重开独立留痕（H06）。
        本列表时间字段为<b>最近一轮处置</b>；每轮阻断与解除的完整过程依赖异常处理历史载体（FE-G47），见页底缺口卡。
      </template>
    </el-alert>

    <el-alert v-if="!canQueryIssues" type="warning" :closable="false" class="mb8">
      <template #title>
        当前账号缺少异常追溯查询权限（mes:esop:exception:list / mes:esop:replay:query / mes:esop:dashboard:query），未发起异常列表请求。
      </template>
    </el-alert>
    <el-alert v-else-if="!canOpenIssueDetail" type="warning" :closable="false" class="mb8">
      <template #title>当前账号仅有异常列表权限，缺少处置轨迹详情权限（mes:esop:exception:list / mes:esop:replay:query），详情入口已隐藏。</template>
    </el-alert>

    <el-form v-if="canQueryIssues" :inline="true" class="mb8">
      <el-form-item label="报工 ID">
        <el-tag v-if="props.reportId" size="small">{{ props.reportId }}</el-tag>
        <el-text v-else type="info">未选择（留空则查全部）</el-text>
      </el-form-item>
      <el-form-item label="异常类型">
        <el-select v-model="filterType" clearable style="width: 160px">
          <el-option v-for="d in mes_esop_issue_type" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="主状态">
        <el-select v-model="filterStatus" clearable style="width: 140px">
          <el-option v-for="d in mes_esop_issue_status" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="() => { pageNum = 1; load() }">查询</el-button>
      </el-form-item>
    </el-form>

    <el-table v-if="canQueryIssues" v-loading="loading" :data="rows" border size="small" @row-click="openDetail">
      <el-table-column label="异常单号" prop="issueNo" width="150" show-overflow-tooltip />
      <el-table-column label="类型" width="140">
        <template #default="scope"><dict-tag :options="mes_esop_issue_type" :value="scope.row.issueType" /></template>
      </el-table-column>
      <el-table-column label="严重度" width="110">
        <template #default="scope"><dict-tag :options="mes_esop_issue_severity" :value="scope.row.severity" /></template>
      </el-table-column>
      <el-table-column label="阻断级别" width="110">
        <template #default="scope"><dict-tag :options="mes_esop_blocking_level" :value="scope.row.blockingLevel" /></template>
      </el-table-column>
      <el-table-column label="状态" width="120">
        <template #default="scope">
          <dict-tag :options="mes_esop_issue_status" :value="scope.row.issueStatus" />
          <div v-if="scope.row.subStatus" class="sub">{{ scope.row.subStatus }}</div>
        </template>
      </el-table-column>
      <el-table-column label="报工/步骤" width="150">
        <template #default="scope">{{ scope.row.reportId }} / {{ scope.row.executionStepId || '-' }}</template>
      </el-table-column>
      <el-table-column label="描述" prop="issueDesc" min-width="180" show-overflow-tooltip />
      <el-table-column label="重开" width="70">
        <template #default="scope">{{ scope.row.reopenCount || 0 }}</template>
      </el-table-column>
      <el-table-column v-if="canOpenIssueDetail" label="操作" width="90" fixed="right">
        <template #default="scope">
          <el-button link type="primary" @click.stop="openDetail(scope.row)">处置轨迹</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-else description="当前账号缺少异常列表查询权限（未发起请求）" :image-size="60" />
    <pagination v-if="canQueryIssues" v-show="total > 0" :total="total" v-model:page="pageNum" v-model:limit="pageSize" @pagination="load" />

    <div v-if="current" class="detail">
      <div class="sec-title">处置轨迹（最近一轮） · {{ current.issueNo }}</div>
      <el-timeline>
        <el-timeline-item v-for="(t, i) in timeline" :key="i" :timestamp="fmtTime(t.time)" :type="t.type as any">
          <b>{{ t.title }}</b>
          <div class="sub2">{{ t.desc }}</div>
        </el-timeline-item>
      </el-timeline>
      <el-alert type="info" :closable="false" class="mb8">
        <template #title>恢复确认记录（谁批准恢复、依据）在 L3/L4 跨域场景无落库载体（FE-G49）；一期仅 L1/L2 步骤/作业级阻断，恢复时间以执行状态变更（SUSPENDED→IN_PROGRESS）时刻近似，页面不将其表述为「恢复确认」。</template>
      </el-alert>
    </div>

    <GapCard
      title="多轮处理历史全过程（每轮上报→阻断→处理→复核→解除的时间与依据链）"
      gap-no="FE-G47 / FE-G63"
      detail="异常主记录仅保存最近一轮字段 + reopenCount；逐轮追加的处理历史表与恢复确认表尚未定载体，UI 拒绝以单轮字段渲染「完整时间线」。"
      pending="FE-G47 承载结构冻结并暴露历史查询端点"
    />
  </div>
</template>

<style scoped>
.mb8 {
  margin-bottom: 8px;
}
.sec-title {
  font-weight: 600;
  margin: 14px 0 8px;
}
.sub {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}
.sub2 {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.detail {
  margin-top: 14px;
}
</style>
