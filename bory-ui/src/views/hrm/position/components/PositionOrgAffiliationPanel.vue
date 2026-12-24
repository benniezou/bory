<script setup lang="ts" name="PositionOrgAffiliationPanel">
/**
 * 岗位组织归属维护
 *
 * - 新增归属默认 approvedHeadcount=0、status=ACTIVE
 * - 解除归属走 updateOrgPosition 写 status=INACTIVE + effectiveEnd，不删除历史记录
 */
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import type { Org, OrgPosition, OrgPositionSaveDTO } from '@/types/api/hrm'
import { addOrgPosition, listOrgPosition, updateOrgPosition } from '@/api/hrm/position/orgPosition'
import { treeOrg } from '@/api/hrm/organization/organization'

const props = defineProps<{
  positionId: string
}>()

const emit = defineEmits<{
  (e: 'changed'): void
}>()

const { proxy } = getCurrentInstance() as any

const records = ref<OrgPosition[]>([])
const loading = ref(false)
const submitting = ref(false)
const orgTree = ref<Org[]>([])
const formRef = ref<FormInstance>()

const form = reactive({
  orgId: null as string | null,
  effectiveStart: '',
  effectiveEnd: null as string | null
})

const rules: FormRules = {
  orgId: [{ required: true, message: '组织不能为空', trigger: 'change' }],
  effectiveStart: [{ required: true, message: '生效日期不能为空', trigger: 'change' }]
}

/** 本地时区的 YYYY-MM-DD */
function today(): string {
  const d = new Date()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${m}-${day}`
}

function flattenOrg(nodes: Org[], out: Org[] = []): Org[] {
  for (const node of nodes) {
    out.push(node)
    if (node.children && node.children.length) {
      flattenOrg(node.children, out)
    }
  }
  return out
}

const orgOptions = computed(() => flattenOrg(orgTree.value))

function orgLabel(id?: string | null): string {
  if (!id) return '-'
  const hit = orgOptions.value.find((o: Org) => o.id === id)
  return hit ? hit.orgName : id
}

function rowStateLabel(row: OrgPosition): string {
  if (row.status !== 'ACTIVE') return '停用'
  const now = today()
  if (row.effectiveStart > now) return '待生效'
  if (row.effectiveEnd && now >= row.effectiveEnd) return '已失效'
  return '生效中'
}

function rowStateType(row: OrgPosition): 'success' | 'info' | 'warning' {
  if (row.status !== 'ACTIVE') return 'info'
  const state = rowStateLabel(row)
  if (state === '生效中') return 'success'
  if (state === '待生效') return 'warning'
  return 'info'
}

function resetForm() {
  form.orgId = null
  form.effectiveStart = today()
  form.effectiveEnd = null
  proxy.resetForm('formRef')
}

function loadOrgTree() {
  treeOrg()
    .then((res) => {
      orgTree.value = res.data || []
    })
    .catch(() => {})
}

function loadRecords() {
  if (!props.positionId) {
    records.value = []
    return
  }
  loading.value = true
  listOrgPosition({ positionId: props.positionId, pageNum: 1, pageSize: 200 })
    .then((res) => {
      records.value = res.rows || []
    })
    .finally(() => {
      loading.value = false
    })
}

function submitAdd() {
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    if (form.effectiveEnd && form.effectiveEnd < form.effectiveStart) {
      ElMessage.warning('失效日期不能早于生效日期')
      return
    }
    submitting.value = true
    const payload: OrgPositionSaveDTO = {
      orgId: form.orgId as string,
      positionId: props.positionId,
      approvedHeadcount: 0,
      warningHeadcount: null,
      effectiveStart: form.effectiveStart,
      effectiveEnd: form.effectiveEnd || null,
      status: 'ACTIVE'
    }
    addOrgPosition(payload)
      .then(() => {
        proxy.$modal.msgSuccess('组织归属已新增')
        resetForm()
        loadRecords()
        emit('changed')
      })
      .finally(() => {
        submitting.value = false
      })
  })
}

function handleRelease(row: OrgPosition) {
  const end = today() < row.effectiveStart ? row.effectiveStart : today()
  ElMessageBox.confirm(
    `确认解除「${orgLabel(row.orgId)}」的组织归属？记录将保留并置为停用（失效日期 ${end}）。`,
    '解除组织归属',
    { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' }
  )
    .then(() => {
      const payload: OrgPositionSaveDTO = {
        id: row.id,
        orgId: row.orgId,
        positionId: row.positionId,
        approvedHeadcount: row.approvedHeadcount ?? 0,
        warningHeadcount: row.warningHeadcount,
        effectiveStart: row.effectiveStart,
        effectiveEnd: end,
        status: 'INACTIVE'
      }
      return updateOrgPosition(payload)
    })
    .then(() => {
      proxy.$modal.msgSuccess('组织归属已解除')
      loadRecords()
      emit('changed')
    })
    .catch(() => {})
}

watch(
  () => props.positionId,
  (id: string) => {
    if (id) {
      resetForm()
      loadOrgTree()
      loadRecords()
    } else {
      records.value = []
    }
  },
  { immediate: true }
)
</script>

<template>
  <div class="position-org-panel">
    <el-form ref="formRef" :model="form" :rules="rules" :inline="true" label-width="80px">
      <el-form-item label="组织" prop="orgId">
        <el-tree-select
          v-model="form.orgId"
          :data="orgTree"
          :props="{ value: 'id', label: 'orgName', children: 'children' }"
          value-key="id"
          check-strictly
          placeholder="选择组织"
          style="width: 220px"
        />
      </el-form-item>
      <el-form-item label="生效日期" prop="effectiveStart">
        <el-date-picker
          v-model="form.effectiveStart"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="生效日期（含）"
          style="width: 160px"
        />
      </el-form-item>
      <el-form-item label="失效日期">
        <el-date-picker
          v-model="form.effectiveEnd"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="留空表示长期"
          style="width: 160px"
        />
      </el-form-item>
      <el-form-item>
        <el-button
          type="primary"
          :loading="submitting"
          icon="Plus"
          v-hasPermi="['hrm:org-position:add']"
          @click="submitAdd"
        >新增归属</el-button>
      </el-form-item>
    </el-form>
    <div class="panel-tip">新增归属默认批准编制为 0，可在「组织岗位编制」页进一步维护编制人数。</div>
    <el-table v-loading="loading" :data="records" border size="small">
      <el-table-column label="组织" min-width="160" show-overflow-tooltip>
        <template #default="{ row }">{{ orgLabel(row.orgId) }}</template>
      </el-table-column>
      <el-table-column prop="approvedHeadcount" label="批准编制" width="90" align="center" />
      <el-table-column prop="effectiveStart" label="生效日期" width="110" align="center" />
      <el-table-column label="失效日期" width="110" align="center">
        <template #default="{ row }">{{ row.effectiveEnd || '长期' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="rowStateType(row)">{{ rowStateLabel(row) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="110" align="center">
        <template #default="{ row }">
          <el-button
            v-if="row.status === 'ACTIVE'"
            link
            type="danger"
            v-hasPermi="['hrm:org-position:edit']"
            @click="handleRelease(row)"
          >解除归属</el-button>
          <span v-else>-</span>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<style scoped>
.panel-tip {
  margin: 4px 0 12px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
</style>
