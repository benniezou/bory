<script setup lang="ts" name="MesEsopReplay">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * FE-07 历史追溯与版本回放 —— 七页面收敛为页签
 *
 * 页面映射：
 * - 执行记录列表   FE-07-01（13 查询条件 + 10 列表字段，K04 状态/完整性双轴）
 * - 执行记录详情   FE-07-02（六 Tab 总览，全程只读 H08）
 * - 匹配历史回放   FE-07-03（视图 A 快照举证 / 视图 B 近似重算，严格分离 K02/K03）
 * - SOP 版本回放   FE-07-04（不可变快照 H02；差异查看待 FE-G07 置灰）
 * - 步骤执行追溯   FE-07-05（11 追溯字段；多次提交明细无端点 → K01 数据缺口横幅）
 * - 参数证据追溯   FE-07-06（标准取当时版本 K08；证据不可用为正常业务态 K06）
 * - 异常处理追溯   FE-07-07（阻断/解除时间与依据；恢复确认无载体 FE-G49）
 *
 * 硬规则上屏：未完成≠执行失败；无异常记录≠作业合格；历史标准不得用现标准重判。
 */
import ExecutionList from './components/ExecutionList.vue'
import ExecutionDetail from './components/ExecutionDetail.vue'
import MatchReplay from './components/MatchReplay.vue'
import SopVersionReplay from './components/SopVersionReplay.vue'
import StepTrace from './components/StepTrace.vue'
import ParamEvidence from './components/ParamEvidence.vue'
import IssueTrace from './components/IssueTrace.vue'
import { checkPermi } from '@/utils/permission'

const activeTab = ref('list')
const canReplayMatch = computed(() => checkPermi(['mes:esop:match:replay', 'mes:esop:replay:query']))

/** 跨页签选中的追溯对象（列表→详情→子页签联动） */
const selectedExecutionId = ref<string>()
const selectedMatchId = ref<string>()
const selectedSopVersionId = ref<string>()
const selectedReportId = ref<string>()
/** 步骤行 → 参数证据页签跳转的锚点 */
const selectedStepId = ref<string>()

function onPickExecution(row: { id: string; matchItemId?: string; sopVersionId?: string; reportId?: string }) {
  selectedExecutionId.value = row.id
  // 注意：execution.matchItemId 是候选项 id，不能当匹配主记录 id 用；
  // 匹配回放入口 = 详情「匹配历史」Tab（按报工找回）或下方手工输入 matchId
  selectedSopVersionId.value = row.sopVersionId
  selectedReportId.value = row.reportId
  activeTab.value = 'detail'
}

/** 独立入口：手工指定匹配主记录 id 进入视图 A */
const manualMatchId = ref('')
function openManualMatch() {
  if (!manualMatchId.value.trim() || !canReplayMatch.value) return
  selectedMatchId.value = manualMatchId.value.trim()
  activeTab.value = 'match'
}

function onPickMatch(matchId: string) {
  selectedMatchId.value = matchId
  activeTab.value = 'match'
}

function onPickVersion(versionId: string) {
  selectedSopVersionId.value = versionId
  activeTab.value = 'sop'
}

function onPickStep(stepId: string, executionId?: string) {
  selectedStepId.value = stepId
  if (executionId) selectedExecutionId.value = executionId
  activeTab.value = 'param'
}

function onPickIssueReport(reportId?: string) {
  selectedReportId.value = reportId
  activeTab.value = 'issue'
}
</script>

<template>
  <div class="app-container esop-replay">
    <!-- 硬规则横幅（K11/K12/K08） -->
    <el-alert type="info" :closable="false" class="rule-banner">
      <template #title>
        <b>追溯三铁律</b>：未完成 ≠ 执行失败（IN_PROGRESS 与 ABORTED 是不同状态）· 没有异常记录 ≠ 作业合格（缺失≠豁免）·
        历史标准不能用现在的标准重判（标准上下限取当时版本快照）。回放全程只读，不产生正式执行记录（H08）。
      </template>
    </el-alert>

    <el-tabs v-model="activeTab" type="border-card">
      <!-- FE-07-01 -->
      <el-tab-pane label="执行记录列表" name="list">
        <ExecutionList @pick="onPickExecution" @pick-issue="onPickIssueReport" />
      </el-tab-pane>

      <!-- FE-07-02 -->
      <el-tab-pane label="执行记录详情" name="detail" :disabled="!selectedExecutionId">
        <ExecutionDetail
          v-if="selectedExecutionId"
          :execution-id="selectedExecutionId"
          @pick-match="onPickMatch"
          @pick-version="onPickVersion"
          @pick-step="onPickStep"
          @pick-issue="onPickIssueReport"
        />
        <el-empty v-else description="请先在「执行记录列表」选择一条执行记录" />
      </el-tab-pane>

      <!-- FE-07-03 -->
      <el-tab-pane label="匹配历史回放" name="match">
        <div v-if="!selectedMatchId" class="manual-entry">
          <span>输入匹配主记录 ID（可从「执行记录列表」页签的匹配历史入口表获取）：</span>
          <template v-if="canReplayMatch">
            <el-input v-model="manualMatchId" placeholder="matchId" style="width: 200px" @keyup.enter="openManualMatch" />
            <BzButton variant="primary" v-hasPermi="['mes:esop:match:replay', 'mes:esop:replay:query']" @click="openManualMatch">进入视图 A</BzButton>
          </template>
          <el-alert v-else type="warning" :closable="false" title="当前账号缺少匹配回放权限（mes:esop:match:replay / mes:esop:replay:query），不提供手工入口。" />
        </div>
        <MatchReplay v-else-if="canReplayMatch" :match-id="selectedMatchId" @pick-version="onPickVersion" />
        <el-alert v-else type="warning" :closable="false" title="当前账号缺少匹配快照回放权限（mes:esop:match:replay / mes:esop:replay:query），未加载视图 A 快照。" />
      </el-tab-pane>

      <!-- FE-07-04 -->
      <el-tab-pane label="SOP 版本回放" name="sop" :disabled="!selectedSopVersionId">
        <SopVersionReplay v-if="selectedSopVersionId" :version-id="selectedSopVersionId" />
        <el-empty v-else description="请先选择要回放的 SOP 版本（当时版本，不自动替换为最新版）" />
      </el-tab-pane>

      <!-- FE-07-05 -->
      <el-tab-pane label="步骤执行追溯" name="step" :disabled="!selectedExecutionId">
        <StepTrace v-if="selectedExecutionId" :execution-id="selectedExecutionId" @pick-param="onPickStep" />
        <el-empty v-else description="请先选择执行记录" />
      </el-tab-pane>

      <!-- FE-07-06 -->
      <el-tab-pane label="参数与证据追溯" name="param" :disabled="!selectedExecutionId">
        <ParamEvidence v-if="selectedExecutionId" :execution-id="selectedExecutionId" :focus-step-id="selectedStepId" />
        <el-empty v-else description="请先选择执行记录" />
      </el-tab-pane>

      <!-- FE-07-07 -->
      <el-tab-pane label="异常处理追溯" name="issue">
        <IssueTrace :report-id="selectedReportId" />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<style scoped>
.rule-banner {
  margin-bottom: 12px;
}
.esop-replay :deep(.el-tabs__content) {
  padding: 12px;
}
.manual-entry {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 24px 0;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
</style>
