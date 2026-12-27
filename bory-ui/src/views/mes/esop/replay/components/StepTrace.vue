<script setup lang="ts" name="EsopReplayStepTrace">
/**
 * FE-07-05 步骤执行追溯 —— 11 项追溯字段全列（K01）
 *
 * 关键纪律：
 * - 时间线要求保留「首次失败 + 重提成功」两次过程；mes_esop_execution_step 一步一行=最终裁决，
 *   追加式提交明细（submissionNo）有表无查询端点 → 本页时间线为【最终裁决时间线】，多次提交明细为数据缺口（FE-G61/62）。
 * - 步骤内容版本取 sopStepId 对应的当时快照；是否安全关键由版本内容快照 safetyCriticalFlag 关联。
 */
import type { EsopProgress, EsopStepRow } from '@/api/mes/esop/replay'
import { replayGetExecution, replayGetSopVersionContent, replayListSteps } from '@/api/mes/esop/replay'
import type { EsopSnapshotContent } from './types'
import GapCard from './GapCard.vue'

const props = defineProps<{ executionId: string }>()
const emit = defineEmits<{ (e: 'pickParam', stepId: string): void }>()

const loading = ref(false)
const steps = ref<EsopStepRow[]>([])
const progress = ref<EsopProgress>()
const snapshot = ref<EsopSnapshotContent>()

async function load() {
  if (!props.executionId) return
  loading.value = true
  try {
    const p = await replayGetExecution(props.executionId)
    progress.value = p.data
    const s = await replayListSteps(props.executionId)
    steps.value = (s.data || []).slice().sort((a, b) => (a.stepNo || 0) - (b.stepNo || 0))
    if (p.data?.sopVersionId) {
      const c = await replayGetSopVersionContent(String(p.data.sopVersionId))
      const data: any = c.data || {}
      snapshot.value = { version: data.version, steps: data.steps || [], medias: data.medias || [] }
    }
  } finally {
    loading.value = false
  }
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

/** 时间线（最终裁决）：开始→完成/中止 + 警告确认点，重提过程缺口显式 */
const timeline = computed(() => {
  const items: Array<{ time: string; title: string; type: string; desc: string }> = []
  const e = progress.value?.execution
  if (e?.startTime) items.push({ time: e.startTime, title: '执行开始', type: 'primary', desc: `执行人 ${e.employeeId}` })
  for (const st of steps.value) {
    if (st.startTime) items.push({ time: st.startTime, title: `步骤 ${st.stepNo} 开始`, type: 'info', desc: snapOf(st)?.stepTitle || '' })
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
    <el-alert type="warning" :closable="false" class="mb8">
      <template #title>
        下列时间线为【每步最终裁决】。首次失败后重提的多次过程依赖追加式提交明细（H04：重新测量不得覆盖原始值），
        当前无查询端点 → 同一步骤的历史提交（submissionNo 1..n）在下方缺口卡显式声明，不以最终值冒充完整过程。
      </template>
    </el-alert>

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
      <el-table-column label="是否经过重新执行 / 证据关联" width="150">
        <template #default="scope">
          <el-tooltip content="重执行次数=提交明细行数；多次提交明细无端点（FE-G61），证据请在参数与证据页签查看" placement="top">
            <span>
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

    <GapCard
      title="同一步骤的多次提交明细（submissionNo / 每次实测值 / 每次判定）"
      gap-no="FE-G61 / FE-G62（回填 FE-G38/39）"
      detail="mes_esop_execution_step_detail 已有实体（submissionNo、measuredValue、paramCheckResult、submittedAt），但 ESOP 控制器未暴露明细查询端点。H04「重测不覆盖原值」与 FE-T60 验收在该端点落地前无法在 UI 完整举证。"
      pending="后端新增 GET /mes/esop/execution/step/{stepId}/submissions（只读，按 submissionNo 升序）"
    />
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
