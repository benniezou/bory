<script setup lang="ts" name="EsopReplayStepTrace">
/**
 * FE-07-05 步骤执行追溯 —— 11 项追溯字段全列（K01）
 *
 * 关键纪律：
 * - 追加式提交明细已接真实端点 GET /mes/esop/execution/{executionId}/steps/{stepId}/submits
 *   （只读，execution:list 复用；submissionNo 升序，原始值不覆盖 H04）→ 重提过程逐次上屏。
 * - 步骤内容版本取 sopStepId 对应的当时快照；是否安全关键由版本内容快照 safetyCriticalFlag 关联。
 */
import type { EsopProgress, EsopStepRow } from '@/api/mes/esop/replay'
import { replayGetExecution, replayGetSopVersionContent, replayListSteps } from '@/api/mes/esop/replay'
import { listStepSubmits, type MesEsopExecutionStepDetail } from '@/api/mes/esop/execution'
import type { EsopSnapshotContent } from './types'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{ executionId: string }>()
const emit = defineEmits<{ (e: 'pickParam', stepId: string): void }>()

const canTrace = computed(() => checkPermi(['mes:esop:execution:list', 'mes:esop:replay:query']))
const canReadContent = computed(() => checkPermi(['sop:standard:version', 'mes:esop:replay:query']))

const loading = ref(false)
const steps = ref<EsopStepRow[]>([])
const progress = ref<EsopProgress>()
const snapshot = ref<EsopSnapshotContent>()
/** stepId → 追加式提交明细（服务端真实数据） */
const detailsMap = ref<Record<string, MesEsopExecutionStepDetail[]>>({})

async function load() {
  if (!props.executionId) return
  if (!canTrace.value) {
    steps.value = []
    progress.value = undefined
    detailsMap.value = {}
    snapshot.value = undefined
    return
  }
  loading.value = true
  try {
    const p = await replayGetExecution(props.executionId)
    progress.value = p.data
    const s = await replayListSteps(props.executionId)
    steps.value = (s.data || []).slice().sort((a, b) => (a.stepNo || 0) - (b.stepNo || 0))
    // 提交明细逐步骤拉取（提交数=明细行数，重提过程不再属数据缺口 FE-G61/62 已回填）
    const entries = await Promise.all(
      steps.value.map((st: EsopStepRow) =>
        listStepSubmits(props.executionId, String(st.id))
          .then((r) => [String(st.id), r.data || []] as [string, MesEsopExecutionStepDetail[]])
          .catch(() => [String(st.id), [] as MesEsopExecutionStepDetail[]] as [string, MesEsopExecutionStepDetail[]]),
      ),
    )
    const map: Record<string, MesEsopExecutionStepDetail[]> = {}
    entries.forEach(([k, v]: [string, MesEsopExecutionStepDetail[]]) => (map[k] = v))
    detailsMap.value = map
    if (p.data?.sopVersionId && canReadContent.value) {
      const c = await replayGetSopVersionContent(String(p.data.sopVersionId))
      const data: any = c.data || {}
      snapshot.value = { version: data.version, steps: data.steps || [], medias: data.medias || [] }
    } else {
      snapshot.value = undefined
    }
  } finally {
    loading.value = false
  }
}

function submitsOf(stepId?: string): MesEsopExecutionStepDetail[] {
  return (stepId != null && detailsMap.value[String(stepId)]) || []
}

/** snapshotStepId → 快照步骤（取 safetyCriticalFlag / 标题 / 内容版本） */
const snapStepMap = computed(() => {
  const m: Record<string, Record<string, any>> = {}
  for (const s of snapshot.value?.steps || []) {
    if (s.id != null) m[String(s.id)] = s
  }
  return m
})

function snapOf(row: EsopStepRow) {
  return snapStepMap.value[String(row.sopStepId)]
}

/** 时间线：开始→逐次提交（追加明细真实数据）→完成/终局，重提过程逐次可证（H04 原始值不覆盖） */
const timeline = computed(() => {
  const items: Array<{ time: string; title: string; type: string; desc: string }> = []
  const e = progress.value?.execution
  if (e?.startTime) items.push({ time: e.startTime, title: '执行开始', type: 'primary', desc: `执行人 ${e.employeeId}` })
  for (const st of steps.value) {
    if (st.startTime) items.push({ time: st.startTime, title: `步骤 ${st.stepNo} 开始`, type: 'info', desc: snapOf(st)?.stepTitle || '' })
    for (const d of submitsOf(st.id)) {
      items.push({
        time: d.submittedAt || d.createTime || '',
        title: `步骤 ${st.stepNo} 提交 #${d.submissionNo}`,
        type: d.resultStatus === 'FAIL' ? 'danger' : d.resultStatus === 'PASS' ? 'success' : 'warning',
        desc: [
          d.measuredValue != null ? `实测 ${d.measuredValue}${d.unit || ''}` : '',
          d.paramCheckResult ? `参数 ${d.paramCheckResult}` : '',
          d.resultStatus ? `结果 ${d.resultStatus}` : '',
          d.operatorId ? `提交人 ${d.operatorId}` : '',
          d.evidenceId ? `证据 ${d.evidenceId}` : '',
        ]
          .filter(Boolean)
          .join('；'),
      })
    }
    if (st.finishTime)
      items.push({
        time: st.finishTime,
        title: `步骤 ${st.stepNo} 终局：${st.resultStatus || st.progressStatus}`,
        type: st.resultStatus === 'FAIL' ? 'danger' : st.resultStatus === 'PASS' ? 'success' : 'warning',
        desc: [st.paramCheckResult ? `参数 ${st.paramCheckResult}` : '', st.warnAckTime ? `警告确认 ${fmtTime(st.warnAckTime)}（${st.warnAckReason || ''}）` : '', st.skipReason ? `跳过原因：${st.skipReason}` : '']
          .filter(Boolean)
          .join('；'),
      })
  }
  if (e?.completeTime) items.push({ time: e.completeTime, title: '执行终态：' + e.execStatus, type: e.execStatus === 'COMPLETED' ? 'success' : 'warning', desc: '未完成 ≠ 执行失败（K12）' })
  return items.sort((a, b) => String(a.time).localeCompare(String(b.time)))
})

function fmtTime(t?: string) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : '-'
}

watch(() => props.executionId, load, { immediate: true })
</script>

<template>
  <div v-loading="loading">
    <el-alert type="success" :closable="false" class="mb8">
      <template #title>
        时间线含<b>逐次追加提交明细</b>（GET /steps/{stepId}/submits，submissionNo 升序、原始值不覆盖 H04）：
        首次失败 + 重提成功两次过程均可上屏举证；一步一行的最终裁决仍单列于下表终局行。
      </template>
    </el-alert>
    <el-alert v-if="!canTrace" type="warning" :closable="false" class="mb8">
      <template #title>当前账号缺少步骤执行追溯权限（mes:esop:execution:list / mes:esop:replay:query），未发起执行与步骤请求。</template>
    </el-alert>
    <el-alert v-else-if="!canReadContent" type="warning" :closable="false" class="mb8">
      <template #title>
        当前账号缺少 SOP 版本内容快照权限（sop:standard:version / mes:esop:replay:query），步骤标题与安全关键标记无法从快照还原；未发起内容快照请求。
      </template>
    </el-alert>

    <template v-if="canTrace">
      <div class="sec-title">步骤与人员明细（11 项追溯字段）</div>
      <el-table :data="steps" border size="small">
      <el-table-column label="步骤编号/名称" width="200">
        <template #default="scope">#{{ scope.row.stepNo }} {{ snapOf(scope.row)?.stepTitle || '（快照未含）' }}</template>
      </el-table-column>
      <el-table-column label="步骤内容版本" width="130">
        <template #default="scope">sopStepId={{ scope.row.sopStepId }}</template>
      </el-table-column>
      <el-table-column label="必需" width="70">
        <template #default="scope">{{ scope.row.requiredFlag ? '是' : '否' }}</template>
      </el-table-column>
      <el-table-column label="安全关键" width="90">
        <template #default="scope">
          <el-tag v-if="snapOf(scope.row)?.safetyCriticalFlag" size="small" type="danger" effect="plain">是</el-tag>
          <span v-else>否</span>
        </template>
      </el-table-column>
      <el-table-column label="执行人员" prop="operatorId" width="120" show-overflow-tooltip />
      <el-table-column label="开始时间" width="150">
        <template #default="scope">{{ fmtTime(scope.row.startTime) }}</template>
      </el-table-column>
      <el-table-column label="完成时间" width="150">
        <template #default="scope">{{ fmtTime(scope.row.finishTime) }}</template>
      </el-table-column>
      <el-table-column label="进度/结果" width="150">
        <template #default="scope">
          <el-tag size="small" effect="plain">{{ scope.row.progressStatus }}</el-tag>
          <el-tag size="small" :type="scope.row.resultStatus === 'PASS' ? 'success' : scope.row.resultStatus === 'FAIL' ? 'danger' : 'warning'" class="ml4">
            {{ scope.row.resultStatus || '-' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="参数结果" width="140">
        <template #default="scope">{{ scope.row.measuredValue != null ? `${scope.row.measuredValue}${scope.row.unit || ''} · ${scope.row.paramCheckResult || '-'}` : '-' }}</template>
      </el-table-column>
      <el-table-column label="是否经过重新执行 / 证据关联" width="170">
        <template #default="scope">
          <el-tooltip content="重执行次数=提交明细行数（GET /steps/{stepId}/submits，含每次实测值与判定，H04 不覆盖原值）" placement="top">
            <span>
              <el-tag :type="submitsOf(String(scope.row.id)).length > 1 ? 'warning' : 'info'" size="small">
                提交 {{ submitsOf(String(scope.row.id)).length }} 次
              </el-tag>
              <el-button link type="primary" @click="emit('pickParam', String(scope.row.id))">证据/参数</el-button>
            </span>
          </el-tooltip>
        </template>
      </el-table-column>
    </el-table>

    <div class="sec-title">最终裁决时间线（原文 T04 示例结构：08:10 完成 → 08:15 异常 → 08:32 解除 → 08:35 重确认）</div>
    <el-timeline class="tl">
      <el-timeline-item v-for="(t, i) in timeline" :key="i" :timestamp="fmtTime(t.time)" :type="t.type as any">
        <b>{{ t.title }}</b>
        <div class="tl__desc">{{ t.desc }}</div>
      </el-timeline-item>
    </el-timeline>
    </template>
    <el-empty v-else description="当前账号缺少步骤执行追溯权限（未发起请求）" :image-size="60" />
  </div>
</template>

<style scoped>
.mb8 {
  margin-bottom: 8px;
}
.sec-title {
  font-weight: 600;
  margin: 12px 0 8px;
}
.tl {
  padding-left: 4px;
}
.tl__desc {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.ml4 {
  margin-left: 4px;
}
</style>
