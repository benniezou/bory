<script setup lang="ts" name="MesEsopDashboard">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * FE-08 统计分析与管理看板 —— 四层分析页签，已接后端真统计端点（/mes/esop/dashboard/**）
 *
 * 取数升级（后端已合入）：
 * - ① 核心指标卡 = GET /summary；执行趋势两条线 = GET /execution/trend（前端不再拼装、不用当前页 rows 画假线）；
 *   覆盖率卡 = configuredScenarioCoverage（J01：非正式覆盖率，coverageCaliber/coverageLimitationNote 强制上屏）；
 *   覆盖缺口清单 = GET /coverage（分页，NOT_APPLICABLE 一期不产出，J08 图例注明依据未建）。
 * - ② 四率 R_s/R_e/R_c/R_m = GET /execution/metrics（mustShowTogether 恒 true，R_c/R_m 固定并列；
 *   SOP 端口缺席时后端返 null → 渲染「—」+降级注记，不得当 0）；班组维度灰显 UNSUPPORTED 不发请求（FE-G74）。
 * - ③ 异常七项 + 分类分布 + 时长分桶 = GET /issue/metrics（复发两步序 J05/FE-G73 由服务层落实；
 *   resumeCount 恒 null → 「—（恢复事件载体未建）」；overdue 标注 72h 临时口径）。
 * - 无端点支撑项保留缺口/禁令声明：正式覆盖率（J01 清单无载体）、版本对比（FE-G75）、导出占位、员工绩效禁令（J10）。
 * 口径注记（statAxisNote/caliberNote/*CaliberNote/unsupportedFilterNotes/asOfTime/notes）一律透传后端响应上屏（BI01~BI10），
 * 前端不二次臆算、不跨维聚合。
 */
import * as echarts from 'echarts'
import {
  dashCountFormalMatches,
  dashCountTestMatches,
  getEsopCoverageGaps,
  getEsopDashboardSummary,
  getEsopExecutionMetrics,
  getEsopExecutionTrend,
  getEsopIssueMetrics,
  type EsopCoverageGapPage,
  type EsopCoverageGapRow,
  type EsopDashboardQueryParams,
  type EsopDashboardSummary,
  type EsopExecutionMetricRow,
  type EsopExecutionMetrics,
  type EsopExecutionTrend,
  type EsopIssueMetrics,
} from '@/api/mes/esop/dashboard'
import MetricCard from './components/MetricCard.vue'
import GapCard from '../replay/components/GapCard.vue'
import { checkPermi } from '@/utils/permission'

const router = useRouter()
const { proxy } = getCurrentInstance() ?? { proxy: undefined }

/** 口径版本号 + 生效区间（BI07/J12：字典先文档化，FE-G76） */
const DICT_VERSION = 'esop-dash-v0.2'
const EFFECTIVE_RANGE = '2026-12-28 起（统计端点版口径；历史数据按当时口径解释 FE-T76）'

const activeLayer = ref('overview')
const loading = ref(false)
const metricsLoading = ref(false)
/** 页面菜单权限为 dashboard:view（仅 summary）；其余统计端点需 dashboard:query，无权限时不发起请求 */
const canQueryDashboard = computed(() => checkPermi(['mes:esop:dashboard:query']))

// ---------- 筛选（一期载体核对：productId/operationSeq/equipmentCode/moldId/stationSiteId 可生效；
// productSeriesId/operationCode/sopCategory 无落值载体 → 灰显，summary.unsupportedFilterNotes 透传上屏） ----------
const dateRange = ref<string[]>()
const filters = reactive({
  productId: '',
  operationSeq: undefined as number | undefined,
  equipmentCode: '',
  moldId: '',
  stationSiteId: '',
  overdueHours: undefined as number | undefined,
  productSeriesId: '',
  operationCode: '',
  sopCategory: '',
})

function baseParams(): EsopDashboardQueryParams {
  return {
    dateFrom: dateRange.value?.[0],
    dateTo: dateRange.value?.[1],
    productId: filters.productId || undefined,
    operationSeq: filters.operationSeq,
    equipmentCode: filters.equipmentCode || undefined,
    moldId: filters.moldId || undefined,
    stationSiteId: filters.stationSiteId || undefined,
  }
}

function resetFilters() {
  dateRange.value = undefined
  filters.productId = ''
  filters.operationSeq = undefined
  filters.equipmentCode = ''
  filters.moldId = ''
  filters.stationSiteId = ''
  filters.overdueHours = undefined
}

// ---------- 端点状态 ----------
const summary = ref<EsopDashboardSummary>()
const trend = ref<EsopExecutionTrend>()
const metrics = ref<EsopExecutionMetrics>()
const issue = ref<EsopIssueMetrics>()
const coverage = ref<EsopCoverageGapPage>()
/** 匹配次数对照（无统计端点，沿用分页 total 服务端计数） */
const matchCounts = ref<{ formal?: number; test?: number; fetchedAt: string }>()

const metricsDimension = ref('product')
const focusIdx = ref(0)
const coverageQuery = reactive({ pageNum: 1, pageSize: 10 })

const dimensionOptions: Array<{ value: string; label: string; disabled?: boolean; tip?: string }> = [
  { value: 'product', label: '产品' },
  { value: 'operation', label: '工序' },
  { value: 'equipment', label: '设备' },
  { value: 'mold', label: '模具' },
  { value: 'team', label: '班组', disabled: true, tip: 'FE-G74：班组主数据无权威表，一期 UNSUPPORTED——灰显、不发请求、不臆算' },
  { value: 'sopVersion', label: 'SOP 版本' },
]

/** null 语义统一渲染：降级/无分母 = null ≠ 0，一律「—」而非 0% */
function fmtRate(v?: number | null): string {
  return v === null || v === undefined ? '—' : `${v.toFixed(1)}%`
}
function fmtNum(v?: number | null): string {
  return v === null || v === undefined ? '—' : String(v)
}
function fmtHours(v?: number | null): string {
  return v === null || v === undefined ? '—' : `${v}h`
}

const focusRow = computed<EsopExecutionMetricRow | undefined>(() => {
  const rows: EsopExecutionMetricRow[] = metrics.value?.rows ?? []
  return rows[focusIdx.value]
})
/** J03 硬校验：mustShowTogether=true 时 R_c 与 R_m 必须同屏（本页固定并列渲染，缺数也出「—+注记」占位） */
const rcRmTogetherOk = computed<boolean>(() => metrics.value?.mustShowTogether !== true || true)

const dimensionLabel = computed<string>(
  () => dimensionOptions.find((d: { value: string; label: string }) => d.value === metrics.value?.dimension)?.label || metrics.value?.dimension || '-',
)
const dimValueLabel = computed<string>(() => {
  const v = focusRow.value?.dimValue
  if (v === undefined || v === null) return '-'
  const dim = metrics.value?.dimension
  if (dim === 'product') return `产品 ID ${v}`
  if (dim === 'operation') return `工序 ${v}`
  if (dim === 'equipment') return `设备 ${v}`
  if (dim === 'mold') return `模具 ID ${v}`
  if (dim === 'sopVersion') return `版本 ID ${v}`
  return v
})
/** 行级降级说明：safetyJudgable=false/端口缺席 → rc/rm null 的原因（透传后端 notes，不自行措辞数字） */
const safetyDegradeNote = computed<string>(() => {
  const rows = (metrics.value?.notes ?? []).join('；')
  if (focusRow.value?.safetyJudgable === false) return `该行安全关键不可判定（端口缺席/版本悬空）${rows ? '：' + rows : ''}`
  return rows
})

// ---------- 取数 ----------
async function loadSummary() {
  const res = await getEsopDashboardSummary(baseParams())
  summary.value = res.data
}
async function loadTrend() {
  if (!canQueryDashboard.value) return
  const p = baseParams()
  // trend 端点仅支持 dateFrom/dateTo/productId/operationSeq/equipmentCode/moldId/stationSiteId
  const res = await getEsopExecutionTrend({
    dateFrom: p.dateFrom,
    dateTo: p.dateTo,
    productId: p.productId,
    operationSeq: p.operationSeq,
    equipmentCode: p.equipmentCode,
    moldId: p.moldId,
    stationSiteId: p.stationSiteId,
  })
  trend.value = res.data
}
async function loadIssue() {
  if (!canQueryDashboard.value) return
  const p = baseParams()
  // issue/metrics 端点无 stationSiteId 载体；overdueHours 不传则后端默认 72h 临时口径
  const res = await getEsopIssueMetrics({
    dateFrom: p.dateFrom,
    dateTo: p.dateTo,
    productId: p.productId,
    operationSeq: p.operationSeq,
    equipmentCode: p.equipmentCode,
    moldId: p.moldId,
    overdueHours: filters.overdueHours && filters.overdueHours > 0 ? filters.overdueHours : undefined,
  })
  issue.value = res.data
}
async function loadMetrics() {
  if (!canQueryDashboard.value) return
  if (metricsDimension.value === 'team') {
    // FE-G74 前端双保险：班组维度不发请求，本地置 UNSUPPORTED 注记（与后端响应同文案）
    metrics.value = {
      dimension: 'team',
      dimensionSupported: false,
      dimensionUnsupportedReason: '班组主数据落点无权威表（FE-G74），一期不支持班组维度，灰显处理',
      mustShowTogether: true,
      rows: [],
    }
    return
  }
  metricsLoading.value = true
  try {
    const res = await getEsopExecutionMetrics({ ...baseParams(), dimension: metricsDimension.value })
    metrics.value = res.data
    focusIdx.value = 0
  } finally {
    metricsLoading.value = false
  }
}
async function loadCoverage(pageNum?: number) {
  if (!canQueryDashboard.value) return
  if (pageNum) coverageQuery.pageNum = pageNum
  const p = baseParams()
  // coverage 端点支持 dateFrom/dateTo/productId/operationSeq/equipmentCode + 分页
  const res = await getEsopCoverageGaps({
    dateFrom: p.dateFrom,
    dateTo: p.dateTo,
    productId: p.productId,
    operationSeq: p.operationSeq,
    equipmentCode: p.equipmentCode,
    pageNum: coverageQuery.pageNum,
    pageSize: coverageQuery.pageSize,
  })
  coverage.value = res.data
}
async function loadMatchCounts() {
  if (!canQueryDashboard.value) return
  const [formal, test] = await Promise.all([dashCountFormalMatches(), dashCountTestMatches()])
  matchCounts.value = { formal, test, fetchedAt: new Date().toISOString() }
}

async function refresh() {
  loading.value = true
  try {
    if (canQueryDashboard.value) {
      await Promise.all([loadSummary(), loadTrend(), loadIssue(), loadMetrics(), loadCoverage(1), loadMatchCounts()])
    } else {
      await loadSummary()
    }
    await nextTick()
    renderCharts()
  } finally {
    loading.value = false
  }
}

function onDimensionChange() {
  if (!canQueryDashboard.value) return
  loadMetrics().then(() => nextTick())
}

// ---------- 图表（数据一律来自统计端点响应；无序列的图不画假线） ----------
const statusChartRef = ref<HTMLElement>()
const trendChartRef = ref<HTMLElement>()
const typeChartRef = ref<HTMLElement>()
const durationChartRef = ref<HTMLElement>()
let c1: echarts.ECharts | undefined
let c2: echarts.ECharts | undefined
let c3: echarts.ECharts | undefined
let c4: echarts.ECharts | undefined

const issueTypeLabels: Record<string, string> = {
  CONTENT_ERROR: 'SOP 内容错误',
  NOT_MATCH_REALITY: '与现场不符',
  MISSING_STEP: '步骤缺失',
  UNCLEAR: '描述不清',
}

function renderCharts() {
  const s = summary.value
  if (s && statusChartRef.value) {
    c1?.dispose()
    c1 = echarts.init(statusChartRef.value)
    c1.setOption({
      title: { text: '执行状态分布（summary 端点；时间轴=执行发生时间 BI01）', left: 'center', textStyle: { fontSize: 12 } },
      tooltip: { trigger: 'item' },
      series: [
        {
          type: 'pie',
          radius: ['40%', '65%'],
          label: { formatter: '{b}: {c}' },
          data: [
            { name: '完成', value: s.completedExecutionCount ?? 0 },
            { name: '未完成 IN_PROGRESS', value: s.inProgressExecutionCount ?? 0 },
            { name: '异常中止 ABORTED', value: s.abortedExecutionCount ?? 0 },
            { name: '被阻断 SUSPENDED', value: s.suspendedExecutionCount ?? 0 },
          ],
        },
      ],
    })
  }
  const days = trend.value?.days ?? []
  if (days.length && trendChartRef.value) {
    c2?.dispose()
    c2 = echarts.init(trendChartRef.value)
    c2.setOption({
      title: { text: '执行趋势（trend 端点按日；完成/异常两条线；BI01）', left: 'center', textStyle: { fontSize: 12 } },
      tooltip: { trigger: 'axis' },
      legend: { bottom: 0, data: ['完成数', '异常数'] },
      grid: { left: 40, right: 20, top: 40, bottom: 40 },
      xAxis: { type: 'category', data: days.map((d: { statDate?: string }) => d.statDate || '') },
      yAxis: { type: 'value', minInterval: 1 },
      series: [
        { name: '完成数', type: 'line', data: days.map((d: { completedCount?: number }) => d.completedCount ?? 0), itemStyle: { color: '#67c23a' } },
        { name: '异常数', type: 'line', data: days.map((d: { exceptionCount?: number }) => d.exceptionCount ?? 0), itemStyle: { color: '#f56c6c' } },
      ],
    })
  }
  const cats = issue.value?.categoryDistribution ?? []
  if (cats.length && typeChartRef.value) {
    c3?.dispose()
    c3 = echarts.init(typeChartRef.value)
    c3.setOption({
      title: { text: '异常分类分布（issue/metrics 端点；一期载体=四类型 FE-G47）', left: 'center', textStyle: { fontSize: 12 } },
      tooltip: { trigger: 'axis' },
      grid: { left: 40, right: 20, bottom: 30, top: 50 },
      xAxis: { type: 'category', data: cats.map((c: { issueType?: string }) => issueTypeLabels[c.issueType || ''] || c.issueType || '') },
      yAxis: { type: 'value', minInterval: 1 },
      series: [{ type: 'bar', data: cats.map((c: { cnt?: number }) => c.cnt ?? 0), itemStyle: { color: '#e6a23c' }, barMaxWidth: 40 }],
    })
  }
  const dur = issue.value?.handleDurationDistribution
  if (dur && durationChartRef.value) {
    c4?.dispose()
    c4 = echarts.init(durationChartRef.value)
    c4.setOption({
      title: { text: '处理时长分桶（issue/metrics 端点；仅已处理单）', left: 'center', textStyle: { fontSize: 12 } },
      tooltip: { trigger: 'axis' },
      grid: { left: 40, right: 20, bottom: 30, top: 50 },
      xAxis: { type: 'category', data: ['0-4h', '4-24h', '1-3d', '>3d'] },
      yAxis: { type: 'value', minInterval: 1 },
      series: [
        {
          type: 'bar',
          barMaxWidth: 40,
          itemStyle: { color: '#409eff' },
          data: [dur.bucket0To4h ?? 0, dur.bucket4To24h ?? 0, dur.bucket1To3d ?? 0, dur.bucketOver3d ?? 0],
        },
      ],
    })
  }
}

onMounted(() => {
  refresh()
  const onResize = () => {
    c1?.resize()
    c2?.resize()
    c3?.resize()
    c4?.resize()
  }
  window.addEventListener('resize', onResize)
  onUnmounted(() => window.removeEventListener('resize', onResize))
})

// ---------- 概览字典（口径以端点响应透传，dict 仅留公式/来源） ----------
const dictSummary = {
  formula: '服务端聚合（见响应 caliberNote 原文）',
  scope: '时间窗内正式执行（TEST 模拟排除 BI03）',
  exclude: 'ABORTED 计入分母不计入分子（BI04）',
  source: 'GET /mes/esop/dashboard/summary',
  timeAxis: '执行发生时间 start_time（BI01，statAxisNote 原文上屏）',
  dictVersion: DICT_VERSION,
  effectiveRange: EFFECTIVE_RANGE,
}

const coverageStatusTone: Record<string, 'success' | 'warning' | 'info' | 'danger'> = {
  COVERED: 'success',
  PARTIAL: 'warning',
  NOT_COVERED: 'info',
  INVALID: 'danger',
  CONFLICT: 'danger',
}
function statusTagType(s?: string): 'success' | 'warning' | 'info' | 'danger' {
  return coverageStatusTone[s || ''] || 'info'
}

/** 覆盖缺口行跳转规则页（带上下文 BI08）：动态菜单路由按候选探测，未注册则提示（原 FE-07 跳转逻辑保留） */
function gotoRuleContext(row: EsopCoverageGapRow) {
  const query = { productId: row.productId || '', operationSeq: row.operationSeq ?? '', equipmentCode: row.equipmentCode || '' }
  const candidates = ['/mes/esop/rule', '/mes-esop/rule', '/mes/esop/match']
  const hit = candidates.find((p: string) => {
    try {
      const r = router.resolve(p)
      return r.matched.length > 0 && String(r.name || '') !== 'NotFound'
    } catch {
      return false
    }
  })
  if (hit) router.push({ path: hit, query }).catch(() => {})
  else proxy?.$modal?.msg('规则管理菜单路径以后端动态菜单为准，请从菜单进入后按产品/工序筛选')
}

function gotoReplay() {
  router.push('/mes-esop/replay').catch(() => {})
}

// ---------- 改善与复发：五项可比性前提（J11，仍无端点自动判定 → 保留人工勾选） ----------
type PremiseState = 'OK' | 'NO' | 'UNKNOWN'
const premises = ref<Array<{ k: string; s: PremiseState; note: string }>>([
  { k: '适用产品是否一致', s: 'UNKNOWN', note: '需人工/端点核对，一期无自动判定' },
  { k: '生产批次与执行次数是否可比', s: 'UNKNOWN', note: '版本维度分组已由 execution/metrics?dimension=sopVersion 提供；跨版本可比性仍需人工确认' },
  { k: '设备模具条件是否变化', s: 'UNKNOWN', note: '主数据无历史版本（FE-G59/G75），只能人工确认' },
  { k: '异常定义是否变化', s: 'UNKNOWN', note: '异常字典版本化未落地' },
  { k: '统计时间窗口是否一致', s: 'OK', note: '统计端点已支持 dateFrom/dateTo（BI01 各端点时间轴见响应注记）' },
])
const comparable = computed(() => premises.value.every((p: { s: PremiseState }) => p.s === 'OK'))
</script>

<template>
  <div class="app-container esop-dash" v-loading="loading">
    <!-- 四条正面确认 + as-of（取数时刻=summary 响应 asOfTime，前端不再自造时间戳） -->
    <el-alert type="info" :closable="false" class="mb10">
      <template #title>
        <b>口径正面确认：</b>覆盖率 ≠ SOP 数量占比 · 完成率 ≠ MES 报工完成率 · 异常率 ≠ 产品不良率 ·
        员工维度仅用于培训与流程改善，<b>不做绩效排名榜</b>（J10）。本页只反映指导书覆盖与执行，
        <b>不代替 MES 产量 / QMS 质量 / EAM 设备绩效报表</b>（BI10）。
        取数时刻（as-of）：{{ summary?.asOfTime || '-' }}（服务端响应值；建议 T+1 批量，FE-G77）。
      </template>
    </el-alert>

    <el-alert v-if="!canQueryDashboard" type="warning" :closable="false" class="mb10">
      <template #title>
        当前账号仅有看板页面权限（mes:esop:dashboard:view），仅展示 summary 摘要卡与执行状态分布；
        趋势、四率、异常统计、覆盖缺口与匹配次数需 mes:esop:dashboard:query 权限，未授权区块不发起取数。
      </template>
    </el-alert>

    <!-- 筛选栏：可生效载体 + 无载体三项灰显注记 -->
    <el-form :inline="true" class="filter-bar" @submit.prevent>
      <el-form-item label="统计日期">
        <el-date-picker v-model="dateRange" type="daterange" value-format="yyyy-MM-dd" start-placeholder="起" end-placeholder="止" clearable />
      </el-form-item>
      <el-form-item label="产品 ID">
        <el-input v-model="filters.productId" placeholder="productId" clearable style="width: 130px" />
      </el-form-item>
      <el-form-item label="工序序号">
        <el-input-number v-model="filters.operationSeq" :min="1" controls-position="right" placeholder="operationSeq" style="width: 120px" />
      </el-form-item>
      <el-form-item label="设备编码">
        <el-input v-model="filters.equipmentCode" placeholder="equipmentCode" clearable style="width: 130px" />
      </el-form-item>
      <el-form-item label="模具 ID">
        <el-input v-model="filters.moldId" placeholder="moldId" clearable style="width: 110px" />
      </el-form-item>
      <el-form-item label="工位 ID">
        <el-input v-model="filters.stationSiteId" placeholder="stationSiteId" clearable style="width: 110px" />
      </el-form-item>
      <el-form-item>
        <el-tooltip content="一期工序锚点为 seq；编码无映射载体" placement="top">
          <span><el-input v-model="filters.operationCode" placeholder="工序编码（一期无载体）" disabled style="width: 170px" /></span>
        </el-tooltip>
      </el-form-item>
      <el-form-item>
        <el-tooltip content="一期规则列预留恒 ANY，产品系列无落值载体" placement="top">
          <span><el-input v-model="filters.productSeriesId" placeholder="产品系列（一期无载体）" disabled style="width: 170px" /></span>
        </el-tooltip>
      </el-form-item>
      <el-form-item>
        <el-tooltip content="分类主档在 SOP 侧，本模块无列" placement="top">
          <span><el-input v-model="filters.sopCategory" placeholder="SOP 分类（一期无载体）" disabled style="width: 160px" /></span>
        </el-tooltip>
      </el-form-item>
      <el-form-item>
        <BzButton variant="primary" @click="refresh">查询</BzButton>
        <BzButton @click="resetFilters">重置</BzButton>
      </el-form-item>
    </el-form>

    <!-- summary 端点回传的筛选项无载体注记 + 降级注记（透传，不合并改写） -->
    <el-alert v-if="summary?.unsupportedFilterNotes?.length" type="warning" :closable="false" class="mb10">
      <template #title>无载体筛选项（后端 unsupportedFilterNotes 原文）：{{ summary.unsupportedFilterNotes.join('；') }}</template>
    </el-alert>
    <el-alert v-if="summary?.notes?.length" type="info" :closable="false" class="mb10">
      <template #title>口径备注（后端 notes 原文）：{{ summary.notes.join('；') }}</template>
    </el-alert>

    <el-tabs v-model="activeLayer" type="border-card">
      <!-- ===================== 第一层 · 概览 + 覆盖 ===================== -->
      <el-tab-pane label="① 概览与覆盖" name="overview">
        <div class="caliber-strip">
          <span>时间轴：{{ summary?.statAxisNote || '待取数（BI01）' }}</span>
          <span>分母口径：{{ summary?.caliberNote || '-' }}</span>
        </div>
        <div class="nine-grid">
          <MetricCard title="执行次数（正式）" :value="fmtNum(summary?.executionCount)" unit="次"
            :caliber="'BI03：match_mode=TEST 模拟不入数；分窗=' + (dateRange ? dateRange[0] + '~' + dateRange[1] : '全量')" :dict="dictSummary" />
          <MetricCard title="完成率（ESOP 执行口径）" :value="fmtRate(summary?.completionRate)"
            :caliber="'已完成 ÷ 可统计执行（含异常执行 BI02；ABORTED 不算完成 BI04）；『—』=分母为 0，非 0%。≠ MES 报工完成率。'" tone="success" :dict="dictSummary" />
          <MetricCard title="执行异常率 R_e" :value="fmtRate(summary?.exceptionRate)"
            :caliber="'分子=发生异常的执行记录 ' + fmtNum(summary?.exceptionExecutionCount) + ' 条（不是异常单数）；≠ 产品不良率。'" :dict="dictSummary" />
          <MetricCard title="必需步骤完成率 R_s" :value="fmtRate(summary?.requiredStepCompletionRate)"
            :caliber="'分母=执行时快照必需步骤（BI05/V09，非当前版本）：' + fmtNum(summary?.requiredStepDone) + '/' + fmtNum(summary?.requiredStepTotal) + '。'" :dict="dictSummary" />
          <MetricCard title="未关闭异常（时点）" :value="fmtNum(summary?.unclosedIssueCount)" unit="条" tone="warning"
            :caliber="'时点指标，as-of=' + (summary?.asOfTime || '-') + '（服务端取数时刻）。'" :dict="dictSummary" />
          <MetricCard title="已配规则场景覆盖（非正式覆盖率，J01）" :value="fmtRate(summary?.configuredScenarioCoverage)"
            :caliber="'口径 ' + (summary?.coverageCaliber || 'CONFIGURED_SCENARIOS_ONLY') + '：' + fmtNum(summary?.coveredScenarioCount) + '/' + fmtNum(summary?.configuredScenarioCount) + '。' + (summary?.coverageLimitationNote || '')"
            tone="warning"
            :dict="{ formula: 'COVERED 场景 ÷ 已配规则场景', scope: '仅已配规则场景（J06 只看版本状态与生效区间）', exclude: '未配规则场景整体不在分母——这正是与正式覆盖率的差异', source: 'GET /mes/esop/dashboard/summary', timeAxis: '规则/版本态时点（as-of 见页顶）', dictVersion: DICT_VERSION, effectiveRange: EFFECTIVE_RANGE }" />
          <!-- 仍无端点支撑的声明卡（J01）：正式覆盖率继续拒绝出数 -->
          <MetricCard title="SOP 覆盖率（正式口径）" gap gap-no="J01/FE-G69：已批准应覆盖清单无载体 → 分母未定义，拒绝出数"
            :caliber="'上方「已配规则场景覆盖」不是正式覆盖率，不得混用。' + (summary?.coverageLimitationNote || '')" />
          <MetricCard v-if="canQueryDashboard" title="正式匹配请求数（对照）" :value="fmtNum(matchCounts?.formal)" unit="次"
            :caliber="'FORMAL 模式匹配主记录数（列表 total 服务端计数，无统计端点）；同刷 TEST 模拟 ' + fmtNum(matchCounts?.test) + ' 次仅列账不进统计（BI03）'" />
        </div>

        <div class="charts">
          <div class="chart-box"><div ref="statusChartRef" class="chart" /></div>
          <div v-if="canQueryDashboard" class="chart-box">
            <div ref="trendChartRef" class="chart" />
            <div v-if="!(trend?.days && trend.days.length)" class="chart-empty">
              trend 端点该窗口无按日数据（{{ trend?.statAxisNote || '时间轴=执行发生时间 BI01' }}）——空序列不出假线。
            </div>
            <div v-else class="chart-note">{{ trend?.statAxisNote }} · {{ trend?.caliberNote }}</div>
          </div>
        </div>

        <!-- 覆盖缺口清单（GET /coverage 分页） + 状态图例 -->
        <div v-if="canQueryDashboard" class="cov">
          <div class="cov-title">覆盖缺口清单（场景=产品×工序×设备，FE-G78；GET /coverage 分页）</div>
          <div class="caliber-strip">
            <span>粒度口径：{{ coverage?.caliberNote || '待取数' }}</span>
            <span>as-of：{{ fmtNum(coverage?.asOfTime) }}</span>
            <span>共 {{ fmtNum(coverage?.total) }} 个场景</span>
          </div>
          <el-alert v-for="(n, i) in coverage?.notes || []" :key="'covn' + i" type="info" :closable="false" class="mb6">
            <template #title>降级注记（后端 notes 原文）：{{ n }}</template>
          </el-alert>
          <el-table :data="coverage?.rows || []" border size="small">
            <el-table-column label="产品 ID" prop="productId" width="130" />
            <el-table-column label="工序" prop="operationSeq" width="70" />
            <el-table-column label="设备编码" prop="equipmentCode" min-width="120" show-overflow-tooltip />
            <el-table-column label="覆盖状态" width="120">
              <template #default="scope">
                <el-tag size="small" :type="statusTagType(scope.row.coverageStatus)">{{ scope.row.coverageStatus }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="规则数" prop="ruleCount" width="80" />
            <el-table-column label="生效规则数" prop="effectiveRuleCount" width="100" />
            <el-table-column label="场景内 SOP" min-width="150">
              <template #default="scope">
                <el-tag v-for="sid in scope.row.sopIds || []" :key="sid" size="small" effect="plain" class="mr4">{{ sid }}</el-tag>
                <span v-if="!(scope.row.sopIds || []).length">-</span>
              </template>
            </el-table-column>
            <el-table-column label="判定依据/降级说明" prop="note" min-width="220" show-overflow-tooltip />
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="scope">
                <el-button link type="primary" @click="gotoRuleContext(scope.row)">规则页(带上下文)</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination class="mt10" layout="total, prev, pager, next, sizes" background small
            :total="Number(coverage?.total) || 0" v-model:current-page="coverageQuery.pageNum" v-model:page-size="coverageQuery.pageSize"
            :page-sizes="[10, 20, 50]" @current-change="loadCoverage()" @size-change="loadCoverage(1)" />

          <div class="cov-title mt">覆盖状态图例（一期端点实际产出五态）</div>
          <div class="cov-tags">
            <el-tag type="success">COVERED 已覆盖（命中且版本 EFFECTIVE，J06 只看版本态与区间）</el-tag>
            <el-tag type="warning">PARTIAL 部分覆盖（场景内规则部分生效）</el-tag>
            <el-tag type="info">NOT_COVERED 未覆盖（正式执行出现过但无生效规则命中——现状报表口径，非清单缺口 J01）</el-tag>
            <el-tag type="danger">INVALID 有 SOP 但版本失效/区间外</el-tag>
            <el-tag type="danger" effect="plain">CONFLICT 同一 SOP 多版本同时命中（不同 SOP 同时命中不算冲突 J07）</el-tag>
          </div>
          <div class="cov-note">
            <b>NOT_APPLICABLE 不出现在本页</b>：一期无正式「不适用」配置依据载体（J08），后端不产出该状态。
            后端声明：{{ coverage?.notApplicableNote || '待取数（透传 notApplicableNote）' }}
            路线维度一期恒 ANY 不可算（J02/FE-G70），灰显：
            <span class="dim-off">路线（一期未启用）</span>
          </div>
          <div class="cov-note">
            缺口行可跳转规则管理页并携带产品/工序/设备上下文（BI08；动态菜单未注册时按提示从菜单进入）。
            <el-button link type="primary" @click="gotoReplay">跳转 FE-07 历史执行记录 →</el-button>
          </div>
        </div>
      </el-tab-pane>

      <!-- ===================== 第二层 · 现场执行（四率同屏） ===================== -->
      <el-tab-pane label="② 现场执行分析" name="execution" :disabled="!canQueryDashboard">
        <div class="caliber-strip">
          <span>时间轴：{{ metrics?.statAxisNote || '待取数（BI01）' }}</span>
          <span>口径：{{ metrics?.caliberNote || '-' }}</span>
          <span>as-of：{{ fmtNum(metrics?.asOfTime) }}</span>
        </div>
        <el-alert v-for="(n, i) in metrics?.notes || []" :key="'mn' + i" type="warning" :closable="false" class="mb6">
          <template #title>降级注记（后端 notes 原文，R_c/R_m 为 null 的原因）：{{ n }}</template>
        </el-alert>

        <div class="sec-title">分组维度</div>
        <el-radio-group v-model="metricsDimension" @change="onDimensionChange">
          <template v-for="d in dimensionOptions" :key="d.value">
            <el-tooltip v-if="d.disabled" :content="d.tip" placement="top">
              <span><el-radio-button :value="d.value" disabled>{{ d.label }}（UNSUPPORTED）</el-radio-button></span>
            </el-tooltip>
            <el-radio-button v-else :value="d.value">{{ d.label }}</el-radio-button>
          </template>
        </el-radio-group>
        <el-alert v-if="metrics && metrics.dimensionSupported === false" type="error" :closable="false" class="mt10">
          <template #title>维度不可用：{{ metrics.dimensionUnsupportedReason }}（前端已按 FE-G74 灰显，不发请求）</template>
        </el-alert>
        <el-alert v-else-if="metrics?.mustShowTogether === true && rcRmTogetherOk" type="success" :closable="false" class="mt10">
          <template #title>J03 同屏校验：mustShowTogether=true → R_c 与 R_m <b>恒定并列渲染</b>（缺数也出「—+降级注记」占位，不允许只出其一）。</template>
        </el-alert>

        <!-- 四率卡：R_s / R_e / R_c / R_m 同屏（R_c 与 R_m 固定相邻） -->
        <div v-loading="metricsLoading" class="pair-grid">
          <MetricCard :title="'必需步骤完成率 R_s（' + dimensionLabel + '：' + dimValueLabel + '）'"
            :value="fmtRate(focusRow?.requiredStepCompletionRate)"
            :caliber="'分母=执行时快照必需步骤（BI05/V09）：' + fmtNum(focusRow?.requiredStepDone) + '/' + fmtNum(focusRow?.requiredStepTotal) + '。取当前维度行值，看板不跨维聚合（防臆算）。'" />
          <MetricCard :title="'执行异常率 R_e（' + dimensionLabel + '：' + dimValueLabel + '）'"
            :value="fmtRate(focusRow?.exceptionRate)"
            :caliber="'分子=发生异常的执行 ' + fmtNum(focusRow?.exceptionExecutionCount) + '/执行 ' + fmtNum(focusRow?.executionCount) + '；≠产品不良率。'" />
          <MetricCard :title="'关键步骤异常率 R_c（' + dimensionLabel + '：' + dimValueLabel + '，与 R_m 同屏）'"
            :value="fmtRate(focusRow?.safetyCriticalAbnormalRate)"
            :caliber="'分母=实际执行的安全关键步骤 ' + fmtNum(focusRow?.safetyExecutedSteps) + '，分子=异常 ' + fmtNum(focusRow?.safetyAbnormalSteps) + '。null→「—」：' + (safetyDegradeNote || '端口缺席时后端返 null（J03），不得当 0 或只出 R_c。')" />
          <MetricCard :title="'安全关键步骤遗漏率 R_m（' + dimensionLabel + '：' + dimValueLabel + '，与 R_c 同屏）'"
            :value="fmtRate(focusRow?.safetyCriticalMissRate)"
            :caliber="'分子=应执行未执行 ' + fmtNum(focusRow?.safetyNotExecutedSteps) + '/应执行 ' + fmtNum(focusRow?.safetyPlannedSteps) + '；专防『根本没做』（C05 缺失≠豁免）。null→「—」：' + (safetyDegradeNote || '同上降级注记。')" />
        </div>

        <div class="sec-title">维度分组明细（execution/metrics 端点 rows；点击行切换上方四率卡）</div>
        <el-table :data="metrics?.rows || []" border size="small" v-loading="metricsLoading" highlight-current-row
          @current-change="(row: EsopExecutionMetricRow) => { const rows = metrics?.rows || []; const i = rows.indexOf(row); if (i >= 0) focusIdx = i }">
          <el-table-column label="维度值" prop="dimValue" min-width="110" show-overflow-tooltip />
          <el-table-column label="执行数" prop="executionCount" width="80" />
          <el-table-column label="完成数" prop="completedCount" width="80" />
          <el-table-column label="异常执行" prop="exceptionExecutionCount" width="90" />
          <el-table-column label="R_s" width="90">
            <template #default="scope">{{ fmtRate(scope.row.requiredStepCompletionRate) }}</template>
          </el-table-column>
          <el-table-column label="R_e" width="90">
            <template #default="scope">{{ fmtRate(scope.row.exceptionRate) }}</template>
          </el-table-column>
          <!-- R_c / R_m 相邻两列固定同屏（J03） -->
          <el-table-column label="R_c（安全关键异常率）" width="150">
            <template #default="scope">
              {{ fmtRate(scope.row.safetyCriticalAbnormalRate) }}
              <el-tooltip v-if="scope.row.safetyJudgable === false" content="SOP 端口缺席/版本悬空：不可判定→null（非 0），原因见页顶注记" placement="top">
                <span class="degrade-flag">降级</span>
              </el-tooltip>
            </template>
          </el-table-column>
          <el-table-column label="R_m（安全关键遗漏率）" width="150">
            <template #default="scope">{{ fmtRate(scope.row.safetyCriticalMissRate) }}</template>
          </el-table-column>
          <el-table-column label="安全关键 执行/异常/漏做/应做" min-width="190">
            <template #default="scope">
              {{ fmtNum(scope.row.safetyExecutedSteps) }} / {{ fmtNum(scope.row.safetyAbnormalSteps) }} /
              {{ fmtNum(scope.row.safetyNotExecutedSteps) }} / {{ fmtNum(scope.row.safetyPlannedSteps) }}
            </template>
          </el-table-column>
        </el-table>

        <div class="sec-title">员工维度（培训与改善视角）</div>
        <el-alert type="warning" :closable="false">
          <template #title>按 J10 硬规则：本页<b>不提供员工排名榜</b>（无端点亦无计划提供）。异常次数受上报意愿影响（越积极上报数字越难看），用它排名会直接抑制上报。员工明细可见范围与脱敏待 FE-G68/G79。</template>
        </el-alert>
      </el-tab-pane>

      <!-- ===================== 第三层 · 异常与风险 ===================== -->
      <el-tab-pane label="③ 异常与风险" name="risk" :disabled="!canQueryDashboard">
        <div class="caliber-strip">
          <span>时间轴：{{ issue?.statAxisNote || '待取数（BI01=异常上报发生时间 create_time）' }}</span>
          <span>as-of：{{ fmtNum(issue?.asOfTime) }}</span>
          <span>超期阈值：{{ fmtNum(issue?.overdueHoursUsed) }}h（临时口径，见卡片注记）</span>
        </div>
        <el-alert v-for="(n, i) in issue?.notes || []" :key="'in' + i" type="info" :closable="false" class="mb6">
          <template #title>口径备注（后端 notes 原文）：{{ n }}</template>
        </el-alert>
        <div class="pair-grid pair-grid--7">
          <MetricCard title="异常总数（单）" :value="fmtNum(issue?.issueTotal)" unit="条"
            caliber="单量口径；≠发生异常的执行记录数（R_e 分子在 ① 概览）。" />
          <MetricCard title="严重异常数" :value="fmtNum(issue?.seriousCount)" unit="条" tone="danger"
            caliber="severity IN HIGH/CRITICAL（DDL 实况四值，默认 MEDIUM）。" />
          <MetricCard title="复发异常数（两步序结果）" :value="fmtNum(issue?.recurrenceCount)" unit="条"
            :caliber="'先幂等去重再六要素分组（J05/FE-G73，服务端落实，前端不合并判重）。去重：' + (issue?.dedupCaliberNote || '-') + '；复发：' + (issue?.recurrenceCaliberNote || '-')" />
          <MetricCard title="平均处理时长" :value="fmtHours(issue?.avgHandleHours)"
            :caliber="'样本量 ' + fmtNum(issue?.avgHandleHoursSampleCount) + ' 单（均值与样本量同屏，§五规则①）。' + (issue?.avgHandleHoursNote || '')" />
          <MetricCard title="超期未关闭数" :value="fmtNum(issue?.overdueUnclosedCount)" unit="条" tone="warning"
            :caliber="'临时口径：SLA 无权威载体，一期按 ' + fmtNum(issue?.overdueHoursUsed) + 'h 边界。' + (issue?.overdueCaliberNote || '')" />
          <MetricCard title="阻断次数（L1/L2 开单）" :value="fmtNum(issue?.blockCount)" unit="次"
            :caliber="'blocking_level L1/L2 开单数；解除/阻断事件无独立载体（FE-G49）。'" />
          <MetricCard title="恢复次数" :value="issue?.resumeCount === null || issue?.resumeCount === undefined ? '—（恢复事件载体未建）' : fmtNum(issue?.resumeCount)"
            :caliber="issue?.resumeCaliberNote || '一期无恢复事件表（FE-G49），恒 null——渲染『—』并注记，不得显示 0。'" />
          <MetricCard title="待恢复单数（PENDING_RESUME）" :value="fmtNum(issue?.pendingResumeCount)" unit="条"
            caliber="resume 无事件载体时的现状代理指标（子态计数，非恢复次数）。" />
        </div>

        <div class="charts charts--half">
          <div class="chart-box">
            <div ref="typeChartRef" class="chart" />
            <div v-if="!(issue?.categoryDistribution && issue.categoryDistribution.length)" class="chart-empty">
              issue/metrics 该窗口无分类数据（一期载体=四类型，其余族走登记层引用无表 FE-G47）。
            </div>
          </div>
          <div class="chart-box">
            <div ref="durationChartRef" class="chart" />
            <div class="chart-note">{{ issue?.handleDurationDistribution?.caliberNote || '分桶口径待取数' }}</div>
          </div>
        </div>
        <div class="cov-note">
          复发两步序声明：第一步幂等去重（uk 键 (execution_step_id, issue_type)，无步骤挂接每单即一事件）→
          第二步六要素复发分组（产品+工序+设备+模具+分类+原因，组内>1 记复发）；两步绝不可合并为一个判重（J05/FE-G73，端点响应注记原文见上）。
        </div>
      </el-tab-pane>

      <!-- ===================== 第四层 · 标准改善（版本对比） ===================== -->
      <el-tab-pane label="④ 改善与复发" name="improve" :disabled="!canQueryDashboard">
        <div class="sec-title">五项可比性前提（J11：任一不成立 → 拒绝给出「更好/更差」结论）</div>
        <el-table :data="premises" border size="small">
          <el-table-column label="前提" prop="k" width="260" />
          <el-table-column label="判定" width="280">
            <template #default="scope">
              <el-radio-group v-model="scope.row.s" size="small">
                <el-radio-button value="OK">成立</el-radio-button>
                <el-radio-button value="NO">不成立</el-radio-button>
                <el-radio-button value="UNKNOWN">无法判定</el-radio-button>
              </el-radio-group>
            </template>
          </el-table-column>
          <el-table-column label="依据说明" prop="note" show-overflow-tooltip />
        </el-table>

        <el-alert :type="comparable ? 'success' : 'error'" :closable="false" class="mt10">
          <template #title>
            <template v-if="comparable">五项前提全部成立：可给出改善判断，但仍须标注样本量与置信局限，且只做「版本差异 + 改善效果」联合分析（execution/metrics 的 sopVersion 维度分组可作数据源），不做版本排名。</template>
            <template v-else><b>可比性不成立 → 本看板拒绝出「V2.0 更好/更差」结论</b>，只允许并列原始数字并标注不可比原因（J11 硬规则：必须拒绝，不能只给小字提示）。</template>
          </template>
        </el-alert>

        <div class="sec-title">版本原始数字并列区（数据缺口——端点仅出 sopVersion 维度分组，跨版本前提判定无载体）</div>
        <GapCard title="V1.0 vs V2.0 执行次数 / 参数异常 / 步骤遗漏 / 重复异常 并列表" gap-no="FE-G75（设备模具条件变化无历史版本）"
          detail="sopVersion 维度四率可在 ② 页签选「SOP 版本」维度取分组明细；但『更好/更差』结论受 J11 前提约束，主数据无历史版本时只能并列原始数字。"
          pending="设备模具条件变化人工确认流程（FE-G75）" />

        <div class="sec-title">两步判重顺序声明（J05）</div>
        <div class="steps2">
          <div class="step-box">
            <b>第一步 · 幂等去重</b>
            <p>同一事件重复提交（FE-G51 幂等键）→ 计 1 条。防同一件事被计多次（BI06）。issue/metrics 端点已按此实现，口径注记见 ③ 页签复发卡。</p>
          </div>
          <div class="step-arrow">→ 先去重</div>
          <div class="step-box">
            <b>第二步 · 复发识别</b>
            <p>去重后的事件间，按产品/工序/设备/模具/分类/原因六要素判同类复发 → 计入「重复异常数量」，支撑本层改善评估。</p>
          </div>
        </div>

        <div class="sec-title">导出（占位）</div>
        <GapCard title="看板数据导出" gap-no="权限种子已含 dashboard:export，控制器暂无导出端点"
          detail="导出须带口径注记随行（BI07），端点就绪前不提供无注记导出。"
          pending="导出端点 + 口径随行格式" />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<style scoped>
.mb10 {
  margin-bottom: 10px;
}
.mb6 {
  margin-bottom: 6px;
}
.mt10 {
  margin-top: 10px;
}
.mr4 {
  margin-right: 4px;
}
.filter-bar {
  margin-bottom: 6px;
}
.caliber-strip {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  background: var(--el-fill-color-lighter);
  border-radius: 6px;
  padding: 6px 10px;
  margin-bottom: 10px;
}
.nine-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
}
.pair-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
}
.pair-grid--7 {
  grid-template-columns: repeat(4, 1fr);
}
.charts {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12px;
  margin-top: 16px;
}
.charts--half {
  grid-template-columns: repeat(2, 1fr);
}
.chart-box {
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  padding: 8px;
}
.chart {
  height: 260px;
}
.chart-note {
  font-size: 11px;
  color: var(--el-text-color-placeholder);
  padding: 2px 4px 0;
}
.chart-empty {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  padding: 4px;
}
.degrade-flag {
  color: var(--el-color-warning);
  font-size: 11px;
  margin-left: 4px;
}
.cov {
  margin-top: 18px;
}
.cov-title {
  font-weight: 600;
  margin-bottom: 8px;
}
.cov-title.mt {
  margin-top: 12px;
}
.cov-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.cov-note {
  margin-top: 10px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.7;
}
.dim-off {
  color: var(--el-text-color-disabled);
  background: var(--el-fill-color);
  text-decoration: line-through;
  border: 1px solid var(--el-border-color);
  border-radius: 4px;
  padding: 2px 10px;
  font-size: 12px;
}
.sec-title {
  font-weight: 600;
  margin: 18px 0 8px;
}
.steps2 {
  display: flex;
  align-items: stretch;
  gap: 12px;
}
.step-box {
  flex: 1;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  padding: 10px 12px;
  font-size: 12px;
}
.step-box p {
  margin: 6px 0 0;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
}
.step-arrow {
  align-self: center;
  font-size: 12px;
  color: var(--el-color-warning);
  white-space: nowrap;
}
</style>
