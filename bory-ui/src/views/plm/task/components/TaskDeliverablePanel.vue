<script setup lang="ts" name="PmTaskDeliverablePanel">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * 任务-交付物关系面板（A03 §8 四关系 + 一期两列唯一）
 *
 * - 四关系：PRODUCES/CONTRIBUTES/USES/VERIFIES；PRODUCES 可设 primaryFlag=1 主关系，
 *   同一交付物仅允许一条主关系（前端仅做引导，唯一性由服务端校验）
 * - 关系建立/解除沿用任务编辑或交付物编辑权限（服务端 @PreAuthorize hasAnyPermi）
 * - 无 pm:deliverable:list 权限时列表仅展示交付物 ID，新增时降级为手输交付物 ID
 */
import { ElMessageBox } from 'element-plus'
import type { TaskDeliverableLink, TaskDeliverableLinkForm, TaskDeliverableRelationType } from '@/types/api/plm/deliverable'
import type { ProjectDeliverable } from '@/types/api/plm/deliverable'
import {
  addTaskDeliverableLink,
  delTaskDeliverableLink,
  listDeliverable,
  listTaskDeliverableLinks,
} from '@/api/plm/deliverable'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{ taskId: string; projectId?: string }>()

const { proxy } = getCurrentInstance() as any

const canQuery = checkPermi(['pm:task:query', 'pm:deliverable:query'])
const canEdit = checkPermi(['pm:task:edit', 'pm:deliverable:edit'])
const canListDeliverable = checkPermi(['pm:deliverable:list'])

const loading = ref(false)
const links = ref<TaskDeliverableLink[]>([])
const deliverableOptions = ref<ProjectDeliverable[]>([])
const optionsError = ref('')
const optionsLoading = ref(false)

const relationOptions: Array<{ value: TaskDeliverableRelationType; label: string; tip: string }> = [
  { value: 'PRODUCES', label: 'PRODUCES（产出）', tip: '进度归属主关系仅允许 PRODUCES' },
  { value: 'CONTRIBUTES', label: 'CONTRIBUTES（贡献）', tip: '支撑产出但不作为主归属' },
  { value: 'USES', label: 'USES（使用）', tip: '任务使用该交付物' },
  { value: 'VERIFIES', label: 'VERIFIES（验证）', tip: '任务验证该交付物' },
]

function isIdText(value?: string): boolean {
  return !!value && /^\d+$/.test(String(value).trim())
}

function relationLabel(type?: string): string {
  return relationOptions.find((item) => item.value === type)?.label || type || '-'
}

function deliverableLabel(id?: string): string {
  const hit = deliverableOptions.value.find((item: ProjectDeliverable) => String(item.id) === String(id))
  if (!hit) return `#${id || '-'}`
  return [hit.deliverableCode, hit.deliverableName].filter(Boolean).join(' - ') || `#${id}`
}

async function loadDeliverableOptions() {
  if (!canListDeliverable || !props.projectId) {
    deliverableOptions.value = []
    return
  }
  optionsLoading.value = true
  try {
    const res: any = await listDeliverable({ projectId: props.projectId, pageNum: 1, pageSize: 200 })
    deliverableOptions.value = res.rows || []
    optionsError.value = ''
  } catch {
    deliverableOptions.value = []
    optionsError.value = '当前项目交付物列表加载失败，新增关系时已降级为手工输入交付物 ID。'
  } finally {
    optionsLoading.value = false
  }
}

async function load() {
  if (!props.taskId) return
  if (!canQuery) {
    links.value = []
    return
  }
  loading.value = true
  try {
    const res = await listTaskDeliverableLinks(props.taskId)
    links.value = res.data || []
  } finally {
    loading.value = false
  }
}

watch(
  () => [props.taskId, props.projectId],
  () => {
    load()
    loadDeliverableOptions()
  },
  { immediate: true },
)

/* ================= 新增关系 ================= */

const addVisible = ref(false)
const addSubmitting = ref(false)
const addForm = reactive<TaskDeliverableLinkForm>({
  deliverableId: '',
  relationType: 'PRODUCES',
  primaryFlag: 0,
  remark: '',
})

function handleOpenAdd() {
  addForm.deliverableId = ''
  addForm.relationType = 'PRODUCES'
  addForm.primaryFlag = 0
  addForm.remark = ''
  addVisible.value = true
  loadDeliverableOptions()
}

function handleRelationChange(value: string) {
  if (value !== 'PRODUCES') addForm.primaryFlag = 0
}

async function submitAdd() {
  if (!isIdText(addForm.deliverableId)) {
    proxy?.$modal.msgWarning('请填写数字形式的交付物 ID')
    return
  }
  const primaryFlag = addForm.relationType === 'PRODUCES' && addForm.primaryFlag === 1 ? 1 : 0
  addSubmitting.value = true
  try {
    await addTaskDeliverableLink(props.taskId, {
      deliverableId: addForm.deliverableId.trim(),
      relationType: addForm.relationType,
      primaryFlag,
      remark: addForm.remark?.trim() || undefined,
    })
    proxy?.$modal.msgSuccess('任务-交付物关系已建立')
    addVisible.value = false
    load()
  } finally {
    addSubmitting.value = false
  }
}

/* ================= 解除关系 ================= */

function handleRemove(row: TaskDeliverableLink) {
  if (!row.id) return
  const extra = row.primaryFlag === 1 ? '该关系为 PRODUCES 主关系，解除后进度归属将不再计入。' : ''
  proxy?.$modal
    .confirm(`是否解除与交付物 ${deliverableLabel(row.deliverableId)} 的「${relationLabel(row.relationType)}」关系？${extra}`)
    .then(() => delTaskDeliverableLink(props.taskId, row.id!))
    .then(() => {
      proxy?.$modal.msgSuccess('已解除关系（逻辑删除留痕）')
      load()
    })
    .catch(() => {})
}
</script>

<template>
  <div v-loading="loading">
    <div class="section-title">
      <span>任务-交付物关系</span>
      <el-button v-if="canEdit" type="primary" size="small" plain icon="Plus" @click="handleOpenAdd">建立关系</el-button>
    </div>
    <el-alert v-if="!canQuery" type="warning" :closable="false" class="mb8">
      <template #title>当前账号缺少任务/交付物查询权限（pm:task:query / pm:deliverable:query），未发起关系列表请求。</template>
    </el-alert>
    <template v-else>
      <el-alert type="info" :closable="false" show-icon class="mb8">
        <template #title>
          四关系：PRODUCES（产出）/ CONTRIBUTES（贡献）/ USES（使用）/ VERIFIES（验证）；
          一期同一任务与交付物两列唯一；primaryFlag=1 仅允许 PRODUCES 且同一交付物仅一条主关系。
        </template>
      </el-alert>
      <el-table :data="links" border size="small" empty-text="暂无任务-交付物关系">
        <el-table-column label="交付物" min-width="210" show-overflow-tooltip>
          <template #default="scope">{{ deliverableLabel(scope.row.deliverableId) }}</template>
        </el-table-column>
        <el-table-column label="关系类型" width="150" align="center">
          <template #default="scope">
            <el-tag size="small" :type="scope.row.relationType === 'PRODUCES' ? 'success' : 'info'">
              {{ relationLabel(scope.row.relationType) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="主关系" width="100" align="center">
          <template #default="scope">
            <el-tag v-if="scope.row.primaryFlag === 1" size="small" type="warning">主关系</el-tag>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="备注" prop="remark" min-width="150" show-overflow-tooltip />
        <el-table-column label="建立人" width="120" align="center">
          <template #default="scope">{{ scope.row.linkedBy ? '#' + scope.row.linkedBy : '-' }}</template>
        </el-table-column>
        <el-table-column label="建立时间" width="165" align="center">
          <template #default="scope">{{ scope.row.linkedAt ? String(scope.row.linkedAt).replace('T', ' ').slice(0, 19) : '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" align="center" fixed="right">
          <template #default="scope">
            <el-button v-if="canEdit" link type="danger" @click="handleRemove(scope.row)">解除</el-button>
            <span v-else>-</span>
          </template>
        </el-table-column>
      </el-table>
    </template>

    <el-dialog v-model="addVisible" title="建立任务-交付物关系" width="620px" append-to-body>
      <el-alert v-if="!canListDeliverable" type="info" :closable="false" show-icon class="mb8">
        <template #title>当前账号缺少交付物列表权限（pm:deliverable:list），已降级为手工输入交付物 ID；不影响关系建立权限校验。</template>
      </el-alert>
      <el-alert v-if="optionsError" type="warning" :closable="false" show-icon class="mb8">
        <template #title>{{ optionsError }}</template>
      </el-alert>
      <el-form :model="addForm" label-width="110px">
        <el-form-item label="交付物" required>
          <el-select
            v-if="canListDeliverable && deliverableOptions.length > 0"
            v-model="addForm.deliverableId"
            filterable
            allow-create
            default-first-option
            :loading="optionsLoading"
            placeholder="选择本项目交付物或输入交付物 ID"
            style="width: 100%"
          >
            <el-option
              v-for="item in deliverableOptions"
              :key="item.id!"
              :label="`${item.deliverableCode || ''} ${item.deliverableName || ''}（#${item.id}）`"
              :value="String(item.id)"
            />
          </el-select>
          <el-input v-else v-model="addForm.deliverableId" placeholder="数字形式的交付物 ID" clearable />
        </el-form-item>
        <el-form-item label="关系类型" required>
          <el-select v-model="addForm.relationType" placeholder="选择关系类型" style="width: 100%" @change="handleRelationChange">
            <el-option
              v-for="item in relationOptions"
              :key="item.value"
              :label="`${item.label} — ${item.tip}`"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="进度归属主关系">
          <el-switch
            v-model="addForm.primaryFlag"
            :active-value="1"
            :inactive-value="0"
            :disabled="addForm.relationType !== 'PRODUCES'"
          />
          <span class="form-tip inline">
            {{ addForm.relationType === 'PRODUCES' ? '同一交付物全项目仅允许一条主关系，由服务端校验' : '仅 PRODUCES 关系可设主关系' }}
          </span>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="addForm.remark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="可选" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="addVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="addSubmitting" @click="submitAdd">确定</BzButton>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.mb8 {
  margin-bottom: 8px;
}
.section-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
  margin: 14px 0 8px;
}
.form-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
}
.form-tip.inline {
  margin-left: 8px;
}
</style>
