<script setup lang="ts" name="ProjectPhasePanel">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/** 工作台-阶段计划：阶段列表 + 开始/完成/评审登记 + 评审履历 */
import type { ProjectPhase, ProjectPhaseGateForm } from '@/types/api/plm/phase'
import type { ProjectGateReview } from '@/types/api/plm/phase'
import { completePhase, delPhase, listProjectPhases, startPhase, updatePhaseGate } from '@/api/plm/phase'
import { listPhaseGateReviews } from '@/api/plm/gate'
import PhaseFormDialog from '../../../shared/PhaseFormDialog.vue'
import { useUserOptions } from '../../../shared/useUserOptions'
import { dictLabel, fmtPercent, toDateText } from '../../../shared/utils'

const props = defineProps<{ projectId: string }>()
const emit = defineEmits<{ (e: 'changed'): void }>()

const { proxy } = getCurrentInstance() as any
const { userName } = useUserOptions()
const { erp_pm_phase_status, erp_pm_gate_result, erp_pm_gate_review_type } = useDict(
  'erp_pm_phase_status',
  'erp_pm_gate_result',
  'erp_pm_gate_review_type',
)

const loading = ref(false)
const phases = ref<ProjectPhase[]>([])
const phaseDialog = ref<InstanceType<typeof PhaseFormDialog>>()

function load() {
  loading.value = true
  listProjectPhases(props.projectId)
    .then((res) => {
      phases.value = res.data || []
    })
    .finally(() => {
      loading.value = false
    })
}

function canEdit(row: ProjectPhase): boolean {
  return row.status !== 'COMPLETED' && row.status !== 'CANCELLED'
}

function canDelete(row: ProjectPhase): boolean {
  return row.status === 'NOT_STARTED' || row.status === 'CANCELLED'
}

function handleStart(row: ProjectPhase) {
  proxy?.$modal
    .confirm(`确认开始阶段「${row.phaseName}」？`)
    .then(() => startPhase(row.id!))
    .then(() => {
      proxy?.$modal.msgSuccess('阶段已开始')
      load()
      emit('changed')
    })
    .catch(() => {})
}

function handleComplete(row: ProjectPhase) {
  proxy?.$modal
    .confirm(`确认完成阶段「${row.phaseName}」？需要评审结果 PASS / CONDITIONAL_PASS，否则将被后端拒绝。`)
    .then(() => completePhase(row.id!))
    .then(() => {
      proxy?.$modal.msgSuccess('阶段已完成')
      load()
      emit('changed')
    })
    .catch(() => {})
}

function handleDelete(row: ProjectPhase) {
  proxy?.$modal
    .confirm(`是否删除阶段「${row.phaseName}」？仅未开始或已取消阶段可删除。`)
    .then(() => delPhase(row.id!))
    .then(() => {
      proxy?.$modal.msgSuccess('阶段已删除')
      load()
      emit('changed')
    })
    .catch(() => {})
}

/* ==================== 评审结果登记 ==================== */

const gateVisible = ref(false)
const gateSubmitting = ref(false)
const gateFormRef = ref()
const gateTarget = ref<ProjectPhase>({})
const gateForm = reactive<ProjectPhaseGateForm>({})
const gateRules = {
  gateResult: [{ required: true, message: '请选择评审结果', trigger: 'change' }],
}

function openGate(row: ProjectPhase) {
  gateTarget.value = row
  gateForm.gateResult = row.gateResult
  gateForm.gateRemark = row.gateRemark || ''
  gateVisible.value = true
  nextTick(() => gateFormRef.value?.clearValidate())
}

function submitGate() {
  gateFormRef.value
    .validate()
    .catch(() => false)
    .then((valid: boolean) => {
      if (!valid) return
      gateSubmitting.value = true
      updatePhaseGate(gateTarget.value.id!, { ...gateForm })
        .then(() => {
          proxy?.$modal.msgSuccess('阶段评审结果已登记')
          gateVisible.value = false
          load()
        })
        .finally(() => {
          gateSubmitting.value = false
        })
    })
}

/* ==================== 评审履历 ==================== */

const historyVisible = ref(false)
const historyLoading = ref(false)
const historyPhase = ref<ProjectPhase>({})
const reviews = ref<ProjectGateReview[]>([])

function openHistory(row: ProjectPhase) {
  historyPhase.value = row
  historyVisible.value = true
  historyLoading.value = true
  listPhaseGateReviews(row.id!)
    .then((res) => {
      reviews.value = res.data || []
    })
    .finally(() => {
      historyLoading.value = false
    })
}

load()
</script>

<template>
  <div v-loading="loading">
    <div class="panel-toolbar">
      <BzButton variant="primary" appearance="plain" @click="phaseDialog?.open()">新增阶段</BzButton>
      <span class="toolbar-tip">阶段按顺序执行；开启评审的阶段需登记 PASS / CONDITIONAL_PASS 后才能完成。</span>
    </div>

    <el-table :data="phases" size="small" border>
      <el-table-column label="顺序" prop="phaseOrder" width="60" align="center" />
      <el-table-column label="阶段编号" prop="phaseCode" width="130" show-overflow-tooltip />
      <el-table-column label="阶段名称" prop="phaseName" min-width="150" show-overflow-tooltip />
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <el-tag size="small" effect="plain">{{ dictLabel(erp_pm_phase_status, row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="计划起止" width="185" align="center">
        <template #default="{ row }">
          {{ toDateText(row.plannedStartDate) }} ~ {{ toDateText(row.plannedEndDate) }}
        </template>
      </el-table-column>
      <el-table-column label="负责人" width="90" align="center">
        <template #default="{ row }">{{ userName(row.ownerUserId) }}</template>
      </el-table-column>
      <el-table-column label="进度" width="90" align="center">
        <template #default="{ row }">{{ fmtPercent(row.progressPercent) }}</template>
      </el-table-column>
      <el-table-column label="评审" width="110" align="center">
        <template #default="{ row }">
          <span v-if="row.gateRequired === 1">
            {{ dictLabel(erp_pm_gate_result, row.gateResult) }}
          </span>
          <span v-else class="muted">不需要</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="280" fixed="right" align="center">
        <template #default="{ row }">
          <div class="erp-table-actions">
            <BzButton v-if="canEdit(row)" variant="primary" appearance="link" @click="phaseDialog?.open(row)">编辑</BzButton>
            <BzButton v-if="row.status === 'NOT_STARTED'" variant="primary" appearance="link" @click="handleStart(row)">开始</BzButton>
            <BzButton v-if="row.status === 'IN_PROGRESS'" variant="primary" appearance="link" @click="handleComplete(row)">完成</BzButton>
            <BzButton v-if="row.gateRequired === 1" variant="primary" appearance="link" @click="openGate(row)">评审登记</BzButton>
            <BzButton variant="primary" appearance="link" @click="openHistory(row)">履历</BzButton>
            <BzButton v-if="canDelete(row)" variant="danger" appearance="link" @click="handleDelete(row)">删除</BzButton>
          </div>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && phases.length === 0" description="暂无阶段，先创建阶段计划" :image-size="60" />

    <PhaseFormDialog ref="phaseDialog" :project-id="projectId" @saved="load(); emit('changed')" />

    <el-dialog v-model="gateVisible" title="阶段评审结果登记" width="480px" append-to-body>
      <el-form ref="gateFormRef" :model="gateForm" :rules="gateRules" label-width="90px">
        <el-form-item label="阶段">
          <el-input :model-value="gateTarget.phaseName" disabled />
        </el-form-item>
        <el-form-item label="评审结果" prop="gateResult">
          <el-select v-model="gateForm.gateResult" placeholder="请选择" style="width: 100%">
            <el-option v-for="item in erp_pm_gate_result" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="评审说明">
          <el-input v-model="gateForm.gateRemark" type="textarea" :rows="3" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="gateVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="gateSubmitting" @click="submitGate">保存</BzButton>
      </template>
    </el-dialog>

    <el-drawer v-model="historyVisible" :title="`评审履历 - ${historyPhase.phaseName || ''}`" size="560px" append-to-body>
      <el-table v-loading="historyLoading" :data="reviews" size="small" border>
        <el-table-column label="评审单号" prop="reviewNo" width="140" show-overflow-tooltip />
        <el-table-column label="类型" width="80" align="center">
          <template #default="{ row }">{{ dictLabel(erp_pm_gate_review_type, row.reviewType) }}</template>
        </el-table-column>
        <el-table-column label="结果" width="90" align="center">
          <template #default="{ row }">{{ dictLabel(erp_pm_gate_result, row.reviewResult) }}</template>
        </el-table-column>
        <el-table-column label="评审人" width="90" align="center">
          <template #default="{ row }">{{ userName(row.reviewerUserId) }}</template>
        </el-table-column>
        <el-table-column label="评审时间" prop="reviewedAt" width="150" align="center" />
        <el-table-column label="评审结论" prop="reviewSummary" min-width="160" show-overflow-tooltip />
      </el-table>
      <el-empty v-if="!historyLoading && reviews.length === 0" description="暂无评审记录" :image-size="60" />
    </el-drawer>
  </div>
</template>

<style scoped>
.panel-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}

.toolbar-tip {
  font-size: 12px;
  color: #909399;
}

.muted {
  color: #c0c4cc;
}
</style>
