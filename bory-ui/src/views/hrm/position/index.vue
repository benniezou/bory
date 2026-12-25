<script setup lang="ts" name="Position">
/**
 * HRM 岗位管理
 *
 * - positionCode 修改时由服务端沿用原值（编辑态只读）
 * - 弹窗按「基本信息 / 岗位属性 / 岗位说明及关系」三段组织
 * - 组织归属与岗位上下级关系由独立子面板维护，主表单保存不携带这两类数据
 */
import { ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import type {
  Job,
  JobCategory,
  JobGrade,
  JobLevel,
  Org,
  OrgPosition,
  Position,
  PositionQuery,
  PositionRelation,
  PositionSaveDTO
} from '@/types/api/hrm'
import { addPosition, delPosition, listPosition, updatePosition } from '@/api/hrm/position/position'
import { listJobCategory } from '@/api/hrm/position/jobCategory'
import { listJob } from '@/api/hrm/position/job'
import { listJobLevel } from '@/api/hrm/position/jobLevel'
import { listJobGrade } from '@/api/hrm/position/jobGrade'
import { listOrgPosition } from '@/api/hrm/position/orgPosition'
import { listPositionRelationByPosition } from '@/api/hrm/position/positionRelation'
import { treeOrg } from '@/api/hrm/organization/organization'
import PositionOrgAffiliationPanel from './components/PositionOrgAffiliationPanel.vue'
import PositionRelationPanel from './components/PositionRelationPanel.vue'

const { proxy } = getCurrentInstance() as any

const list = ref<Position[]>([])
const loading = ref(false)
const total = ref(0)
const queryRef = ref<FormInstance>()
const query = reactive<PositionQuery>({
  pageNum: 1,
  pageSize: 10,
  positionCode: undefined,
  positionName: undefined,
  status: undefined
})

/** 辅助下拉与标签数据（列表标签需要能解析停用记录，故不加 status 过滤） */
const jobCategoryOptions = ref<JobCategory[]>([])
const jobOptions = ref<Job[]>([])
const jobLevelOptions = ref<JobLevel[]>([])
const jobGradeOptions = ref<JobGrade[]>([])
const orgTree = ref<Org[]>([])
const positionOptions = ref<Position[]>([])
/** 当前编辑岗位的组织归属与上下级关系记录（用于弹窗摘要） */
const affiliationRecords = ref<OrgPosition[]>([])
const relationRecords = ref<PositionRelation[]>([])
/** 岗位上下级关系加载失败（区别于“暂无关系”，避免静默吞错造成误导） */
const relationLoadFailed = ref(false)

const activeJobCategoryOptions = computed(() =>
  jobCategoryOptions.value.filter((c: JobCategory) => c.status === 'ACTIVE')
)
const activeJobOptions = computed(() =>
  jobOptions.value.filter((j: Job) => j.status === 'ACTIVE')
)
const activeJobLevelOptions = computed(() =>
  jobLevelOptions.value.filter((l: JobLevel) => l.status === 'ACTIVE')
)
const activeJobGradeOptions = computed(() =>
  jobGradeOptions.value.filter((g: JobGrade) => g.status === 'ACTIVE')
)

/* ==================== 新增 / 编辑 ==================== */

const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit'>('create')
const submitting = ref(false)
const formRef = ref<FormInstance>()
const orgPanelVisible = ref(false)
const relationPanelVisible = ref(false)

const form = reactive({
  id: undefined as string | undefined,
  positionCode: '',
  positionName: '',
  positionFullName: '',
  sortOrder: 0 as number | null,
  jobCategoryId: null as string | null,
  jobId: null as string | null,
  jobLevelId: null as string | null,
  jobGradeId: null as string | null,
  description: '',
  qualificationRequired: '',
  status: 'ACTIVE',
  remark: ''
})

const rules: FormRules = {
  positionCode: [
    { required: true, message: '岗位编码不能为空', trigger: 'blur' },
    { max: 32, message: '岗位编码长度不能超过32个字符', trigger: 'blur' }
  ],
  positionName: [
    { required: true, message: '岗位名称不能为空', trigger: 'blur' },
    { max: 100, message: '岗位名称长度不能超过100个字符', trigger: 'blur' }
  ],
  positionFullName: [{ max: 200, message: '岗位全称长度不能超过200个字符', trigger: 'blur' }],
  description: [{ max: 1000, message: '岗位职责长度不能超过1000个字符', trigger: 'blur' }],
  qualificationRequired: [{ max: 1000, message: '任职资格长度不能超过1000个字符', trigger: 'blur' }],
  remark: [{ max: 500, message: '备注长度不能超过500个字符', trigger: 'blur' }]
}

/** 职务按所选职务类别过滤 */
const jobOptionsForCategory = computed(() => {
  if (!form.jobCategoryId) return []
  return activeJobOptions.value.filter((j: Job) => j.jobCategoryId === form.jobCategoryId)
})

const dialogTitle = computed(() => (dialogMode.value === 'create' ? '新增岗位' : '编辑岗位'))

/** 本地时区的 YYYY-MM-DD */
function today(): string {
  const d = new Date()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${m}-${day}`
}

function relationEffectiveNow(row: PositionRelation): boolean {
  if (row.status !== 'ACTIVE') return false
  const now = today()
  return row.effectiveStartDate <= now && (!row.effectiveEndDate || now < row.effectiveEndDate)
}

const currentAffiliations = computed(() => {
  const now = today()
  return affiliationRecords.value.filter((r: OrgPosition) =>
    r.status === 'ACTIVE' && r.effectiveStart <= now && (!r.effectiveEnd || now < r.effectiveEnd)
  )
})

const currentParentRelations = computed(() => {
  const positionId = form.id
  if (!positionId) return []
  return relationRecords.value.filter((r: PositionRelation) =>
    r.childPositionId === positionId && relationEffectiveNow(r)
  )
})

const currentChildRelations = computed(() => {
  const positionId = form.id
  if (!positionId) return []
  return relationRecords.value.filter((r: PositionRelation) =>
    r.parentPositionId === positionId && relationEffectiveNow(r)
  )
})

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

function categoryLabel(id?: string | null): string {
  if (!id) return '-'
  const hit = jobCategoryOptions.value.find((c: JobCategory) => c.id === id)
  return hit ? hit.categoryName : id
}

function jobLabel(id?: string | null): string {
  if (!id) return '-'
  const hit = jobOptions.value.find((j: Job) => j.id === id)
  return hit ? hit.jobName : id
}

function jobLevelLabel(id?: string | null): string {
  if (!id) return '-'
  const hit = jobLevelOptions.value.find((l: JobLevel) => l.id === id)
  return hit ? hit.levelName : id
}

function jobGradeLabel(id?: string | null): string {
  if (!id) return '-'
  const hit = jobGradeOptions.value.find((g: JobGrade) => g.id === id)
  return hit ? hit.gradeName : id
}

function positionLabel(id?: string | null): string {
  if (!id) return '-'
  const hit = positionOptions.value.find((p: Position) => p.id === id)
  return hit ? `${hit.positionName}（${hit.positionCode}）` : id
}

function loadPositionOptions() {
  listPosition({ pageNum: 1, pageSize: 500 })
    .then((res) => {
      positionOptions.value = res.rows || []
    })
    .catch(() => {})
}

function loadReferenceOptions() {
  listJobCategory({ pageNum: 1, pageSize: 500 })
    .then((res) => {
      jobCategoryOptions.value = res.rows || []
    })
    .catch(() => {})
  listJob({ pageNum: 1, pageSize: 500 })
    .then((res) => {
      jobOptions.value = res.rows || []
    })
    .catch(() => {})
  listJobLevel({ pageNum: 1, pageSize: 500 })
    .then((res) => {
      jobLevelOptions.value = res.rows || []
    })
    .catch(() => {})
  listJobGrade({ pageNum: 1, pageSize: 500 })
    .then((res) => {
      jobGradeOptions.value = res.rows || []
    })
    .catch(() => {})
  treeOrg()
    .then((res) => {
      orgTree.value = res.data || []
    })
    .catch(() => {})
  loadPositionOptions()
}

function loadAffiliationRecords(positionId: string) {
  listOrgPosition({ positionId, pageNum: 1, pageSize: 200 })
    .then((res) => {
      affiliationRecords.value = res.rows || []
    })
    .catch(() => {
      affiliationRecords.value = []
    })
}

function loadRelationRecords(positionId: string) {
  relationLoadFailed.value = false
  listPositionRelationByPosition(positionId)
    .then((res) => {
      relationRecords.value = res.data || []
    })
    .catch(() => {
      relationRecords.value = []
      relationLoadFailed.value = true
    })
}

function getList() {
  loading.value = true
  listPosition(query)
    .then((res) => {
      list.value = res.rows || []
      total.value = res.total || 0
    })
    .finally(() => {
      loading.value = false
    })
}

function handleQuery() {
  query.pageNum = 1
  getList()
}

function resetQuery() {
  proxy.resetForm('queryRef')
  handleQuery()
}

function resetForm() {
  form.id = undefined
  form.positionCode = ''
  form.positionName = ''
  form.positionFullName = ''
  form.sortOrder = 0
  form.jobCategoryId = null
  form.jobId = null
  form.jobLevelId = null
  form.jobGradeId = null
  form.description = ''
  form.qualificationRequired = ''
  form.status = 'ACTIVE'
  form.remark = ''
  affiliationRecords.value = []
  relationRecords.value = []
  relationLoadFailed.value = false
  orgPanelVisible.value = false
  relationPanelVisible.value = false
  proxy.resetForm('formRef')
}

function closeSubPanels() {
  orgPanelVisible.value = false
  relationPanelVisible.value = false
}

function handleCategoryChange() {
  if (!form.jobId) return
  if (!form.jobCategoryId) {
    form.jobId = null
    return
  }
  const currentJob = jobOptions.value.find((j: Job) => j.id === form.jobId)
  if (!currentJob || currentJob.jobCategoryId !== form.jobCategoryId) {
    form.jobId = null
  }
}

function openCreate() {
  dialogMode.value = 'create'
  resetForm()
  dialogVisible.value = true
}

function openEdit(row: Position) {
  dialogMode.value = 'edit'
  resetForm()
  form.id = row.id
  form.positionCode = row.positionCode
  form.positionName = row.positionName
  form.positionFullName = row.positionFullName || ''
  form.sortOrder = row.sortOrder ?? 0
  form.jobCategoryId = row.jobCategoryId
  form.jobId = row.jobId
  form.jobLevelId = row.jobLevelId
  form.jobGradeId = row.jobGradeId
  form.description = row.description || ''
  form.qualificationRequired = row.qualificationRequired || ''
  form.status = row.status
  form.remark = row.remark || ''
  loadAffiliationRecords(row.id)
  loadRelationRecords(row.id)
  dialogVisible.value = true
}

function submitForm() {
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    submitting.value = true
    const payload: PositionSaveDTO = {
      id: form.id,
      positionCode: form.positionCode.trim(),
      positionName: form.positionName.trim(),
      positionFullName: form.positionFullName.trim() || null,
      sortOrder: form.sortOrder,
      jobCategoryId: form.jobCategoryId || null,
      jobId: form.jobId || null,
      jobLevelId: form.jobLevelId || null,
      jobGradeId: form.jobGradeId || null,
      description: form.description.trim() || null,
      qualificationRequired: form.qualificationRequired.trim() || null,
      status: form.status,
      remark: form.remark.trim() || null
    }
    const action = dialogMode.value === 'create' ? addPosition(payload) : updatePosition(payload)
    action
      .then(() => {
        proxy.$modal.msgSuccess(dialogMode.value === 'create' ? '岗位已新增' : '岗位已更新')
        dialogVisible.value = false
        getList()
        loadPositionOptions()
      })
      .finally(() => {
        submitting.value = false
      })
  })
}

function handleDelete(row: Position) {
  ElMessageBox.confirm(`确认删除岗位「${row.positionName}」？删除后不可恢复。`, '删除岗位', {
    type: 'warning',
    confirmButtonText: '确定',
    cancelButtonText: '取消'
  })
    .then(() => delPosition(row.id))
    .then(() => {
      proxy.$modal.msgSuccess('岗位已删除')
      getList()
      loadPositionOptions()
    })
    .catch(() => {})
}

function handleAffiliationChanged() {
  if (form.id) loadAffiliationRecords(form.id)
}

function handleRelationChanged() {
  if (form.id) loadRelationRecords(form.id)
}

onMounted(() => {
  getList()
  loadReferenceOptions()
})
</script>

<template>
  <div class="app-container">
    <el-card shadow="never">
      <el-form ref="queryRef" :model="query" :inline="true">
        <el-form-item label="岗位编码" prop="positionCode">
          <el-input v-model="query.positionCode" placeholder="岗位编码" clearable style="width: 160px" @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="岗位名称" prop="positionName">
          <el-input v-model="query.positionName" placeholder="岗位名称" clearable style="width: 160px" @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
            <el-option label="启用" value="ACTIVE" />
            <el-option label="停用" value="INACTIVE" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
          <el-button icon="Refresh" @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>

      <el-row :gutter="10" class="mb8">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Plus" v-hasPermi="['hrm:position:add']" @click="openCreate">新增</el-button>
        </el-col>
      </el-row>

      <el-table v-loading="loading" :data="list" border size="small">
        <el-table-column prop="positionCode" label="岗位编码" min-width="120" show-overflow-tooltip />
        <el-table-column prop="positionName" label="岗位名称" min-width="140" show-overflow-tooltip />
        <el-table-column prop="positionFullName" label="岗位全称" min-width="160" show-overflow-tooltip />
        <el-table-column label="职务类别" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ categoryLabel(row.jobCategoryId) }}</template>
        </el-table-column>
        <el-table-column label="职务" min-width="120" show-overflow-tooltip>
          <template #default="{ row }">{{ jobLabel(row.jobId) }}</template>
        </el-table-column>
        <el-table-column label="职级" min-width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ jobLevelLabel(row.jobLevelId) }}</template>
        </el-table-column>
        <el-table-column label="职等" min-width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ jobGradeLabel(row.jobGradeId) }}</template>
        </el-table-column>
        <el-table-column prop="sortOrder" label="显示顺序" width="90" align="center" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'ACTIVE' ? 'success' : 'info'">
              {{ row.status === 'ACTIVE' ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
        <el-table-column label="操作" width="140" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" icon="Edit" v-hasPermi="['hrm:position:edit']" @click="openEdit(row)">修改</el-button>
            <el-button link type="danger" icon="Delete" v-hasPermi="['hrm:position:remove']" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-show="total > 0"
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        class="hrm-pagination"
        @size-change="handleQuery"
        @current-change="getList"
      />
    </el-card>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="820px" append-to-body @closed="closeSubPanels">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
        <el-divider content-position="left">基本信息</el-divider>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="岗位编码" prop="positionCode">
              <!-- 修改时服务端沿用原值（PositionServiceImpl.update 强制写回 positionCode） -->
              <el-input v-model="form.positionCode" placeholder="请输入岗位编码" maxlength="32" :disabled="dialogMode === 'edit'" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="岗位名称" prop="positionName">
              <el-input v-model="form.positionName" placeholder="请输入岗位名称" maxlength="100" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="岗位全称" prop="positionFullName">
              <el-input v-model="form.positionFullName" placeholder="请输入岗位全称" maxlength="200" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="显示顺序">
              <el-input-number v-model="form.sortOrder" controls-position="right" :min="0" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-select v-model="form.status" style="width: 100%">
                <el-option label="启用" value="ACTIVE" />
                <el-option label="停用" value="INACTIVE" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="所属组织">
              <div class="summary-line">
                <template v-if="dialogMode === 'create'">
                  <span class="summary-empty">保存岗位后可维护组织归属</span>
                </template>
                <template v-else>
                  <template v-if="currentAffiliations.length">
                    <el-tag v-for="a in currentAffiliations" :key="a.id" size="small" class="summary-tag">
                      {{ orgLabel(a.orgId) }}（编制 {{ a.approvedHeadcount ?? 0 }}）
                    </el-tag>
                  </template>
                  <span v-else class="summary-empty">暂无当前生效归属</span>
                  <el-button
                    link
                    type="primary"
                    v-hasPermi="['hrm:org-position:list']"
                    @click="orgPanelVisible = true"
                  >维护组织归属</el-button>
                </template>
              </div>
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">岗位属性</el-divider>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="职务类别">
              <el-select
                v-model="form.jobCategoryId"
                placeholder="请选择启用中的职务类别"
                clearable
                filterable
                style="width: 100%"
                @change="handleCategoryChange"
              >
                <el-option
                  v-for="c in activeJobCategoryOptions"
                  :key="c.id"
                  :label="`${c.categoryName}（${c.categoryCode}）`"
                  :value="c.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="职务">
              <el-select
                v-model="form.jobId"
                :disabled="!form.jobCategoryId"
                :placeholder="form.jobCategoryId ? '请选择职务' : '请先选择职务类别'"
                clearable
                filterable
                style="width: 100%"
              >
                <el-option
                  v-for="j in jobOptionsForCategory"
                  :key="j.id"
                  :label="`${j.jobName}（${j.jobCode}）`"
                  :value="j.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="职级">
              <el-select v-model="form.jobLevelId" placeholder="请选择启用中的职级" clearable filterable style="width: 100%">
                <el-option
                  v-for="l in activeJobLevelOptions"
                  :key="l.id"
                  :label="`${l.levelName}（${l.levelCode}）`"
                  :value="l.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="职等">
              <el-select v-model="form.jobGradeId" placeholder="请选择启用中的职等" clearable filterable style="width: 100%">
                <el-option
                  v-for="g in activeJobGradeOptions"
                  :key="g.id"
                  :label="`${g.gradeName}（${g.gradeCode}）`"
                  :value="g.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">岗位说明及关系</el-divider>
        <el-form-item label="岗位职责" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            maxlength="1000"
            show-word-limit
            placeholder="请输入岗位职责"
          />
        </el-form-item>
        <el-form-item label="任职资格" prop="qualificationRequired">
          <el-input
            v-model="form.qualificationRequired"
            type="textarea"
            :rows="3"
            maxlength="1000"
            show-word-limit
            placeholder="请输入任职资格"
          />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            maxlength="500"
            show-word-limit
            placeholder="请输入备注"
          />
        </el-form-item>
        <el-form-item label="上级岗位">
          <div class="summary-line">
            <template v-if="dialogMode === 'create'">
              <span class="summary-empty">保存岗位后可维护上下级关系</span>
            </template>
            <template v-else>
              <template v-if="currentParentRelations.length">
                <el-tag v-for="r in currentParentRelations" :key="r.id" size="small" class="summary-tag">
                  {{ positionLabel(r.parentPositionId) }}
                </el-tag>
              </template>
              <span v-else-if="relationLoadFailed" class="summary-empty summary-error">岗位上下级关系加载失败，请稍后重试</span>
              <span v-else class="summary-empty">暂无当前生效上级岗位</span>
            </template>
          </div>
        </el-form-item>
        <el-form-item label="下级岗位">
          <div class="summary-line">
            <template v-if="dialogMode === 'create'">
              <span class="summary-empty">保存岗位后可维护上下级关系</span>
            </template>
            <template v-else>
              <template v-if="currentChildRelations.length">
                <el-tag v-for="r in currentChildRelations" :key="r.id" size="small" type="success" class="summary-tag">
                  {{ positionLabel(r.childPositionId) }}
                </el-tag>
              </template>
              <span v-else-if="relationLoadFailed" class="summary-empty summary-error">岗位上下级关系加载失败，请稍后重试</span>
              <span v-else class="summary-empty">暂无当前生效下级岗位</span>
            </template>
          </div>
        </el-form-item>
        <el-form-item v-if="dialogMode === 'edit'" label="岗位关系">
          <el-button
            type="primary"
            plain
            size="small"
            v-hasPermi="['hrm:position-relation:list']"
            @click="relationPanelVisible = true"
          >维护上下级关系</el-button>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button type="primary" :loading="submitting" @click="submitForm">确 定</el-button>
        <el-button @click="dialogVisible = false">取 消</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="orgPanelVisible" title="维护组织归属" width="880px" append-to-body>
      <PositionOrgAffiliationPanel
        v-if="form.id"
        :position-id="form.id || ''"
        @changed="handleAffiliationChanged"
      />
    </el-dialog>

    <el-dialog v-model="relationPanelVisible" title="维护上下级关系" width="900px" append-to-body>
      <PositionRelationPanel
        v-if="form.id"
        :position-id="form.id || ''"
        @changed="handleRelationChanged"
      />
    </el-dialog>
  </div>
</template>

<style scoped>
.hrm-pagination {
  margin-top: 14px;
  justify-content: flex-end;
}
.summary-line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  min-height: 24px;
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
</style>
