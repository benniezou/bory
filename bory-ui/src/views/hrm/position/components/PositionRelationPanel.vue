<script setup lang="ts" name="PositionRelationPanel">
/**
 * 岗位上下级关系维护
 *
 * - 关系仅描述岗位结构，不等于员工上下级
 * - 新增关系固定 relationType=REPORT_TO
 * - 解除关系走 updatePositionRelation 写 status=INACTIVE + effectiveEndDate，保留历史
 */
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import type { Position, PositionRelation, PositionRelationSaveDTO } from '@/types/api/hrm'
import {
  addPositionRelation,
  listPositionRelationByPosition,
  updatePositionRelation
} from '@/api/hrm/position/positionRelation'
import { listPosition } from '@/api/hrm/position/position'

const props = defineProps<{
  positionId: string
}>()

const emit = defineEmits<{
  (e: 'changed'): void
}>()

const { proxy } = getCurrentInstance() as any

const relations = ref<PositionRelation[]>([])
const positionOptions = ref<Position[]>([])
const loading = ref(false)
const loadError = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({
  direction: 'parent' as 'parent' | 'child',
  targetPositionId: null as string | null,
  effectiveStartDate: '',
  effectiveEndDate: null as string | null,
  remark: ''
})

const rules: FormRules = {
  targetPositionId: [{ required: true, message: '目标岗位不能为空', trigger: 'change' }],
  effectiveStartDate: [{ required: true, message: '生效日期不能为空', trigger: 'change' }]
}

/** 本地时区的 YYYY-MM-DD */
function today(): string {
  const d = new Date()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${m}-${day}`
}

function positionLabel(id?: string | null): string {
  if (!id) return '-'
  const hit = positionOptions.value.find((p: Position) => p.id === id)
  return hit ? `${hit.positionName}（${hit.positionCode}）` : id
}

const selectablePositions = computed(() =>
  positionOptions.value.filter((p: Position) => p.id !== props.positionId)
)

function isEffectiveNow(row: PositionRelation): boolean {
  if (row.status !== 'ACTIVE') return false
  const now = today()
  return row.effectiveStartDate <= now && (!row.effectiveEndDate || now < row.effectiveEndDate)
}

const currentParentRelations = computed(() =>
  relations.value.filter((r: PositionRelation) => r.childPositionId === props.positionId && isEffectiveNow(r))
)

const currentChildRelations = computed(() =>
  relations.value.filter((r: PositionRelation) => r.parentPositionId === props.positionId && isEffectiveNow(r))
)

function rowStateLabel(row: PositionRelation): string {
  if (row.status !== 'ACTIVE') return '停用'
  const now = today()
  if (row.effectiveStartDate > now) return '待生效'
  if (row.effectiveEndDate && now >= row.effectiveEndDate) return '已失效'
  return '生效中'
}

function rowStateType(row: PositionRelation): 'success' | 'info' | 'warning' {
  if (row.status !== 'ACTIVE') return 'info'
  const state = rowStateLabel(row)
  if (state === '生效中') return 'success'
  if (state === '待生效') return 'warning'
  return 'info'
}

function relationDirectionLabel(row: PositionRelation): string {
  return row.childPositionId === props.positionId ? '上级' : '下级'
}

function relationTargetLabel(row: PositionRelation): string {
  return row.childPositionId === props.positionId
    ? positionLabel(row.parentPositionId)
    : positionLabel(row.childPositionId)
}

function resetForm() {
  form.direction = 'parent'
  form.targetPositionId = null
  form.effectiveStartDate = today()
  form.effectiveEndDate = null
  form.remark = ''
  proxy.resetForm('formRef')
}

function loadPositions() {
  listPosition({ pageNum: 1, pageSize: 500 })
    .then((res) => {
      positionOptions.value = res.rows || []
    })
    .catch(() => {})
}

function loadRelations() {
  if (!props.positionId) {
    relations.value = []
    loadError.value = false
    return
  }
  loading.value = true
  loadError.value = false
  listPositionRelationByPosition(props.positionId)
    .then((res) => {
      relations.value = res.data || []
    })
    .catch(() => {
      relations.value = []
      loadError.value = true
    })
    .finally(() => {
      loading.value = false
    })
}

function submitAdd() {
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    const target = form.targetPositionId
    if (!target) return
    if (target === props.positionId) {
      ElMessage.warning('上级岗位和下级岗位不能为同一岗位')
      return
    }
    if (form.effectiveEndDate && form.effectiveEndDate < form.effectiveStartDate) {
      ElMessage.warning('失效日期不能早于生效日期')
      return
    }
    submitting.value = true
    const payload: PositionRelationSaveDTO = {
      parentPositionId: form.direction === 'parent' ? target : props.positionId,
      childPositionId: form.direction === 'parent' ? props.positionId : target,
      relationType: 'REPORT_TO',
      effectiveStartDate: form.effectiveStartDate,
      effectiveEndDate: form.effectiveEndDate || null,
      status: 'ACTIVE',
      remark: form.remark.trim() || null
    }
    addPositionRelation(payload)
      .then(() => {
        proxy.$modal.msgSuccess('岗位关系已新增')
        resetForm()
        loadRelations()
        emit('changed')
      })
      .finally(() => {
        submitting.value = false
      })
  })
}

function handleRelease(row: PositionRelation) {
  const end = today() < row.effectiveStartDate ? row.effectiveStartDate : today()
  ElMessageBox.confirm(
    `确认解除与「${relationTargetLabel(row)}」的上下级关系？记录将保留并置为停用（失效日期 ${end}）。`,
    '解除岗位关系',
    { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' }
  )
    .then(() => {
      const payload: PositionRelationSaveDTO = {
        id: row.id,
        parentPositionId: row.parentPositionId,
        childPositionId: row.childPositionId,
        relationType: row.relationType,
        effectiveStartDate: row.effectiveStartDate,
        effectiveEndDate: end,
        status: 'INACTIVE',
        remark: row.remark ?? null
      }
      return updatePositionRelation(payload)
    })
    .then(() => {
      proxy.$modal.msgSuccess('岗位关系已解除')
      loadRelations()
      emit('changed')
    })
    .catch(() => {})
}

watch(
  () => props.positionId,
  (id: string) => {
    if (id) {
      resetForm()
      loadPositions()
      loadRelations()
    } else {
      relations.value = []
      loadError.value = false
    }
  },
  { immediate: true }
)
</script>

<template>
  <div class="position-relation-panel">
    <div class="relation-summary">
      <span class="summary-label">当前上级岗位：</span>
      <template v-if="currentParentRelations.length">
        <el-tag v-for="r in currentParentRelations" :key="r.id" size="small" class="summary-tag">
          {{ positionLabel(r.parentPositionId) }}
        </el-tag>
      </template>
      <span v-else-if="loadError" class="summary-empty summary-error">加载失败</span>
      <span v-else class="summary-empty">无</span>
      <span class="summary-label summary-label-gap">当前下级岗位：</span>
      <template v-if="currentChildRelations.length">
        <el-tag v-for="r in currentChildRelations" :key="r.id" size="small" type="success" class="summary-tag">
          {{ positionLabel(r.childPositionId) }}
        </el-tag>
      </template>
      <span v-else-if="loadError" class="summary-empty summary-error">加载失败</span>
      <span v-else class="summary-empty">无</span>
    </div>

    <el-form ref="formRef" :model="form" :rules="rules" :inline="true" label-width="90px">
      <el-form-item label="关系方向">
        <el-radio-group v-model="form.direction">
          <el-radio-button value="parent">新增上级岗位</el-radio-button>
          <el-radio-button value="child">新增下级岗位</el-radio-button>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="目标岗位" prop="targetPositionId">
        <el-select v-model="form.targetPositionId" filterable placeholder="选择岗位" style="width: 220px">
          <el-option
            v-for="p in selectablePositions"
            :key="p.id"
            :label="`${p.positionName}（${p.positionCode}）`"
            :value="p.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="生效日期" prop="effectiveStartDate">
        <el-date-picker
          v-model="form.effectiveStartDate"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="生效日期（含）"
          style="width: 150px"
        />
      </el-form-item>
      <el-form-item label="失效日期">
        <el-date-picker
          v-model="form.effectiveEndDate"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="留空表示长期"
          style="width: 150px"
        />
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="form.remark" placeholder="备注" maxlength="500" style="width: 200px" />
      </el-form-item>
      <el-form-item>
        <el-button
          type="primary"
          :loading="submitting"
          icon="Plus"
          v-hasPermi="['hrm:position-relation:add']"
          @click="submitAdd"
        >新增关系</el-button>
      </el-form-item>
    </el-form>
    <div class="panel-tip">岗位上下级关系仅描述岗位结构，不代表员工上下级；解除关系会保留历史记录。</div>
    <el-alert
      v-if="loadError"
      title="岗位上下级关系加载失败，请稍后重试"
      type="error"
      :closable="false"
      show-icon
      class="relation-alert"
    />

    <el-table v-loading="loading" :data="relations" border size="small">
      <el-table-column label="方向" width="70" align="center">
        <template #default="{ row }">{{ relationDirectionLabel(row) }}</template>
      </el-table-column>
      <el-table-column label="关联岗位" min-width="180" show-overflow-tooltip>
        <template #default="{ row }">{{ relationTargetLabel(row) }}</template>
      </el-table-column>
      <el-table-column prop="effectiveStartDate" label="生效日期" width="110" align="center" />
      <el-table-column label="失效日期" width="110" align="center">
        <template #default="{ row }">{{ row.effectiveEndDate || '长期' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="rowStateType(row)">{{ rowStateLabel(row) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
      <el-table-column label="操作" width="100" align="center">
        <template #default="{ row }">
          <el-button
            v-if="row.status === 'ACTIVE'"
            link
            type="danger"
            v-hasPermi="['hrm:position-relation:edit']"
            @click="handleRelease(row)"
          >解除</el-button>
          <span v-else>-</span>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<style scoped>
.relation-summary {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-bottom: 12px;
  font-size: 13px;
}
.summary-label {
  font-weight: 600;
}
.summary-label-gap {
  margin-left: 12px;
}
.summary-tag {
  margin-right: 0;
}
.summary-empty {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.summary-error {
  color: var(--el-color-danger);
}
.panel-tip {
  margin: 4px 0 12px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.relation-alert {
  margin-bottom: 8px;
}
</style>
