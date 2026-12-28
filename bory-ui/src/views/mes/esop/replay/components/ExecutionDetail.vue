<script setup lang="ts" name="EsopReplayExecutionDetail">
/**
 * FE-07-02 执行记录详情 —— 六 Tab 总览（只读，H08；回放独立权限与审计 FE-G27/G66）
 * Tab：生产上下文 / 匹配历史 / SOP 版本 / 步骤执行 / 参数与证据 / 异常处理
 * 生产上下文九要素取 execution 行 + 匹配段 contextSnapshot（订单 design_snapshot 只读，不回写）。
 */
import type { EsopMatchRow, EsopProgress } from '@/api/mes/esop/replay'
import { replayGetExecution, replayListMatchHistory } from '@/api/mes/esop/replay'
import MatchReplay from './MatchReplay.vue'
import SopVersionReplay from './SopVersionReplay.vue'
import StepTrace from './StepTrace.vue'
import ParamEvidence from './ParamEvidence.vue'
import IssueTrace from './IssueTrace.vue'
import GapCard from './GapCard.vue'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{ executionId: string }>()
const emit = defineEmits<{
  (e: 'pickMatch', matchId: string): void
  (e: 'pickVersion', versionId: string): void
  (e: 'pickStep', stepId: string, executionId: string): void
  (e: 'pickIssue', reportId?: string): void
}>()

const loading = ref(false)
const detail = ref<EsopProgress>()
const innerTab = ref('ctx')

const canLoadExecution = computed(() => checkPermi(['mes:esop:execution:list', 'mes:esop:replay:query']))
const canLoadMatchHistory = computed(() =>
  checkPermi(['mes:esop:match:history', 'mes:esop:replay:query', 'mes:esop:dashboard:query']),
)
const canReplayMatch = computed(() => checkPermi(['mes:esop:match:replay', 'mes:esop:replay:query']))

/** contextSnapshot 九要素（订单/产品/工序/路线/设备/模具/工位…）来自匹配段快照，JSON 字符串 */
/**
 * execution.matchItemId 是候选项 id，非匹配主记录 id；execution→match 直连查询无端点。
 * 经 reportId 走 match/history 找回当次匹配主记录（FORMAL），默认取最近一条进入视图 A。
 */
const reportId = computed(() => detail.value?.execution?.reportId)
const matchRows = ref<EsopMatchRow[]>([])
const pickedMatchId = ref<string>()

async function loadMatches() {
  pickedMatchId.value = undefined
  matchRows.value = []
  if (!canLoadMatchHistory.value || !reportId.value) return
  const res = await replayListMatchHistory({ pageNum: 1, pageSize: 20, reportId: String(reportId.value), matchMode: 'FORMAL' })
  matchRows.value = res.rows || []
  if (matchRows.value.length) pickedMatchId.value = matchRows.value[0].id
}

/** 九要素解析（来源匹配详情时此处仅展示执行行可得的上下文要素，缺失显式） */
const ctxRows = computed(() => {
  const e = detail.value?.execution
  if (!e) return []
  return [
    { k: '生产订单（报工 ID）', v: e.reportId || '-' },
    { k: '工序序号', v: e.operationSeq ?? '-' },
    { k: '产品', v: '需经匹配快照还原（见匹配历史 Tab）' },
    { k: '路线', v: '一期未启用（G01）：显示「当时未启用」' },
    { k: '设备编号', v: e.equipmentCode || '-' },
    { k: '模具 ID', v: e.moldId || '-' },
    { k: '工位点位 ID', v: e.workstationSiteId || '-' },
    { k: '上下文来源', v: e.contextSource || '-' },
    { k: '步骤快照哈希', v: e.stepSnapshotHash || '-' },
  ]
})

async function load() {
  if (!props.executionId) return
  if (!canLoadExecution.value) {
    detail.value = undefined
    matchRows.value = []
    pickedMatchId.value = undefined
    return
  }
  loading.value = true
  try {
    const res = await replayGetExecution(props.executionId)
    detail.value = res.data
  } finally {
    loading.value = false
  }
  loadMatches()
}

watch(() => props.executionId, load, { immediate: true })

function fmtTime(t?: string) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : '-'
}
</script>

<template>
  <div v-loading="loading" class="exec-detail">
    <!-- 只读水印占位（H08/FE-G66：回放只读 + 水印） -->
    <div class="ro-watermark">只 读 回 放 · 不 产 生 正 式 执 行 记 录</div>

    <el-alert v-if="!canLoadExecution" type="warning" :closable="false" class="mb12">
      <template #title>当前账号缺少执行详情查询权限（mes:esop:execution:list / mes:esop:replay:query），未发起详情请求。</template>
    </el-alert>

    <el-descriptions v-if="canLoadExecution" :column="4" border size="small" class="mb12">
      <el-descriptions-item label="执行记录">{{ detail?.executionId }}</el-descriptions-item>
      <el-descriptions-item label="执行状态">
        <el-tag size="small">{{ detail?.execStatus || '-' }}</el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="完成率">{{ detail?.completionRate != null ? detail.completionRate + '%' : '-' }}</el-descriptions-item>
      <el-descriptions-item label="必需步骤">{{ detail?.requiredStepDone }}/{{ detail?.requiredStepTotal }}</el-descriptions-item>
      <el-descriptions-item label="SOP / 版本">{{ detail?.sopId }} / {{ detail?.sopVersionId }}</el-descriptions-item>
      <el-descriptions-item label="安全步骤待确认">{{ detail?.safetyPendingCount ?? '-' }}</el-descriptions-item>
      <el-descriptions-item label="证据待复核">{{ detail?.evidencePendingCount ?? '-' }}</el-descriptions-item>
      <el-descriptions-item label="阻断原因">{{ detail?.blockedReason || '-' }}</el-descriptions-item>
      <el-descriptions-item label="开始">{{ fmtTime(detail?.execution?.startTime) }}</el-descriptions-item>
      <el-descriptions-item label="完成">{{ fmtTime(detail?.execution?.completeTime) }}</el-descriptions-item>
      <el-descriptions-item label="执行人">{{ detail?.execution?.employeeId || '-' }}</el-descriptions-item>
      <el-descriptions-item label="可完成判定(canFinish)">{{ detail?.canFinish == null ? '-' : String(detail.canFinish) }}</el-descriptions-item>
    </el-descriptions>

    <el-tabs v-if="canLoadExecution" v-model="innerTab">
      <el-tab-pane label="生产上下文" name="ctx">
        <el-table :data="ctxRows" border size="small">
          <el-table-column label="要素" prop="k" width="220" />
          <el-table-column label="当时值（快照还原）" prop="v" />
        </el-table>
        <GapCard
          class="mt8"
          title="九要素完整还原入口"
          gap-no="FE-07-02"
          detail="context_snapshot 全文在匹配主记录（contextSnapshot / inputSnapshot）内，本 Tab 展示执行行可直读要素；完整九要素请在「匹配历史」Tab 的视图 A 查看。"
        />
      </el-tab-pane>
      <el-tab-pane label="匹配历史" name="match">
        <el-alert v-if="!canLoadMatchHistory" type="warning" :closable="false" class="mb8">
          <template #title>
            当前账号缺少匹配历史查询权限（mes:esop:match:history / mes:esop:replay:query / mes:esop:dashboard:query），未发起匹配列表请求。
          </template>
        </el-alert>
        <template v-else>
          <div class="match-picker">
            <span class="match-picker__label">当次匹配主记录（按报工 ID 经 match/history 找回，FORMAL）：</span>
            <el-select v-model="pickedMatchId" placeholder="选择要回放的匹配记录" style="width: 320px" size="small">
              <el-option
                v-for="m in matchRows"
                :key="m.id"
                :label="`match ${m.id} · ${m.matchStatus} · ${fmtTime(m.snapshotTime)} · 快照 ${m.snapshotHash ? m.snapshotHash.slice(0, 10) + '…' : '-'}`"
                :value="m.id"
              />
            </el-select>
            <el-button v-if="pickedMatchId && canReplayMatch" link type="primary" @click="emit('pickMatch', pickedMatchId!)">在独立页签打开回放</el-button>
          </div>
          <el-alert v-if="pickedMatchId && !canReplayMatch" type="warning" :closable="false" class="mb8">
            <template #title>当前账号缺少匹配快照回放权限（mes:esop:match:replay / mes:esop:replay:query），未加载视图 A 快照。</template>
          </el-alert>
          <MatchReplay v-if="pickedMatchId && canReplayMatch" :key="pickedMatchId" :match-id="pickedMatchId" @pick-version="(v: string) => emit('pickVersion', v)" />
          <el-empty v-else-if="!pickedMatchId" description="该报工未找到正式匹配记录（或 reportId 缺失）" />
        </template>
      </el-tab-pane>
      <el-tab-pane label="SOP 版本" name="sop">
        <SopVersionReplay
          v-if="detail?.sopVersionId"
          :version-id="String(detail.sopVersionId)"
        />
        <el-empty v-else description="无 SOP 版本 ID" />
      </el-tab-pane>
      <el-tab-pane label="步骤执行" name="step">
        <StepTrace :execution-id="props.executionId" @pick-param="(s: string) => emit('pickStep', s, props.executionId)" />
      </el-tab-pane>
      <el-tab-pane label="参数与证据" name="param">
        <ParamEvidence :execution-id="props.executionId" />
      </el-tab-pane>
      <el-tab-pane label="异常处理" name="issue">
        <IssueTrace :report-id="reportId ? String(reportId) : undefined" />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<style scoped>
.exec-detail {
  position: relative;
}
.ro-watermark {
  position: absolute;
  right: 12px;
  top: 12px;
  z-index: 5;
  color: var(--el-color-info-light-5);
  border: 1px dashed var(--el-color-info-light-5);
  border-radius: 4px;
  padding: 2px 8px;
  font-size: 12px;
  letter-spacing: 2px;
  pointer-events: none;
}
.mb12 {
  margin-bottom: 12px;
}
.mb8 {
  margin-bottom: 8px;
}
.match-picker {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}
.match-picker__label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.mt8 {
  margin-top: 8px;
}
</style>
