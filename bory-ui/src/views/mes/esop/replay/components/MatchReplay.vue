<script setup lang="ts" name="EsopReplayMatchReplay">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * FE-07-03 匹配历史回放 —— 视图 A / 视图 B 严格分离（K02/K03）
 *
 * 视图 A（举证）：POST /mes/esop/match/replay（matchId 只读原始快照，不重算、不 join 现行表，恒等于当时）；审计追责以此为准。
 * 视图 B（诊断）：POST /mes/esop/match/test 以快照输入近似重算（TEST 模式不落正式记录，模拟不覆盖原始）。
 *   警示（必须同屏）：主数据无历史版本——产品/设备/模具/工位若已停用或改属性，重算结果可能与当时不同；
 *   且现有端点按【现行规则行链】重算，「按当时 match_rule_version 重算」尚无端点（FE-G59）。
 * 11 项回放信息 + 补 2 项（算法版本 match_rule_version、快照哈希与模式版本 H10）逐项上屏。
 */
import { ElMessage } from 'element-plus'
import type { EsopReplayCandidate, EsopReplayResult, ReplayMatchTestRequest } from '@/api/mes/esop/replay'
import { replayMatchSnapshot, replaySimulateMatch } from '@/api/mes/esop/replay'
import { getMatchExplanation, type EsopMatchResult } from '@/api/mes/esop/esopMatch'
import MatchResultPanel from '../../match/MatchResultPanel.vue'
import GapCard from './GapCard.vue'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{ matchId: string }>()
const emit = defineEmits<{ (e: 'pickVersion', versionId: string): void }>()

const canReplaySnapshot = computed(() => checkPermi(['mes:esop:match:replay', 'mes:esop:replay:query']))
const canExplain = computed(() => checkPermi(['mes:esop:match:query', 'mes:esop:match:replay', 'mes:esop:replay:query']))
const canSimulate = computed(() => checkPermi(['mes:esop:replay:simulate', 'mes:esop:match:test']))

const view = ref<'A' | 'B'>('A')
const loading = ref(false)
const simLoading = ref(false)
const snap = ref<EsopReplayResult>()
const sim = ref<EsopReplayResult>()

/** 快照输入（视图 B 的还原输入，来自 inputSnapshot/contextSnapshot JSON） */
const snapshotInput = computed<Record<string, unknown>>(() => {
  const raw = snap.value?.inputSnapshot
  if (!raw) return {}
  try {
    return JSON.parse(raw)
  } catch {
    return {}
  }
})

/** 无法还原的主数据项（K02 明列） */
const unrestorable = ['产品主数据当前态', '设备主数据当前态', '模具主数据当前态', '工位/点位主数据当前态']

const infoRows = computed(() => {
  const s = snap.value
  if (!s) return []
  return [
    { k: '匹配时间', v: fmtTime(s.contextTime || s.snapshotTime) },
    { k: '产品条件', v: pick(snapshotInput.value, ['productId', 'productCode']) },
    { k: '工序条件', v: pick(snapshotInput.value, ['operationSeq', 'operationName']) },
    { k: '路线及版本', v: '一期未启用（显示：当时未启用，G01/J02）' },
    { k: '设备条件', v: pick(snapshotInput.value, ['equipmentCode', 'equipmentTypeCode']) },
    { k: '模具条件', v: pick(snapshotInput.value, ['moldId', 'moldTypeCode']) },
    { k: '工位条件', v: pick(snapshotInput.value, ['workstationSiteId']) },
    { k: '匹配规则版本', v: s.matchRuleVersion || '-' },
    { k: '当时全部候选', v: `${s.candidateCount ?? '-'} 项（下表逐条）` },
    { k: '当时实际结果', v: `命中 ${s.selectedCount ?? 0} · 冲突 ${s.conflictCount ?? 0} · 终态 ${s.matchStatus}` },
    { k: '匹配原因', v: (s.explanations || []).length ? '见下方说明列表' : '-' },
    { k: '算法版本（补）', v: s.matchRuleVersion ? `${s.matchRuleVersion}（与规则版本分列 M14/Z09）` : '-' },
    { k: '快照哈希与模式版本（补，H10）', v: `${s.snapshotHash || '-'} · schema ${s.snapshotSchemaVersion || '-'} · mode ${s.matchMode || '-'}` },
  ]
})

function pick(obj: Record<string, unknown>, keys: string[]): string {
  const hit = keys.map((k) => obj[k]).filter((x) => x != null && x !== '')
  return hit.length ? hit.join(' / ') : '快照未含（缺失显式，不臆测）'
}

async function loadSnapshot() {
  if (!props.matchId) return
  if (!canReplaySnapshot.value) {
    snap.value = undefined
    return
  }
  loading.value = true
  try {
    const res = await replayMatchSnapshot(props.matchId)
    snap.value = res.data
  } finally {
    loading.value = false
  }
}

/** 视图 B：以快照输入调用 TEST 重算（现行规则），结果只进诊断面板 */
async function runSimulate() {
  if (!canSimulate.value) return
  const input = snapshotInput.value
  if (!Object.keys(input).length) {
    ElMessage.warning('快照输入不可解析，视图 B 拒绝重算（不得用空输入冒充重算）')
    return
  }
  simLoading.value = true
  try {
    const req: ReplayMatchTestRequest = {
      reportId: asStr(input.reportId),
      productId: asStr(input.productId),
      productCode: asStr(input.productCode),
      operationSeq: input.operationSeq != null ? Number(input.operationSeq) : undefined,
      workstationSiteId: asStr(input.workstationSiteId),
      equipmentCode: asStr(input.equipmentCode),
      moldId: asStr(input.moldId),
      bomId: asStr(input.bomId),
      bomVersion: asStr(input.bomVersion),
      contextSource: 'REPLAY',
    }
    const res = await replaySimulateMatch(req)
    sim.value = res.data
    ElMessage.success('近似重算完成（TEST 模式，未产生正式记录）')
  } finally {
    simLoading.value = false
  }
}

function asStr(v: unknown): string | undefined {
  return v == null || v === '' ? undefined : String(v)
}

/** 逐维解释（GET /mes/esop/match/{id}/explanation，权限 query or replay）：快照重渲染结构化判定，不重算 */
const explainVisible = ref(false)
const explainLoading = ref(false)
const explainResult = ref<EsopMatchResult | null>(null)
function openExplanation() {
  if (!props.matchId || !canExplain.value) return
  explainVisible.value = true
  explainLoading.value = true
  getMatchExplanation(props.matchId)
    .then((res) => {
      explainResult.value = res.data || null
    })
    .finally(() => (explainLoading.value = false))
}

function fmtTime(t?: string) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : '-'
}

/** A vs B 命中差异（仅比较集合大小与版本 id 列表，不做等价性结论） */
const diffNote = computed(() => {
  if (!snap.value || !sim.value) return ''
  const a = (snap.value.selectedSops || []).map((c: EsopReplayCandidate) => `${c.sopCode || c.sopId}@${c.versionNo || c.sopVersionId}`).join(', ') || '（空）'
  const b = (sim.value.selectedSops || []).map((c: EsopReplayCandidate) => `${c.sopCode || c.sopId}@${c.versionNo || c.sopVersionId}`).join(', ') || '（空）'
  return a === b ? '两视图当前命中一致（仍不构成等价还原结论）' : `存在差异 → A: ${a} ｜ B: ${b}（差异属诊断信息）`
})

watch(() => props.matchId, loadSnapshot, { immediate: true })
</script>

<template>
  <div>
    <el-alert v-if="!canReplaySnapshot" type="warning" :closable="false" class="mb8">
      <template #title>当前账号缺少匹配快照回放权限（mes:esop:match:replay / mes:esop:replay:query），未发起视图 A 快照请求。</template>
    </el-alert>
    <el-radio-group v-model="view" class="mb8">
      <el-radio-button value="A">视图 A · 历史结果（只读快照举证）</el-radio-button>
      <el-radio-button value="B">视图 B · 历史规则模拟（近似重算诊断）</el-radio-button>
    </el-radio-group>

    <!-- 视图 A -->
    <div v-show="view === 'A'" v-loading="loading">
      <el-alert type="success" :closable="false" class="mb8">
        <template #title>视图 A 直接读取原始快照（replay 端点恒等返回，不重算、不 join 现行表），<b>审计与追责一律以本视图为准</b>。</template>
      </el-alert>
      <div class="explain-bar">
        <el-button
          v-hasPermi="['mes:esop:match:query', 'mes:esop:match:replay', 'mes:esop:replay:query']"
          type="primary"
          plain
          size="small"
          icon="Document"
          @click="openExplanation"
        >查看逐维解释</el-button>
        <span class="explain-tip">按已落库 evaluation 段重渲染逐维判定（输入值/规则值/匹配态/说明）；历史行无结构化段回落 matchReason 文本。</span>
      </div>
      <el-table :data="infoRows" border size="small">
        <el-table-column label="回放信息项" prop="k" width="240" />
        <el-table-column label="当时值（快照原样）" prop="v" />
      </el-table>

      <div class="cand-title">当时全部候选（{{ snap?.candidateCount ?? 0 }} 项，裁决状态 + 命中/排除原因）</div>
      <el-table :data="snap?.candidates || []" border size="small">
        <el-table-column label="SOP" width="200">
          <template #default="scope">{{ scope.row.sopCode }} {{ scope.row.sopName }}</template>
        </el-table-column>
        <el-table-column label="版本" prop="versionNo" width="90" />
        <el-table-column label="裁决状态" width="150">
          <template #default="scope">
            <el-tag size="small" :type="scope.row.candidateStatus === 'SELECTED' ? 'success' : scope.row.candidateStatus === 'VERSION_CONFLICT' ? 'danger' : 'info'">
              {{ scope.row.candidateStatus }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="命中规则数" prop="matchedRuleCount" width="100" />
        <el-table-column label="特异度" prop="specificityScore" width="90" />
        <el-table-column label="命中 / 排除原因" prop="matchReason" min-width="220" show-overflow-tooltip />
        <el-table-column label="标记" width="180">
          <template #default="scope">
            <el-tag v-if="scope.row.fallbackFlag" size="small" type="warning" effect="plain">兜底</el-tag>
            <el-tag v-if="scope.row.duplicateMergedFlag" size="small" effect="plain">去重合并</el-tag>
            <el-tag v-if="scope.row.safetyMandatoryFlag" size="small" type="danger" effect="plain">安全强制</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="scope">
            <el-button link type="primary" @click="emit('pickVersion', String(scope.row.sopVersionId))">版本回放</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="snap?.explanations?.length" class="explain">
        <div class="explain__title">匹配原因说明（快照原样）</div>
        <ul>
          <li v-for="(x, i) in snap.explanations" :key="i">{{ x }}</li>
        </ul>
      </div>
    </div>

    <!-- 视图 B -->
    <div v-show="view === 'B'">
      <el-alert type="error" :closable="false" class="mb8">
        <template #title>
          <b>主数据无历史版本，结果为近似重算，非等价还原（K02/FE-G59）。</b>
          以下主数据项无法还原当时状态：{{ unrestorable.join('、') }}。
          现有重算端点按现行规则行链执行，「按当时规则版本重算」尚无端点。本视图仅用于回答
          「规则改了会不会不一样」，不得用于改变已发生的执行事实，不得作为审计依据。
        </template>
      </el-alert>
      <BzButton variant="primary" :loading="simLoading" v-hasPermi="['mes:esop:replay:simulate', 'mes:esop:match:test']" @click="runSimulate">
        以快照输入执行近似重算（TEST 模式，不落正式记录）
      </BzButton>
      <div v-if="sim" class="sim-block">
        <el-descriptions :column="3" border size="small" class="mt8">
          <el-descriptions-item label="重算终态">{{ sim.matchStatus }}</el-descriptions-item>
          <el-descriptions-item label="候选/命中/冲突">{{ sim.candidateCount }}/{{ sim.selectedCount }}/{{ sim.conflictCount }}</el-descriptions-item>
          <el-descriptions-item label="重算模式">{{ sim.matchMode }}（模拟隔离 Z06/FE-G21）</el-descriptions-item>
        </el-descriptions>
        <el-table :data="sim.selectedSops || []" border size="small" class="mt8">
          <el-table-column label="近似重算命中 SOP" width="220">
            <template #default="scope">{{ scope.row.sopCode }} {{ scope.row.sopName }}</template>
          </el-table-column>
          <el-table-column label="版本" prop="versionNo" width="100" />
          <el-table-column label="原因" prop="matchReason" show-overflow-tooltip />
        </el-table>
        <el-alert v-if="diffNote" :type="diffNote.includes('一致') ? 'info' : 'warning'" :closable="false" class="mt8">
          <template #title>{{ diffNote }}</template>
        </el-alert>
      </div>
      <GapCard
        class="mt8"
        title="按当时 match_rule_version 的规则重算"
        gap-no="FE-G59"
        detail="视图 B 的严格定义要求「历史规则行 + 历史输入」重算；后端 test 端点走现行规则链（可按 applicabilityRowId 指定单行预演），整体规则版本定位重算无端点。当前结果只能标注为『现行规则 + 快照输入』的近似对照。"
        pending="后端提供 ruleVersion 入参的模拟端点"
      />
    </div>

    <!-- 逐维解释抽屉（复用匹配结果渲染层：结构化维度矩阵 + matchReason 回落） -->
    <el-drawer v-model="explainVisible" size="70%" append-to-body title="逐维解释（快照重渲染，只读不重算）">
      <MatchResultPanel
        :result="explainResult"
        :loading="explainLoading"
        action-label="历史解释"
        action-tip="evaluation 段自 rule_snapshot 回读，历史不重查当前规则（M12）"
      />
    </el-drawer>
  </div>
</template>

<style scoped>
.mb8 {
  margin-bottom: 8px;
}
.mt8 {
  margin-top: 8px;
}
.cand-title {
  font-weight: 600;
  margin: 14px 0 8px;
}
.explain {
  margin-top: 12px;
}
.explain-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}
.explain-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.explain__title {
  font-weight: 600;
  margin-bottom: 4px;
}
.explain ul {
  margin: 0;
  padding-left: 20px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.sim-block :deep(.el-descriptions__label) {
  width: 140px;
}
</style>
