<script setup lang="ts" name="MesEsopDashboard">
/**
 * FE-08 统计分析与管理看板 —— 四层分析页签 + 九指标卡 + 图表区
 *
 * 一期取数现实（写进 UI，不藏）：后端【无统计端点】，本看板仅用既有分页列表接口的服务端 total 取
 * 「记录数」类计数（一次带过滤的分页查询 = 一个数），其余比率/趋势/分组聚合一律【数据缺口占位卡】，
 * 不做前端 rows 聚合臆算。覆盖率分母（应覆盖场景清单）无权威载体（J01/FE-G69）→ 显示「待批准清单（分母未定义）」，
 * 绝不用「已配规则场景」冒充分母算出近 100%。
 *
 * 四条正面确认上屏：覆盖率≠SOP 数量占比 · 完成率≠MES 报工完成率 · 异常率≠产品不良率 · 员工维度禁绩效排名（无排名榜）。
 * R_c 与 R_m 必须同屏（J03/FE-G71）；路线维度一期不可算置灰（J02）；幂等去重与复发识别分开呈现（J05）；
 * 版本可比性任一前提不成立 → 拒绝出结论（J11）。
 */
import * as echarts from 'echarts'
import { dashboardFetchCounters, type DashCounters } from '@/api/mes/esop/dashboard'
import MetricCard from './components/MetricCard.vue'
import GapCard from '../replay/components/GapCard.vue'

const router = useRouter()

const activeLayer = ref('overview')
const loading = ref(false)
const counters = ref<DashCounters>()

/** 口径版本号 + 生效区间（BI07/J12：字典先文档化，FE-G76） */
const DICT_VERSION = 'esop-dash-v0.1'
const EFFECTIVE_RANGE = '2026-12-28 起（首版口径，历史数据按当时口径解释 FE-T76）'

const issueTypeLabels: Record<string, string> = {
  CONTENT_ERROR: 'SOP 内容错误',
  NOT_MATCH_REALITY: '与现场不符',
  MISSING_STEP: '步骤缺失',
  UNCLEAR: '描述不清',
}

async function refresh() {
  loading.value = true
  try {
    counters.value = await dashboardFetchCounters()
    await nextTick()
    renderCharts()
  } finally {
    loading.value = false
  }
}

// ---------- 图表（只渲染服务端计数，缺数据系列的图不画假线） ----------
const statusChartRef = ref<HTMLElement>()
const typeChartRef = ref<HTMLElement>()
let c1: echarts.ECharts | undefined
let c2: echarts.ECharts | undefined

function renderCharts() {
  const c = counters.value
  if (!c) return
  if (statusChartRef.value) {
    c1?.dispose()
    c1 = echarts.init(statusChartRef.value)
    c1.setOption({
      title: { text: '执行状态分布（记录数，时间轴=执行开始时间归属未启用：当前为全量时点计数）', left: 'center', textStyle: { fontSize: 12 } },
      tooltip: { trigger: 'item' },
      series: [
        {
          type: 'pie',
          radius: ['40%', '65%'],
          label: { formatter: '{b}: {c}' },
          data: [
            { name: '完成', value: c.execCompleted },
            { name: '未完成 IN_PROGRESS', value: c.execInProgress },
            { name: '异常中止', value: c.execAborted },
            { name: '被阻断', value: c.execSuspended },
          ],
        },
      ],
    })
  }
  if (typeChartRef.value) {
    c2?.dispose()
    c2 = echarts.init(typeChartRef.value)
    c2.setOption({
      title: { text: '异常类型分布（异常单条数；一单一类；时间轴=单据创建时间）', left: 'center', textStyle: { fontSize: 12 } },
      tooltip: { trigger: 'axis' },
      grid: { left: 40, right: 20, bottom: 30, top: 50 },
      xAxis: { type: 'category', data: Object.keys(c.issueByType).map((k) => issueTypeLabels[k] || k) },
      yAxis: { type: 'value', minInterval: 1 },
      series: [{ type: 'bar', data: Object.values(c.issueByType), itemStyle: { color: '#e6a23c' }, barMaxWidth: 40 }],
    })
  }
}

onMounted(() => {
  refresh()
  const onResize = () => { c1?.resize(); c2?.resize() }
  window.addEventListener('resize', onResize)
  onUnmounted(() => window.removeEventListener('resize', onResize))
})

// ---------- 概览：九指标卡 ----------
const pct = (a?: number, b?: number) => (b ? (((a || 0) / b) * 100).toFixed(1) + '%' : '-')

const dictExec = {
  formula: 'count(mes_esop_execution)',
  scope: 'ESOP 执行主记录全量',
  exclude: '管理端模拟与作废（定义待 FE-G72 冻结；execution 表当前天然只含正式打开的执行）',
  source: 'GET /mes/esop/execution/list 分页 total',
  timeAxis: '未加时间过滤（日期范围条件无服务端支持，标注而非隐藏）',
  dictVersion: DICT_VERSION,
  effectiveRange: EFFECTIVE_RANGE,
}

// ---------- 改善与复发：五项可比性前提（J11） ----------
type PremiseState = 'OK' | 'NO' | 'UNKNOWN'
const premises = ref<Array<{ k: string; s: PremiseState; note: string }>>([
  { k: '适用产品是否一致', s: 'UNKNOWN', note: '需人工/端点核对，一期无自动判定' },
  { k: '生产批次与执行次数是否可比', s: 'UNKNOWN', note: '版本级执行数聚合无端点' },
  { k: '设备模具条件是否变化', s: 'UNKNOWN', note: '主数据无历史版本（FE-G59/G75），只能人工确认' },
  { k: '异常定义是否变化', s: 'UNKNOWN', note: '异常字典版本化未落地' },
  { k: '统计时间窗口是否一致', s: 'UNKNOWN', note: '时间过滤端点缺失' },
])
const comparable = computed(() => premises.value.every((p: { s: PremiseState }) => p.s === 'OK'))

function gotoReplay() {
  router.push('/mes-esop/replay').catch(() => {})
}
</script>

<template>
  <div class="app-container esop-dash" v-loading="loading">
    <!-- 四条正面确认 + 边界横幅 -->
    <el-alert type="info" :closable="false" class="mb10">
      <template #title>
        <b>口径正面确认：</b>覆盖率 ≠ SOP 数量占比 · 完成率 ≠ MES 报工完成率 · 异常率 ≠ 产品不良率 ·
        员工维度仅用于培训与流程改善，<b>不做绩效排名榜</b>（J10）。本页只反映指导书覆盖与执行，
        <b>不代替 MES 产量 / QMS 质量 / EAM 设备绩效报表</b>（BI10）。
        取数刷新时刻：{{ counters?.fetchedAt ? counters.fetchedAt.replace('T', ' ').slice(0, 19) : '-' }}（建议 T+1 批量，FE-G77）。
      </template>
    </el-alert>

    <el-tabs v-model="activeLayer" type="border-card">
      <!-- ===================== 第一层 · 概览 + 覆盖 ===================== -->
      <el-tab-pane label="① 概览与覆盖" name="overview">
        <div class="nine-grid">
          <MetricCard title="应覆盖范围（应覆盖场景清单）" gap gap-no="待批准清单（分母未定义，J01/FE-G69）"
            caliber="C09：分母必须来自已批准清单，不得以数据库当前行数替代；无清单则覆盖率不可信，UI 拒绝出数。"
            :dict="{ formula: '已批准场景清单行数', scope: '产品×工序×设备×模具×工位（粒度上限待 FE-G78）', exclude: 'NOT_APPLICABLE 须逐条有正式依据（J08）', source: '清单载体未建', timeAxis: '清单版本快照', dictVersion: DICT_VERSION, effectiveRange: EFFECTIVE_RANGE }" />
          <MetricCard title="有效覆盖范围" gap gap-no="依赖应覆盖清单 + 版本 EFFECTIVE 判定端点"
            caliber="有效 = 命中且版本 EFFECTIVE 并在生效区间（J06 INVALID 只看版本态不看主档）。" />
          <MetricCard title="SOP 覆盖率" gap gap-no="分母未定义 → 不出正式覆盖率"
            caliber="禁止用『已配规则场景』冒充分母（那样天然接近 100%，把没配规则的场景整体漏掉）。可出数前仅展示下方已配置口径的对照信息。"
            :dict="{ formula: '有效覆盖场景 ÷ 应覆盖场景', scope: '已批准清单内场景', exclude: 'NOT_APPLICABLE（有依据）', source: '待清单载体', timeAxis: '时点', dictVersion: DICT_VERSION, effectiveRange: EFFECTIVE_RANGE }" />
          <MetricCard title="执行次数（正式）" :value="counters?.execTotal" unit="次"
            caliber="口径=ESOP 执行主记录数；模拟零进入依赖 match_mode 隔离（BI03/FE-G21），以『正式打开的执行』近似并显式标注。" :dict="dictExec" />
          <MetricCard title="完成率（ESOP 执行口径）"
            :value="counters ? pct(counters.execCompleted, counters.execTotal) : undefined"
            caliber="已完成执行 ÷ 可统计执行（含异常执行，BI02 不排除）；取消≠完成（BI04）；≠ MES 报工完成率。"
            :dict="{ formula: 'execStatus=COMPLETED ÷ 全部执行', scope: '正式执行', exclude: '仅模拟/作废（FE-G72）', source: 'execution/list total 两次计数', timeAxis: '记录态时点计数', dictVersion: DICT_VERSION, effectiveRange: EFFECTIVE_RANGE }" tone="success" />
          <MetricCard title="执行异常率 R_e" gap gap-no="需『发生异常的执行记录数』聚合端点"
            caliber="分子是【执行记录数】不是异常单数；issue/list total 只给单量，前端不得用单量除执行数冒充。≠ 产品不良率。"
            :dict="{ formula: '发生异常的执行 ÷ 有效执行（R_e）', scope: '正式执行', exclude: '模拟/作废', source: '待聚合端点', timeAxis: '发生时间（三选一须明示 BI01）', dictVersion: DICT_VERSION, effectiveRange: EFFECTIVE_RANGE }" />
          <MetricCard title="必需步骤完成率 R_s" gap gap-no="requiredStep 聚合无端点（仅单执行可得）"
            caliber="分母取【当时快照】的应完成必需步骤数，非当前版本（BI05/V09）。"
            :dict="{ formula: '已完成必需步骤 ÷ 应完成必需步骤', scope: '正式执行步骤', exclude: '非必需步骤', source: 'progress 接口逐单值，聚合缺', timeAxis: '完成时间', dictVersion: DICT_VERSION, effectiveRange: EFFECTIVE_RANGE }" />
          <MetricCard title="未关闭异常（时点）" :value="counters?.openIssues" unit="条" tone="warning"
            caliber="OPEN + ACKED + FIXING 三次服务端计数求和；时点指标，取数时刻见页顶刷新时间"
            :dict="{ formula: '按主状态三态计数求和', scope: 'mes_esop_issue', exclude: 'CLOSED', source: 'exception/list total ×3', timeAxis: '查询时点', dictVersion: DICT_VERSION, effectiveRange: EFFECTIVE_RANGE }" />
          <MetricCard title="关键步骤异常率 R_c" gap gap-no="安全关键步骤级聚合无端点（FE-G71）"
            caliber="分母=实际执行的安全关键步骤数——单独看会『越漏做越好看』，必须与右侧 R_m 同屏（本页签两卡固定相邻）。"
            :dict="{ formula: '异常的安全关键步骤 ÷ 实际执行的安全关键步骤', scope: '安全关键步骤', exclude: '未执行步骤（这正是盲区，由 R_m 补）', source: '待端点', timeAxis: '发生时间', dictVersion: DICT_VERSION, effectiveRange: EFFECTIVE_RANGE }" />
          <!-- R_c / R_m 同屏硬规则：本卡与上卡并排成对呈现 -->
          <MetricCard title="安全关键步骤遗漏率 R_m（与 R_c 同屏）" gap gap-no="应执行未执行数无端点（J03/FE-G71）"
            caliber="R_m = 应执行但未执行的安全关键步骤 ÷ 应执行的安全关键步骤；C05 缺失≠豁免，两率不得只出其一。"
            :dict="{ formula: '应执行未执行 ÷ 应执行（安全关键）', scope: '当时快照的安全关键步骤', exclude: '无——漏做必须进分母', source: '待端点', timeAxis: '作业窗口', dictVersion: DICT_VERSION, effectiveRange: EFFECTIVE_RANGE }" />
          <MetricCard title="正式匹配请求数（对照）" :value="counters?.formalMatches" unit="次"
            :caliber="'FORMAL 模式匹配主记录数；同刷 TEST 模拟 ' + (counters?.testMatches ?? '-') + ' 次仅列账不进统计（BI03）'" />
        </div>

        <div class="charts">
          <div class="chart-box"><div ref="statusChartRef" class="chart" /></div>
          <div class="chart-box"><div ref="typeChartRef" class="chart" /></div>
          <div class="chart-box chart-box--gap">
            <GapCard title="执行趋势（完成/异常 双序列折线）" gap-no="无时间序列端点"
              detail="日期范围条件在 execution/list 无服务端过滤，无法按日聚合；拒绝用当前页 rows 画假趋势。"
              pending="后端统计端点（建议 T+1 批量表 FE-G77）" />
          </div>
        </div>

        <!-- 覆盖六状态 + 八维度 -->
        <div class="cov">
          <div class="cov-title">覆盖状态定义（六态，出数前置字典，先于数字）</div>
          <div class="cov-tags">
            <el-tag type="success">COVERED 已覆盖（命中且版本 EFFECTIVE）</el-tag>
            <el-tag type="warning">PARTIAL 部分覆盖</el-tag>
            <el-tag type="info">NOT_COVERED 未覆盖（清单内无命中）</el-tag>
            <el-tag type="danger">INVALID 有 SOP 但版本失效（只看版本态与区间，不看主档 J06）</el-tag>
            <el-tag type="danger" effect="plain">CONFLICT = 同一 SOP 多版本同时命中（不同 SOP 同时命中不算冲突 J07）</el-tag>
            <el-tag type="info" effect="plain">NOT_APPLICABLE 须有正式配置依据（J08）</el-tag>
          </div>
          <div class="cov-title mt">覆盖维度（八维；路线一期灰显）</div>
          <div class="cov-dims">
            <span>产品</span><span>产品系列</span><span>工序</span>
            <el-tooltip content="42 张 routing 表已归档，一期路线恒 ANY；不得出数（J02/FE-G70）" placement="top">
              <span class="dim-off">路线（一期未启用，灰显）</span>
            </el-tooltip>
            <span>设备</span><span>模具</span><span>工位</span><span>时间</span>
          </div>
          <div class="cov-note">
            覆盖缺口清单入口与「产品/工序 → SOP 管理 / 匹配规则管理」跳转依赖各管理页路由与 BI08 数据权限范围，
            统计聚合端点就绪后启用；当前点击仅跳转 FE-07 历史执行记录（原始数据权限内）。
            <el-button link type="primary" @click="gotoReplay">跳转 FE-07 历史执行记录 →</el-button>
          </div>
        </div>
      </el-tab-pane>

      <!-- ===================== 第二层 · 现场执行 ===================== -->
      <el-tab-pane label="② 现场执行分析" name="execution">
        <el-alert type="success" :closable="false" class="mb10">
          <template #title>
            R_c 与 R_m <b>同屏并列</b>（本页签固定成对，缺一即违反 J03）：
            R_c 分母只含实际执行的安全关键步骤——漏做越多数字越好看；R_m 专防「根本没做」。
          </template>
        </el-alert>
        <div class="pair-grid">
          <MetricCard title="关键步骤异常率 R_c" gap gap-no="FE-G71"
            :dict="{ formula: 'R_c=异常安全关键步骤÷实际执行安全关键步骤', scope: '安全关键步骤', exclude: '未执行（盲区→R_m）', source: '待端点', timeAxis: '发生时间', dictVersion: DICT_VERSION, effectiveRange: EFFECTIVE_RANGE }" />
          <MetricCard title="安全关键步骤遗漏率 R_m" gap gap-no="FE-G71"
            :dict="{ formula: 'R_m=应执行未执行÷应执行安全关键步骤', scope: '当时快照', exclude: '无', source: '待端点', timeAxis: '作业窗口', dictVersion: DICT_VERSION, effectiveRange: EFFECTIVE_RANGE }" />
          <MetricCard title="必需步骤完成率 R_s" gap gap-no="聚合端点缺失"
            :dict="{ formula: 'R_s=已完成必需步骤÷应完成必需步骤', scope: '正式执行', exclude: '非必需', source: 'progress 逐单可得，聚合缺', timeAxis: '完成时间', dictVersion: DICT_VERSION, effectiveRange: EFFECTIVE_RANGE }" />
          <MetricCard title="执行异常率 R_e" gap gap-no="聚合端点缺失"
            :dict="{ formula: 'R_e=发生异常的执行÷有效执行', scope: '正式执行', exclude: '模拟/作废（FE-G72）', source: '待端点', timeAxis: '发生时间', dictVersion: DICT_VERSION, effectiveRange: EFFECTIVE_RANGE }" />
        </div>

        <div class="sec-title">六统计维度（产品 · 工序 · 设备 · 模具 · 班组 · SOP 版本）</div>
        <GapCard title="维度分组统计表" gap-no="FE-G74（班组主数据落点未取证→班组维度灰显）"
          detail="各维度分组计数/比率的聚合端点全部缺失；单条执行可在 FE-07 逐单核对，看板不呈现假分组表。"
          pending="统计聚合端点 + 班组权威表取证" />

        <div class="sec-title">员工维度（培训与改善视角）</div>
        <el-alert type="warning" :closable="false">
          <template #title>按 J10 硬规则：本页<b>不提供员工排名榜</b>。异常次数受上报意愿影响（越积极上报数字越难看），用它排名会直接抑制上报。员工明细可见范围与脱敏待 FE-G68/G79。</template>
        </el-alert>
      </el-tab-pane>

      <!-- ===================== 第三层 · 异常与风险 ===================== -->
      <el-tab-pane label="③ 异常与风险" name="risk">
        <div class="pair-grid">
          <MetricCard title="异常总数（单）" :value="counters?.issueTotal" unit="条"
            caliber="时点计数；≠发生异常的执行记录数。" />
          <MetricCard title="严重异常数量" gap gap-no="severity 服务端过滤未启用（selectPage 不含该列）"
            caliber="需后端补 issueSeverity 过滤或聚合。" />
          <MetricCard title="重复上报数（幂等去重）" gap gap-no="FE-G51 幂等键判定史无查询端点"
            caliber="同一事件多次提交→计 1；去重史需专门查询面，与复发是两件事（下卡）。" />
          <MetricCard title="复发异常数（不同时间同类问题）" gap gap-no="FE-G73：先幂等去重、再多维相似判定，两步分离"
            caliber="结合产品/工序/设备/模具/分类/原因六要素；混用会把真实复发当重复提交抹掉。" />
          <MetricCard title="平均处理时长" gap gap-no="时长分布无端点"
            caliber="呈现时须三量同屏：严重程度+样本量+统计口径（防按均值排名逼草率关闭，尤其安全类本就该处理更久）。" />
          <MetricCard title="超期未关闭数量" gap gap-no="超期阈值口径未定义（FE-G47 关联）" />
          <MetricCard title="阻断次数 / 恢复次数" gap gap-no="阻断/解除事件史无载体（FE-G47/G49）" />
        </div>
        <div class="sec-title">异常分类分布</div>
        <el-alert type="info" :closable="false">
          <template #title>异常类型分布柱图（服务端按类型计数，时间轴=单据创建时间）已置于「① 概览与覆盖」图表区，同源不重复渲染；处理时长分布与阻断/恢复次数为数据缺口（FE-G47/G51）。</template>
        </el-alert>
      </el-tab-pane>

      <!-- ===================== 第四层 · 标准改善（版本对比） ===================== -->
      <el-tab-pane label="④ 改善与复发" name="improve">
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
            <template v-if="comparable">五项前提全部成立：可给出改善判断，但仍须标注样本量与置信局限，且只做「版本差异 + 改善效果」联合分析，不做版本排名。</template>
            <template v-else><b>可比性不成立 → 本看板拒绝出「V2.0 更好/更差」结论</b>，只允许并列原始数字并标注不可比原因（J11 硬规则：必须拒绝，不能只给小字提示）。</template>
          </template>
        </el-alert>

        <div class="sec-title">版本原始数字并列区（示例结构；数据缺口——版本级执行/异常聚合无端点）</div>
        <GapCard title="V1.0 vs V2.0 执行次数 / 参数异常 / 步骤遗漏 / 重复异常 并列表" gap-no="FE-G75 + 统计端点"
          detail="execution/list 服务端过滤不含 sopVersionId；原文示例（100 次/12 异常 vs 120 次/5 异常）仅界面演示数据，本稿不上屏为真实数字。执行次数 100→120 时异常绝对数下降可能只是产品/模具换了（原文判断保留）。"
          pending="版本维度聚合端点 + 设备模具条件变化人工确认流程（FE-G75）" />

        <div class="sec-title">两步判重顺序声明（J05）</div>
        <div class="steps2">
          <div class="step-box">
            <b>第一步 · 幂等去重</b>
            <p>同一事件重复提交（FE-G51 幂等键）→ 计 1 条。防同一件事被计多次（BI06）。</p>
          </div>
          <div class="step-arrow">→ 先去重</div>
          <div class="step-box">
            <b>第二步 · 复发识别</b>
            <p>去重后的事件间，按产品/工序/设备/模具/分类/原因六要素判同类复发 → 计入「重复异常数量」，支撑本层改善评估。</p>
          </div>
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<style scoped>
.mb10 {
  margin-bottom: 10px;
}
.mt10 {
  margin-top: 10px;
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
.charts {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
  margin-top: 16px;
}
.chart-box {
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  padding: 8px;
}
.chart {
  height: 260px;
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
.cov-dims {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.cov-dims span {
  border: 1px solid var(--el-border-color);
  border-radius: 4px;
  padding: 2px 10px;
  font-size: 12px;
}
.dim-off {
  color: var(--el-text-color-disabled);
  background: var(--el-fill-color);
  text-decoration: line-through;
}
.cov-note {
  margin-top: 10px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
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
