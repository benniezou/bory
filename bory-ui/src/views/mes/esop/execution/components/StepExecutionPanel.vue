<script setup lang="ts" name="EsopStepExecutionPanel">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import BzButtonGroup from '@/components/Bz/BzButtonGroup/BzButtonGroup.vue'
/**
 * 区域五：作业步骤执行流（FE-05）
 *
 * - 两轴并存不合并（V01）：进度轴 PENDING/IN_PROGRESS/SUBMITTED 表达"做到哪了"；
 *   结果轴 PASS/PARTIAL/WARN_ACK/FAIL/SKIPPED 表达"如何裁决"。
 * - 分权：常规提交走 /step/submit（execution:submit）；授权放行=WARN_ACK、
 *   跳过=SKIPPED 必须走 /step/authorize（execution:ack-authorize，安全关键步骤服务端二次拒绝）。
 * - 参数：范围/精度来自 SOP 版本快照，前端只展示不判定，后端按闭区间 L≤x≤U 终判；
 *   重新测量不覆盖原始值——每次提交追加明细，GET /{executionId}/steps/{stepId}/submits 真实拉取
 *   （submissionNo 1..n 时间升序，原始值不覆盖，FE-07 K01/H04）。
 * - 完成率分母取执行快照必需步骤（V09）；完成率 100% ≠ 可完成（CanFinish 正交，安全关键异常未解除即阻断）。
 * - 步骤顺序由 SOP 版本决定，前端不得调序；执行不回写产量。
 */
import {
  abortEsopExecution,
  authorizeExecutionStep,
  finishEsopExecution,
  getEsopExecutionProgress,
  listExecutionSteps,
  listEsopExecution,
  listStepSubmits,
  openEsopExecution,
  resumeEsopExecution,
  submitExecutionStep,
  suspendEsopExecution,
  type EsopExecutionProgress,
  type EsopExecutionQuery,
  type EsopStepSubmit,
  type MesEsopExecution,
  type MesEsopExecutionStep,
  type MesEsopExecutionStepDetail,
} from '@/api/mes/esop/execution'
import type { EsopCandidate } from '@/api/mes/esop/site'
import { listEvidenceByExecution, type MesEsopEvidence } from '@/api/mes/esop/evidence'

const props = defineProps<{
  employeeId?: string
  focusCandidate?: EsopCandidate
  requireEmployee: () => boolean
}>()
const emit = defineEmits<{ (e: 'changed'): void; (e: 'execution', executionId?: string): void }>()

const { proxy } = getCurrentInstance() as any
const { mes_esop_step_progress_status, mes_esop_step_result_status, mes_esop_exec_status } =
  useDict('mes_esop_step_progress_status', 'mes_esop_step_result_status', 'mes_esop_exec_status')

const loading = ref(false)
const execution = ref<MesEsopExecution>()
const progress = ref<EsopExecutionProgress>()
const steps = ref<MesEsopExecutionStep[]>([])
const evidenceOptions = ref<EvidenceLite[]>([])
/** 会话内操作留痕（仅本机流水，正式提交明细走服务端 submits 端点） */
const submitTimeline = ref<{ time: string; text: string }[]>([])
/** 当前选中步骤的追加式提交明细（服务端真实数据，submissionNo 升序，原始值不覆盖 H04） */
const stepDetails = ref<MesEsopExecutionStepDetail[]>([])
const detailsLoading = ref(false)

function loadStepSubmits(executionId?: string, stepId?: string) {
  if (!executionId || !stepId) {
    stepDetails.value = []
    return Promise.resolve()
  }
  detailsLoading.value = true
  return listStepSubmits(String(executionId), String(stepId))
    .then((res) => {
      stepDetails.value = res.data || []
    })
    .finally(() => {
      detailsLoading.value = false
    })
}

type EvidenceLite = { id: string; label: string; raw: MesEsopEvidence }

// ---------------- 开执行 / 载入 ----------------

function loadProgress(id: string) {
  // 切换执行单时清空步骤焦点与明细（明细按 execution+step 校验，跨执行查询服务端拒绝）
  if (String(progress.value?.executionId || '') !== String(id)) {
    activeStepId.value = undefined
    stepDetails.value = []
  }
  return Promise.all([getEsopExecutionProgress(id), listExecutionSteps(id), listEvidenceByExecution(id)]).then(
    ([p, s, ev]) => {
      progress.value = p.data
      execution.value = p.data?.execution
      steps.value = s.data || []
      evidenceOptions.value = (ev.data || [])
        .filter((e: MesEsopEvidence) => e.bindStatus === 'BOUND' && !e.voidedFlag)
        .map((e: MesEsopEvidence) => ({
          id: String(e.id),
          label: `${e.evidenceSource || '证据'} · ${e.description || e.fileId || e.id}`,
          raw: e,
        }))
    },
  )
}

/** 从焦点候选开执行（uk match_item+employee 幂等：重复点击返回既有执行，不产生重复记录） */
function handleOpen() {
  const item = props.focusCandidate
  if (!item?.matchItemId) {
    proxy?.$modal.msgWarning('请先在 SOP 集合面板选中要执行的 SOP（仅集合内）')
    return
  }
  if (!props.requireEmployee()) return
  loading.value = true
  openEsopExecution(item.matchItemId, String(props.employeeId))
    .then((res) => {
      const exec = res.data
      if (!exec?.id) return
      pushTimeline(`开执行：${item.sopName || item.sopCode} ${item.versionNo || ''}（执行单 ${exec.id}）`)
      return loadProgress(exec.id).then(() => emit('execution', exec.id))
    })
    .finally(() => {
      loading.value = false
    })
}

/** 恢复上次执行：列出本人本单未完结执行供继续 */
const resumeList = ref<MesEsopExecution[]>([])
const resumeVisible = ref(false)
function openResumePicker() {
  if (!props.requireEmployee()) return
  const query: EsopExecutionQuery = { pageNum: 1, pageSize: 20, employeeId: props.employeeId, execStatus: 'IN_PROGRESS' }
  listEsopExecution(query).then((res) => {
    resumeList.value = res.rows || []
    resumeVisible.value = true
  })
}
function pickResume(row: MesEsopExecution) {
  resumeVisible.value = false
  loading.value = true
  loadProgress(String(row.id))
    .then(() => {
      pushTimeline(`载入既有执行单 ${row.id}`)
      emit('execution', String(row.id))
    })
    .finally(() => {
      loading.value = false
    })
}

// ---------------- 步骤操作 ----------------
const activeStepId = ref<string>()
const submitForm = reactive<EsopStepSubmit>({ executionStepId: '', action: 'SUBMIT' })
const submitting = ref(false)

/** 快照参数（范围/精度展示来自内容快照按 sopStepId 对齐；无匹配时仅展示执行行自带口径） */
function stepOf(id?: string) {
  return steps.value.find((s: MesEsopExecutionStep) => s.id === id)
}

function selectStep(row: MesEsopExecutionStep) {
  activeStepId.value = row.id
  submitForm.executionStepId = String(row.id)
  submitForm.action = row.progressStatus === 'PENDING' ? 'START' : 'SUBMIT'
  submitForm.measuredValue = undefined
  submitForm.resultStatus = undefined
  submitForm.confirmFlag = false
  submitForm.evidenceId = undefined
  submitForm.readingSeconds = undefined
  loadStepSubmits(currentExecId.value, row.id)
}

function pushTimeline(text: string) {
  submitTimeline.value.unshift({ time: new Date().toLocaleString(), text })
  if (submitTimeline.value.length > 50) submitTimeline.value.pop()
}

function doSubmit(data: EsopStepSubmit, tip: string) {
  submitting.value = true
  const isAuthorize = data.resultStatus === 'WARN_ACK' || data.action === 'SKIP'
  const call = isAuthorize ? authorizeExecutionStep(data) : submitExecutionStep(data)
  call
    .then((res) => {
      proxy?.$modal.msgSuccess(tip)
      if (data.action === 'START') submitForm.action = 'SUBMIT'
      pushTimeline(
        `步骤#${res.data?.stepNo ?? ''} ${isAuthorize ? '授权通道' : '常规通道'}：${data.action}${
          data.resultStatus ? '/' + data.resultStatus : ''
        }${data.measuredValue ? ' 实测 ' + data.measuredValue : ''}`,
      )
      return progress.value?.executionId
        ? loadProgress(String(progress.value.executionId)).then(() =>
            loadStepSubmits(String(progress.value?.executionId), activeStepId.value),
          )
        : undefined
    })
    .finally(() => {
      submitting.value = false
    })
}

/** 常规提交（START/SUBMIT；PASS/PARTIAL/FAIL。WARN_ACK/SKIP 由服务端拒绝并引导授权端点） */
function handleSubmit(resultStatus?: string) {
  const step = stepOf(activeStepId.value)
  if (!step) return
  if (!props.requireEmployee()) return
  const data: EsopStepSubmit = { ...submitForm, executionStepId: String(step.id), resultStatus }
  if (data.action === 'START') {
    doSubmit(data, '已进入该步骤（进度轴 IN_PROGRESS）')
    return
  }
  if (step.progressStatus === 'PENDING') {
    // 未 START 直接提交也允许，服务端按追加明细处理
    data.action = 'SUBMIT'
  }
  doSubmit(data, `步骤已提交，结果轴 ${resultStatus}`)
}

// ---------------- 授权通道（WARN_ACK / SKIP，分权：ack-authorize） ----------------
const authVisible = ref(false)
const authForm = reactive<{ mode: 'WARN_ACK' | 'SKIP'; reason: string }>({ mode: 'WARN_ACK', reason: '' })

function openAuthorize(mode: 'WARN_ACK' | 'SKIP') {
  const step = stepOf(activeStepId.value)
  if (!step) return
  // 安全关键步骤不可跳过：前端不预判，服务端二次拒绝（G06/D22）
  authForm.mode = mode
  authForm.reason = ''
  authVisible.value = true
}

function confirmAuthorize() {
  if (!authForm.reason.trim()) {
    proxy?.$modal.msgWarning('授权放行/跳过必须填写原因（保留原因、处理人、时间、处理结果）')
    return
  }
  const step = stepOf(activeStepId.value)
  if (!step) return
  const data: EsopStepSubmit =
    authForm.mode === 'WARN_ACK'
      ? { executionStepId: String(step.id), action: 'SUBMIT', resultStatus: 'WARN_ACK', warnAckReason: authForm.reason, confirmFlag: true }
      : { executionStepId: String(step.id), action: 'SKIP', resultStatus: 'SKIPPED', skipReason: authForm.reason }
  doSubmit(data, authForm.mode === 'WARN_ACK' ? '已授权放行（WARN_ACK 留痕）' : '已授权跳过（SKIPPED 留痕）')
  authVisible.value = false
}

// ---------------- 生命周期动作 ----------------
function act(fn: () => Promise<any>, tip: string) {
  const id = progress.value?.executionId
  if (!id) return
  fn().then(() => {
    proxy?.$modal.msgSuccess(tip)
    pushTimeline(tip)
    return loadProgress(String(id))
  })
}
const handleFinish = () =>
  act(() => finishEsopExecution(String(progress.value?.executionId)), '完成判定通过，执行单已 COMPLETED')
const handleSuspend = () =>
  proxy?.$modal
    .prompt('挂起原因（设备/模具异常等；设备故障请转 EAM 维修单）', '挂起执行', { inputType: 'textarea' })
    .then(({ value }: { value: string }) => act(() => suspendEsopExecution(String(progress.value?.executionId), value), '执行已挂起（SUSPENDED）'))
    .catch(() => {})
const handleResumeExec = () => act(() => resumeEsopExecution(String(progress.value?.executionId)), '执行已恢复（IN_PROGRESS）')
const handleAbort = () =>
  proxy?.$modal
    .prompt('终止原因', '终止执行', { inputType: 'textarea' })
    .then(({ value }: { value: string }) => act(() => abortEsopExecution(String(progress.value?.executionId), value), '执行已终止（ABORTED）'))
    .catch(() => {})

// ---------------- 两轴枚举说明 ----------------
// 进度轴（PENDING/IN_PROGRESS/SUBMITTED）与结果轴（PASS/PARTIAL/WARN_ACK/FAIL/SKIPPED）
// 在表格中为两个独立列（dict-tag 各自渲染），UI 上不合并成一列（FE-05 V01）。

watch(
  () => props.focusCandidate?.matchItemId,
  () => {
    // 切换焦点 SOP 不自动清执行（同员工 uk 幂等），仅提示
  },
)

const currentExecId = computed(() => (progress.value?.executionId ? String(progress.value.executionId) : undefined))
watch(currentExecId, (id: string | undefined) => emit('execution', id))

defineExpose({ currentExecId })
</script>

<template>
  <el-card shadow="never" class="panel">
    <template #header>
      <div class="panel-header">
        <span class="panel-title">⑤ 作业步骤执行（进度轴 × 结果轴两轴并存）</span>
        <dict-tag v-if="progress?.execStatus" :options="mes_esop_exec_status" :value="progress.execStatus" />
        <span v-if="focusCandidate" class="meta-text">焦点：{{ focusCandidate.sopName }} {{ focusCandidate.versionNo }}</span>
        <el-button v-hasPermi="['mes:esop:execution:submit']" type="primary" size="small" :loading="loading"
          :disabled="!focusCandidate" @click="handleOpen">
          开执行 / 继续（幂等）
        </el-button>
        <el-button size="small" @click="openResumePicker">我的在办执行</el-button>
      </div>
    </template>

    <el-alert type="info" :closable="false" class="mb8"
      title="执行只读挂报工（report_id + operation_seq），任何操作不回写产量（铁律）；步骤顺序由 SOP 版本快照决定，前端不可调序" />

    <el-empty v-if="!progress" description="尚未打开执行单" :image-size="60" />

    <template v-else>
      <!-- 完成率区（后端计算，前端不自算；分母取快照必需步骤） -->
      <el-row :gutter="16" class="rate-row">
        <el-col :span="6">
          <div class="rate-block">
            <div class="rate-label">完成率（必需步骤，分母=快照）</div>
            <el-progress :percentage="Number(progress.completionRate || 0)" :stroke-width="14" text-inside />
            <div class="rate-sub">{{ progress.requiredStepDone ?? 0 }} / {{ progress.requiredStepTotal ?? 0 }} 必需步骤 · 全部步骤 {{ progress.stepDone ?? 0 }} / {{ progress.stepTotal ?? 0 }}</div>
          </div>
        </el-col>
        <el-col :span="6">
          <div class="rate-block">
            <div class="rate-label">完成判定 CanFinish（与完成率正交）</div>
            <el-tag :type="progress.canFinish ? 'success' : 'danger'" size="large">
              {{ progress.canFinish ? '可完成' : '不可完成' }}
            </el-tag>
            <div v-if="progress.blockedReason" class="rate-sub danger">{{ progress.blockedReason }}</div>
            <div class="rate-sub">安全关键未完成 {{ progress.safetyPendingCount ?? 0 }} · 证据缺口 {{ progress.evidencePendingCount ?? 0 }}</div>
          </div>
        </el-col>
        <el-col :span="12">
          <div class="rate-actions">
            <el-button v-hasPermi="['mes:esop:execution:submit']" type="success"
              :disabled="!progress.canFinish || progress.execStatus !== 'IN_PROGRESS'" @click="handleFinish">
              完成判定
            </el-button>
            <el-button v-hasPermi="['mes:esop:execution:ack-authorize']"
              :disabled="progress.execStatus !== 'IN_PROGRESS'" @click="handleSuspend">挂起</el-button>
            <el-button v-hasPermi="['mes:esop:execution:submit']" :disabled="progress.execStatus !== 'SUSPENDED'"
              @click="handleResumeExec">恢复</el-button>
            <el-button v-hasPermi="['mes:esop:execution:ack-authorize']" type="danger" plain
              :disabled="!['IN_PROGRESS', 'SUSPENDED'].includes(progress.execStatus || '')" @click="handleAbort">终止</el-button>
            <div class="rate-sub">挂起/终止走授权通道（ack-authorize）；100% 完成率但安全关键异常未解除仍不得判完成</div>
          </div>
        </el-col>
      </el-row>

      <el-row :gutter="16">
        <el-col :span="14">
          <!-- 步骤列表：两轴两列 -->
          <el-table :data="steps" size="small" border highlight-current-row @row-click="selectStep"
            :row-class-name="({ row }: { row: MesEsopExecutionStep }) => (row.id === activeStepId ? 'row-active' : '')">
            <el-table-column label="序" prop="stepNo" width="50" align="center" />
            <el-table-column label="进度轴" width="100" align="center">
              <template #default="scope">
                <dict-tag :options="mes_esop_step_progress_status" :value="scope.row.progressStatus" />
              </template>
            </el-table-column>
            <el-table-column label="结果轴" width="110" align="center">
              <template #default="scope">
                <dict-tag v-if="scope.row.resultStatus" :options="mes_esop_step_result_status" :value="scope.row.resultStatus" />
                <span v-else class="meta-text">-</span>
              </template>
            </el-table-column>
            <el-table-column label="必需" width="60" align="center">
              <template #default="scope">
                <el-tag v-if="scope.row.requiredFlag" size="small" type="warning" effect="plain">必需</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="参数/实测" min-width="140">
              <template #default="scope">
                <span v-if="scope.row.paramCode">
                  {{ scope.row.paramCode }}={{ scope.row.measuredValue ?? '-' }}{{ scope.row.unit || '' }}
                  <el-tag v-if="scope.row.paramCheckResult" size="small" :type="scope.row.paramCheckResult === 'PASS' ? 'success' : 'danger'">
                    {{ scope.row.paramCheckResult }}
                  </el-tag>
                </span>
                <span v-else class="meta-text">-</span>
              </template>
            </el-table-column>
            <el-table-column label="留痕" min-width="130" show-overflow-tooltip>
              <template #default="scope">
                <span v-if="scope.row.resultStatus === 'WARN_ACK'" class="meta-text danger">
                  WARN_ACK by {{ scope.row.warnAckBy }}：{{ scope.row.warnAckReason }}
                </span>
                <span v-else-if="scope.row.resultStatus === 'SKIPPED'" class="meta-text">
                  跳过：{{ scope.row.skipReason }}
                </span>
              </template>
            </el-table-column>
          </el-table>
        </el-col>

        <el-col :span="10">
          <!-- 当前步骤操作卡 -->
          <div v-if="activeStepId" class="step-card">
            <div class="step-card-title">
              当前步骤 #{{ stepOf(activeStepId)?.stepNo }}（sopStep {{ stepOf(activeStepId)?.sopStepId }}）
              <el-tag size="small">{{ stepOf(activeStepId)?.progressStatus }}</el-tag>
            </div>
            <div class="step-tip">操作要求/注意事项/安全警告以区域④快照内容为准；本卡只采集执行数据</div>

            <el-form label-width="92px" size="default">
              <el-form-item v-if="stepOf(activeStepId)?.paramCode" :label="`实测值`">
                <el-input v-model="submitForm.measuredValue" style="width: 130px"
                  :placeholder="`${stepOf(activeStepId)?.unit || ''}`" />
                <span class="range-hint">
                  范围 [{{ stepOf(activeStepId)?.paramCode }}] 由快照下发，后端闭区间终判；重新测量不覆盖原始值（追加明细）
                </span>
              </el-form-item>
              <el-form-item label="阅读秒数">
                <el-input-number v-model="submitForm.readingSeconds" :min="0" controls-position="right" style="width: 120px" />
                <span class="range-hint">must_read 步骤累计（READ 确认 ≠ 版本签收）</span>
              </el-form-item>
              <el-form-item label="关联证据">
                <el-select v-model="submitForm.evidenceId" clearable placeholder="可后补" style="width: 240px">
                  <el-option v-for="e in evidenceOptions" :key="e.id" :label="e.label" :value="e.id" />
                </el-select>
              </el-form-item>
              <el-form-item label="警告确认">
                <el-checkbox v-model="submitForm.confirmFlag">已阅读并确认本步骤警告（confirm_required 步骤提交须勾选）</el-checkbox>
              </el-form-item>
              <el-form-item label="动作">
                <BzButtonGroup aria-label="步骤动作">
                  <BzButton v-hasPermi="['mes:esop:execution:submit']" :loading="submitting"
                    :disabled="stepOf(activeStepId)?.progressStatus !== 'PENDING'" @click="handleSubmit(undefined)">
                    START
                  </BzButton>
                  <BzButton v-hasPermi="['mes:esop:execution:submit']" variant="success" :loading="submitting"
                    @click="handleSubmit('PASS')">PASS</BzButton>
                  <BzButton v-hasPermi="['mes:esop:execution:submit']" variant="warning" appearance="plain" :loading="submitting"
                    @click="handleSubmit('PARTIAL')">PARTIAL</BzButton>
                  <BzButton v-hasPermi="['mes:esop:execution:submit']" variant="danger" appearance="plain" :loading="submitting"
                    @click="handleSubmit('FAIL')">FAIL</BzButton>
                </BzButtonGroup>
              </el-form-item>
              <el-form-item label="授权通道">
                <BzButtonGroup aria-label="授权通道">
                  <BzButton v-hasPermi="['mes:esop:execution:ack-authorize']" variant="danger" appearance="plain"
                    @click="openAuthorize('WARN_ACK')">授权放行 WARN_ACK</BzButton>
                  <BzButton v-hasPermi="['mes:esop:execution:ack-authorize']" variant="info" appearance="plain"
                    @click="openAuthorize('SKIP')">授权跳过 SKIP</BzButton>
                </BzButtonGroup>
                <div class="range-hint">WARN_ACK/SKIP 与常规提交分权；安全关键步骤服务端二次拒绝跳过</div>
              </el-form-item>
            </el-form>
          </div>
          <el-empty v-else description="点击左侧步骤行开始操作" :image-size="60" />

          <!-- 追加式提交明细时间线（服务端真实数据：一步全部提交按时间升序回读，原始值不覆盖 H04） -->
          <div v-loading="detailsLoading" class="timeline-box">
            <div class="timeline-title">提交明细（当前步骤，服务端追加式记录）</div>
            <template v-if="stepDetails.length">
              <el-table :data="stepDetails" border size="small" max-height="200">
                <el-table-column label="#" prop="submissionNo" width="42" align="center" />
                <el-table-column label="时间" prop="submittedAt" width="150" />
                <el-table-column label="结果" width="90" align="center">
                  <template #default="s">
                    <dict-tag v-if="s.row.resultStatus" :options="mes_esop_step_result_status" :value="s.row.resultStatus" />
                    <span v-else>-</span>
                  </template>
                </el-table-column>
                <el-table-column label="实测值" min-width="110">
                  <template #default="s">{{ s.row.measuredValue ?? '-' }}{{ s.row.unit || '' }}</template>
                </el-table-column>
                <el-table-column label="参数判定" width="80" align="center">
                  <template #default="s">
                    <el-tag v-if="s.row.paramCheckResult" size="small" :type="s.row.paramCheckResult === 'PASS' ? 'success' : 'danger'">
                      {{ s.row.paramCheckResult }}
                    </el-tag>
                    <span v-else>-</span>
                  </template>
                </el-table-column>
                <el-table-column label="证据" prop="evidenceId" width="80" show-overflow-tooltip>
                  <template #default="s">{{ s.row.evidenceId || '-' }}</template>
                </el-table-column>
                <el-table-column label="提交人" prop="operatorId" width="110" show-overflow-tooltip />
              </el-table>
            </template>
            <div v-else class="meta-text">{{ activeStepId ? '该步骤暂无提交明细' : '点击左侧步骤行查看其提交明细' }}</div>
            <el-collapse v-if="submitTimeline.length" class="session-log">
              <el-collapse-item title="本次会话操作流水（本机留痕，仅参考）" name="log">
                <el-timeline>
                  <el-timeline-item v-for="(t, i) in submitTimeline" :key="i" :timestamp="t.time" size="small">
                    {{ t.text }}
                  </el-timeline-item>
                </el-timeline>
              </el-collapse-item>
            </el-collapse>
          </div>
        </el-col>
      </el-row>
    </template>

    <!-- 授权对话框 -->
    <el-dialog v-model="authVisible" :title="authForm.mode === 'WARN_ACK' ? '授权放行（WARN_ACK）' : '授权跳过（SKIPPED）'" width="460px">
      <el-alert type="warning" :closable="false" class="mb8"
        title="授权放行须由专业归口人员操作（安全/技术/质量/设备）；生产协调不得覆盖专业独立否决权。原因、处理人、时间、处理结果全量留痕。" />
      <el-form label-width="80px">
        <el-form-item label="模式">
          <el-radio-group v-model="authForm.mode">
            <el-radio value="WARN_ACK">告警已确认放行</el-radio>
            <el-radio value="SKIP">授权跳过</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="原因" required>
          <el-input v-model="authForm.reason" type="textarea" :rows="3" maxlength="500" show-word-limit
            placeholder="必填：为什么放行/跳过" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="authVisible = false">取消</el-button>
        <el-button type="danger" :loading="submitting" @click="confirmAuthorize">提交授权</el-button>
      </template>
    </el-dialog>

    <!-- 在办执行清单 -->
    <el-dialog v-model="resumeVisible" title="我的在办执行（IN_PROGRESS）" width="640px">
      <el-table :data="resumeList" size="small" @row-click="pickResume">
        <el-table-column label="执行单" prop="id" width="170" show-overflow-tooltip />
        <el-table-column label="SOP版本" prop="sopVersionId" width="150" show-overflow-tooltip />
        <el-table-column label="开始时间" prop="startTime" width="160" />
        <el-table-column label="完成率" prop="completionRate" width="90" />
        <el-table-column label="操作" width="90">
          <template #default="scope">
            <el-button link type="primary">继续</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </el-card>
</template>

<style scoped>
.panel {
  margin-bottom: 12px;
}
.panel-header {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.panel-title {
  font-weight: 600;
}
.meta-text {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.meta-text.danger {
  color: var(--el-color-danger);
}
.mb8 {
  margin-bottom: 8px;
}
.rate-row {
  margin-bottom: 12px;
}
.rate-block {
  padding-right: 12px;
}
.rate-label {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-bottom: 4px;
}
.rate-sub {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-top: 4px;
}
.rate-sub.danger {
  color: var(--el-color-danger);
}
.rate-actions {
  padding-top: 18px;
}
.step-card {
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
  padding: 10px 12px;
  margin-bottom: 12px;
}
.step-card-title {
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 6px;
}
.step-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin: 4px 0 8px;
}
.range-hint {
  display: block;
  width: 100%;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.timeline-box {
  border: 1px dashed var(--el-border-color);
  border-radius: 6px;
  padding: 8px 12px;
  max-height: 260px;
  overflow: auto;
}
.timeline-title {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-bottom: 6px;
}
.session-log {
  margin-top: 8px;
  border-top: 1px dashed var(--el-border-color-lighter);
}
:deep(.row-active) {
  background: var(--el-color-primary-light-9);
}
</style>
