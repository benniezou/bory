<script setup lang="ts" name="ProjectDeliverable">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * 项目交付物（A03）
 *
 * - 交付要求主档：新增/编辑含十四项属性中已落库字段（sourceType/authorityModule/authorityObjectId/authorityVersion/requiredFlag/acceptRequired/...）
 * - 交付状态推进：遗留审核/交付动作 + 版本链（新建/提交/评审/撤回）+ 豁免/移交
 * - 终态交付状态：DELIVERED / ACCEPTED / HANDOVER / WAIVED 不可删除
 * - 详情抽屉六页签：基本信息/版本记录/任务关系/验收记录/来源追溯/阶段门引用（含八项可解释信息）
 * - NOT_APPLICABLE 批准载体未落库（PM-G56）、阶段门 targetSnapshot 缺失（PM-G45）均如实提示不伪造
 */
import type {
  DeliverableWaiveForm,
  ProjectDeliverable,
  ProjectDeliverableDeliverForm,
  ProjectDeliverableForm,
  ProjectDeliverableQuery,
  ProjectDeliverableReviewForm,
  ProjectPhaseOption,
} from '@/types/api/plm/deliverable'
import {
  addDeliverable,
  delDeliverable,
  deliverDeliverable,
  handoverDeliverable,
  listDeliverable,
  listProjectPhase,
  reviewDeliverable,
  updateDeliverable,
  waiveDeliverable,
} from '@/api/plm/deliverable'
import { listProject } from '@/api/plm/project'
import { listUser } from '@/api/system/access/user'
import type { User } from '@/types/api/system/access/user'
import ProjectSelect from '@/views/plm/shared/ProjectSelect.vue'
import DeliverableDetailDrawer from './components/DeliverableDetailDrawer.vue'
import { checkPermi } from '@/utils/permission'
import { useRoute } from 'vue-router'

const { proxy } = getCurrentInstance() as any
const route = useRoute()
const initialProjectId = typeof route.query.projectId === 'string' ? route.query.projectId : undefined
const { erp_pm_deliverable_type, erp_pm_deliverable_review_status, erp_pm_delivery_status } = useDict(
  'erp_pm_deliverable_type',
  'erp_pm_deliverable_review_status',
  'erp_pm_delivery_status',
)

const loading = ref(false)
const showSearch = ref(true)
const list = ref<ProjectDeliverable[]>([])
const total = ref(0)
const selectedIds = ref<string[]>([])

const query = reactive<ProjectDeliverableQuery>({
  pageNum: 1,
  pageSize: 10,
  projectId: initialProjectId,
  deliverableType: undefined,
  sourceType: undefined,
  reviewStatus: undefined,
  deliveryStatus: undefined,
  deliverableCode: undefined,
  deliverableName: undefined,
})

const projectNames = ref<Record<string, string>>({})
const userOptions = ref<any[]>([])
const phaseCache = reactive<Record<string, ProjectPhaseOption[]>>({})
const phaseLoading = reactive<Record<string, boolean>>({})
const queryPhaseOptions = ref<ProjectPhaseOption[]>([])

function loadProjectNames() {
  if (!checkPermi(['pm:project:list'])) return
  listProject({ pageNum: 1, pageSize: 500 })
    .then((res) => {
      const map: Record<string, string> = {}
      ;(res.rows || []).forEach((item) => {
        if (item.id) map[item.id] = [item.projectNo, item.projectName].filter(Boolean).join(' - ')
      })
      projectNames.value = map
    })
    .catch(() => {})
}

function loadUsers() {
  listUser({ pageNum: 1, pageSize: 100, status: '0' })
    .then((res) => {
      userOptions.value = res.rows || []
    })
    .catch(() => {})
}

function projectLabel(projectId?: string): string {
  if (!projectId) return '-'
  return projectNames.value[projectId] || projectId
}

function userName(userId?: string): string {
  if (!userId) return '-'
  const hit = userOptions.value.find((item: User) => String(item.userId) === String(userId))
  return hit ? hit.cnName || hit.userName : userId
}

function ensurePhases(projectId?: string): Promise<ProjectPhaseOption[]> {
  if (!projectId) return Promise.resolve([])
  if (phaseCache[projectId]) return Promise.resolve(phaseCache[projectId])
  if (phaseLoading[projectId]) return Promise.resolve([])
  phaseLoading[projectId] = true
  return listProjectPhase(projectId)
    .then((res) => {
      phaseCache[projectId] = res.data || []
      return phaseCache[projectId]
    })
    .catch(() => [])
    .finally(() => {
      phaseLoading[projectId] = false
    })
}

function phaseLabelText(projectId?: string, phaseId?: string): string {
  if (!phaseId) return '-'
  const options = projectId ? phaseCache[projectId] : undefined
  const hit = options?.find((item: ProjectPhaseOption) => item.id === phaseId)
  return hit ? [hit.phaseCode, hit.phaseName].filter(Boolean).join(' - ') || hit.phaseName || phaseId : phaseId
}

function phaseLabel(row: ProjectDeliverable): string {
  return phaseLabelText(row.projectId, row.phaseId)
}

watch(
  () => query.projectId,
  (projectId: string | undefined, oldProjectId: string | undefined) => {
    if (projectId === oldProjectId) return
    query.phaseId = undefined
    queryPhaseOptions.value = []
    ensurePhases(projectId).then((options) => {
      queryPhaseOptions.value = options
    })
  },
)

/** 终态交付状态：已交付/已验收/已移交/已豁免 */
function isDeliveryFinal(deliveryStatus?: string): boolean {
  return ['DELIVERED', 'ACCEPTED', 'HANDOVER', 'WAIVED'].includes(deliveryStatus || '')
}

const sourceTypeLabel = (v?: string) => (v === 'REFERENCE' ? 'REFERENCE' : v === 'NATIVE' ? 'NATIVE' : v || '-')

function getList() {
  loading.value = true
  listDeliverable({ ...query })
    .then((res) => {
      list.value = res.rows || []
      total.value = res.total || 0
      const projectIds = Array.from(
        new Set(list.value.map((item: ProjectDeliverable) => item.projectId).filter(Boolean) as string[]),
      ).slice(0, 10)
      projectIds.forEach((projectId) => {
        ensurePhases(projectId)
      })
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
  proxy?.resetForm('queryRef')
  handleQuery()
}

function handleSelectionChange(rows: ProjectDeliverable[]) {
  selectedIds.value = rows.map((item) => item.id!).filter(Boolean)
}

// ===== 详情抽屉 =====
const detailVisible = ref(false)
const detailId = ref<string>()
const detailProjectText = ref('')
const detailPhaseText = ref('')

function handleDetail(row: ProjectDeliverable) {
  detailId.value = row.id
  detailProjectText.value = projectLabel(row.projectId)
  detailPhaseText.value = phaseLabel(row)
  detailVisible.value = true
}

// ===== 新增 / 编辑 =====
const formVisible = ref(false)
const formSubmitting = ref(false)
const formRef = ref()
const formTitle = ref('新增交付物')
const formPhaseOptions = ref<ProjectPhaseOption[]>([])

const form = reactive<ProjectDeliverableForm>({
  id: undefined,
  version: undefined,
  projectId: undefined,
  phaseId: undefined,
  deliverableName: undefined,
  deliverableType: 'DOCUMENT',
  sourceType: 'NATIVE',
  authorityModule: undefined,
  authorityObjectId: undefined,
  authorityVersion: undefined,
  ownerDeptId: undefined,
  requiredFlag: 1,
  acceptRequired: 1,
  productId: undefined,
  sortNo: 0,
  sopVersionId: undefined,
  fileId: undefined,
  versionNo: undefined,
  ownerUserId: undefined,
  remark: undefined,
})

function optionalPositiveIdValidator(_rule: any, value: string, callback: (error?: Error) => void) {
  if (!value) {
    callback()
    return
  }
  if (!/^\d+$/.test(String(value)) || Number(value) <= 0) {
    callback(new Error('必须为正整数ID'))
    return
  }
  callback()
}

const formRules = computed(() => ({
  projectId: [{ required: true, message: '请选择项目', trigger: 'change' }],
  deliverableName: [{ required: true, message: '交付物名称不能为空', trigger: 'blur' }],
  deliverableType: [{ required: true, message: '请选择交付物类型', trigger: 'change' }],
  sourceType: [{ required: true, message: '请选择交付模式', trigger: 'change' }],
  authorityModule:
    form.sourceType === 'REFERENCE' ? [{ required: true, message: 'REFERENCE 必须选择权威模块', trigger: 'change' }] : [],
  authorityObjectId:
    form.sourceType === 'REFERENCE' ? [{ required: true, message: 'REFERENCE 必须填写权威对象ID', trigger: 'blur' }] : [],
  authorityVersion:
    form.sourceType === 'REFERENCE' ? [{ required: true, message: 'REFERENCE 必须填写权威版本号', trigger: 'blur' }] : [],
  fileId: [{ validator: optionalPositiveIdValidator, trigger: 'blur' }],
  ownerDeptId: [{ validator: optionalPositiveIdValidator, trigger: 'blur' }],
  productId: [{ validator: optionalPositiveIdValidator, trigger: 'blur' }],
  sopVersionId: [{ validator: optionalPositiveIdValidator, trigger: 'blur' }],
}))

const authorityModules = [
  'PLM_DRAWING',
  'MATERIAL_BOM',
  'SOP',
  'QMS_INSPECTION',
  'EAM_ASSET',
  'PM_REQUIREMENT',
  'PM_PROTOTYPE',
]

function resetFormModel() {
  Object.assign(form, {
    id: undefined,
    version: undefined,
    projectId: undefined,
    phaseId: undefined,
    deliverableName: undefined,
    deliverableType: 'DOCUMENT',
    sourceType: 'NATIVE',
    authorityModule: undefined,
    authorityObjectId: undefined,
    authorityVersion: undefined,
    ownerDeptId: undefined,
    requiredFlag: 1,
    acceptRequired: 1,
    productId: undefined,
    sortNo: 0,
    sopVersionId: undefined,
    fileId: undefined,
    versionNo: undefined,
    ownerUserId: undefined,
    remark: undefined,
  })
  formPhaseOptions.value = []
}

function onFormProjectChange(projectId?: string) {
  if (!form.id) form.phaseId = undefined
  formPhaseOptions.value = []
  ensurePhases(projectId).then((options) => {
    formPhaseOptions.value = options
  })
}

function handleAdd() {
  resetFormModel()
  formTitle.value = '新增交付物'
  formVisible.value = true
  nextTick(() => formRef.value?.clearValidate())
}

function handleUpdate(row: ProjectDeliverable) {
  resetFormModel()
  Object.assign(form, {
    id: row.id,
    version: row.version,
    projectId: row.projectId,
    phaseId: row.phaseId,
    deliverableName: row.deliverableName,
    deliverableType: row.deliverableType || 'DOCUMENT',
    sourceType: row.sourceType || 'NATIVE',
    authorityModule: row.authorityModule,
    authorityObjectId: row.authorityObjectId,
    authorityVersion: row.authorityVersion,
    ownerDeptId: row.ownerDeptId,
    requiredFlag: row.requiredFlag ?? 1,
    acceptRequired: row.acceptRequired ?? 1,
    productId: row.productId,
    sortNo: row.sortNo ?? 0,
    sopVersionId: row.sopVersionId,
    fileId: row.fileId,
    versionNo: row.versionNo,
    ownerUserId: row.ownerUserId,
    remark: row.remark,
  })
  ensurePhases(row.projectId).then((options) => {
    formPhaseOptions.value = options
  })
  formTitle.value = `编辑交付物（${row.deliverableCode || ''}）`
  formVisible.value = true
  nextTick(() => formRef.value?.clearValidate())
}

async function submitForm() {
  const valid = await formRef.value
    .validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return
  formSubmitting.value = true
  try {
    if (form.id) {
      await updateDeliverable({ ...form })
      proxy?.$modal.msgSuccess('修改成功')
    } else {
      await addDeliverable({ ...form })
      proxy?.$modal.msgSuccess('新增成功，交付状态为「已计划」')
    }
    formVisible.value = false
    getList()
  } finally {
    formSubmitting.value = false
  }
}

// ===== 审核 =====
const reviewVisible = ref(false)
const reviewSubmitting = ref(false)
const reviewRef = ref()
const reviewTarget = ref<ProjectDeliverable>({})

const reviewForm = reactive<ProjectDeliverableReviewForm>({
  version: undefined,
  reviewStatus: 'APPROVED',
  remark: undefined,
})

const reviewRules = computed(() => ({
  reviewStatus: [{ required: true, message: '请选择审核结论', trigger: 'change' }],
  remark: reviewForm.reviewStatus === 'REJECTED' ? [{ required: true, message: '驳回原因不能为空', trigger: 'blur' }] : [],
}))

function handleReview(row: ProjectDeliverable) {
  reviewTarget.value = row
  Object.assign(reviewForm, { version: row.version, reviewStatus: 'APPROVED', remark: undefined })
  reviewVisible.value = true
  nextTick(() => reviewRef.value?.clearValidate())
}

async function submitReview() {
  const valid = await reviewRef.value
    .validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return
  reviewSubmitting.value = true
  try {
    await reviewDeliverable(reviewTarget.value.id!, { ...reviewForm })
    proxy?.$modal.msgSuccess(reviewForm.reviewStatus === 'APPROVED' ? '审核通过' : '已驳回')
    reviewVisible.value = false
    getList()
  } finally {
    reviewSubmitting.value = false
  }
}

// ===== 交付 =====
function handleDeliver(row: ProjectDeliverable) {
  proxy?.$modal
    .prompt(`确认交付「${row.deliverableName || row.deliverableCode}」？可填写交付说明（可选）`)
    .then((res: any) => {
      const data: ProjectDeliverableDeliverForm = { version: row.version, remark: res?.value || undefined }
      return deliverDeliverable(row.id!, data).then(() => {
        proxy?.$modal.msgSuccess('交付成功')
        getList()
      })
    })
    .catch(() => {})
}

// ===== 豁免 =====
const waiveVisible = ref(false)
const waiveSubmitting = ref(false)
const waiveRef = ref()
const waiveTarget = ref<ProjectDeliverable>({})
const waiveForm = reactive<DeliverableWaiveForm>({ reason: '', version: undefined })
const waiveRules = {
  reason: [
    { required: true, message: '豁免原因不能为空', trigger: 'blur' },
    { max: 500, message: '不能超过 500 字', trigger: 'blur' },
  ],
}

function handleWaive(row: ProjectDeliverable) {
  if (row.deliveryStatus === 'HANDOVER') {
    proxy?.$modal.msgWarning('已移交交付物不可豁免（服务端守卫）')
    return
  }
  waiveTarget.value = row
  Object.assign(waiveForm, { reason: '', version: row.version })
  waiveVisible.value = true
  nextTick(() => waiveRef.value?.clearValidate())
}

async function submitWaive() {
  const valid = await waiveRef.value
    .validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return
  waiveSubmitting.value = true
  try {
    await waiveDeliverable(waiveTarget.value.id!, { reason: waiveForm.reason.trim(), version: waiveForm.version })
    proxy?.$modal.msgSuccess('已豁免（原因已留痕）')
    waiveVisible.value = false
    getList()
  } finally {
    waiveSubmitting.value = false
  }
}

// ===== 移交 =====
const handoverVisible = ref(false)
const handoverSubmitting = ref(false)
const handoverTarget = ref<ProjectDeliverable>({})
const handoverForm = reactive({ remark: '' })

function handleHandover(row: ProjectDeliverable) {
  handoverTarget.value = row
  handoverForm.remark = ''
  handoverVisible.value = true
}

async function submitHandover() {
  handoverSubmitting.value = true
  try {
    await handoverDeliverable(handoverTarget.value.id!, {
      version: handoverTarget.value.version,
      remark: handoverForm.remark || undefined,
    })
    proxy?.$modal.msgSuccess('移交完成：已验收版本冻结，交付状态置 HANDOVER')
    handoverVisible.value = false
    getList()
  } finally {
    handoverSubmitting.value = false
  }
}

// ===== 删除 =====
function handleDelete(row?: ProjectDeliverable) {
  const ids = row?.id ? [row.id] : selectedIds.value
  if (!ids.length) {
    proxy?.$modal.msgWarning('请选择要删除的交付物')
    return
  }
  proxy?.$modal
    .confirm(`是否确认删除选中的 ${ids.length} 条交付物？已交付/已验收/已移交/已豁免的交付物不允许删除。`)
    .then(() => delDeliverable(ids))
    .then(() => {
      proxy?.$modal.msgSuccess('删除成功')
      getList()
    })
    .catch(() => {})
}

loadProjectNames()
loadUsers()
if (initialProjectId) {
  ensurePhases(initialProjectId).then((options) => {
    queryPhaseOptions.value = options
  })
}
getList()
</script>

<template>
  <div class="app-container">
    <el-form ref="queryRef" v-show="showSearch" :model="query" inline>
      <el-form-item label="项目" prop="projectId">
        <span class="query-select-wrap">
          <ProjectSelect v-model="query.projectId" />
        </span>
      </el-form-item>
      <el-form-item label="阶段" prop="phaseId">
        <el-select v-model="query.phaseId" placeholder="全部" clearable filterable :disabled="!query.projectId" style="width: 170px">
          <el-option
            v-for="item in queryPhaseOptions"
            :key="item.id"
            :label="[item.phaseCode, item.phaseName].filter(Boolean).join(' - ')"
            :value="item.id!"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="类型" prop="deliverableType">
        <el-select v-model="query.deliverableType" placeholder="全部" clearable style="width: 120px">
          <el-option v-for="item in erp_pm_deliverable_type" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="交付模式" prop="sourceType">
        <el-select v-model="query.sourceType" placeholder="全部" clearable style="width: 120px">
          <el-option label="NATIVE" value="NATIVE" />
          <el-option label="REFERENCE" value="REFERENCE" />
        </el-select>
      </el-form-item>
      <el-form-item label="审核状态" prop="reviewStatus">
        <el-select v-model="query.reviewStatus" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="item in erp_pm_deliverable_review_status" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="交付状态" prop="deliveryStatus">
        <el-select v-model="query.deliveryStatus" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="item in erp_pm_delivery_status" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="编号" prop="deliverableCode">
        <el-input v-model="query.deliverableCode" placeholder="编号关键字" clearable style="width: 160px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="名称" prop="deliverableName">
        <el-input v-model="query.deliverableName" placeholder="名称关键字" clearable style="width: 160px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button v-hasPermi="['pm:deliverable:add']" type="primary" plain icon="Plus" @click="handleAdd">新增交付物</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button
          v-hasPermi="['pm:deliverable:remove']"
          type="danger"
          plain
          icon="Delete"
          :disabled="!selectedIds.length"
          @click="handleDelete()"
        >批量删除</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-table v-loading="loading" :data="list" border @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="50" align="center" />
      <el-table-column label="交付物编号" prop="deliverableCode" width="150" show-overflow-tooltip />
      <el-table-column label="交付物名称" prop="deliverableName" min-width="160" show-overflow-tooltip />
      <el-table-column label="类型" width="95" align="center">
        <template #default="scope">
          <dict-tag :options="erp_pm_deliverable_type" :value="scope.row.deliverableType" />
        </template>
      </el-table-column>
      <el-table-column label="交付模式" width="105" align="center">
        <template #default="scope">
          <el-tag size="small" :type="scope.row.sourceType === 'REFERENCE' ? 'warning' : 'info'" effect="plain">
            {{ sourceTypeLabel(scope.row.sourceType) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="必需/验收" width="95" align="center">
        <template #default="scope">
          <span>{{ Number(scope.row.requiredFlag) === 1 ? '必需' : '可选' }}</span>
          <span class="muted"> / {{ Number(scope.row.acceptRequired) === 1 ? '验收' : '免验' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="所属阶段" min-width="150" show-overflow-tooltip>
        <template #default="scope">{{ phaseLabel(scope.row) }}</template>
      </el-table-column>
      <el-table-column label="业务版本" prop="versionNo" width="90" align="center">
        <template #default="scope">{{ scope.row.versionNo || '-' }}</template>
      </el-table-column>
      <el-table-column label="所属项目" min-width="170" show-overflow-tooltip>
        <template #default="scope">{{ projectLabel(scope.row.projectId) }}</template>
      </el-table-column>
      <el-table-column label="责任人" width="95" align="center">
        <template #default="scope">{{ userName(scope.row.ownerUserId) }}</template>
      </el-table-column>
      <el-table-column label="审核状态" width="95" align="center">
        <template #default="scope">
          <dict-tag :options="erp_pm_deliverable_review_status" :value="scope.row.reviewStatus" />
        </template>
      </el-table-column>
      <el-table-column label="交付状态" width="95" align="center">
        <template #default="scope">
          <dict-tag :options="erp_pm_delivery_status" :value="scope.row.deliveryStatus" />
        </template>
      </el-table-column>
      <el-table-column label="交付时间" prop="deliveredAt" width="155" align="center">
        <template #default="scope">{{ scope.row.deliveredAt || '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="320" align="center" fixed="right">
        <template #default="scope">
          <div class="erp-table-actions">
            <BzButton v-hasPermi="['pm:deliverable:query']" variant="primary" appearance="link" @click="handleDetail(scope.row)">详情</BzButton>
            <BzButton
              v-if="!isDeliveryFinal(scope.row.deliveryStatus)"
              v-hasPermi="['pm:deliverable:review']"
              variant="primary" appearance="link"
              @click="handleReview(scope.row)"
            >审核</BzButton>
            <el-button
              v-if="scope.row.reviewStatus === 'APPROVED' && !isDeliveryFinal(scope.row.deliveryStatus)"
              v-hasPermi="['pm:deliverable:deliver']"
              link
              type="success"
              @click="handleDeliver(scope.row)"
            >交付</el-button>
            <el-button
              v-if="scope.row.deliveryStatus !== 'HANDOVER' && scope.row.deliveryStatus !== 'WAIVED'"
              v-hasPermi="['pm:deliverable:waive']"
              link
              type="warning"
              @click="handleWaive(scope.row)"
            >豁免</el-button>
            <el-button
              v-if="scope.row.deliveryStatus !== 'HANDOVER'"
              v-hasPermi="['pm:deliverable:handover']"
              link
              type="success"
              @click="handleHandover(scope.row)"
            >移交</el-button>
            <BzButton v-hasPermi="['pm:deliverable:edit']" variant="primary" appearance="link" @click="handleUpdate(scope.row)">编辑</BzButton>
            <BzButton
              v-if="!isDeliveryFinal(scope.row.deliveryStatus)"
              v-hasPermi="['pm:deliverable:remove']"
              variant="danger" appearance="link"
              @click="handleDelete(scope.row)"
            >删除</BzButton>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" v-model:page="query.pageNum" v-model:limit="query.pageSize" :total="total" @pagination="getList" />

    <DeliverableDetailDrawer
      v-model="detailVisible"
      :deliverable-id="detailId"
      :project-label="detailProjectText"
      :phase-label="detailPhaseText"
      :user-name-fn="userName"
      @changed="getList"
    />

    <!-- 新增 / 编辑交付物 -->
    <el-dialog v-model="formVisible" :title="formTitle" width="760px" append-to-body>
      <el-alert
        v-if="!form.id"
        type="info"
        :closable="false"
        show-icon
        title="新增交付物的交付状态固定为「已计划」，审核/交付/版本链请使用详情或列表动作推进。"
        style="margin-bottom: 12px"
      />
      <el-alert
        type="warning"
        :closable="false"
        show-icon
        title="必需性仅支持 1 必需 / 0 可选；经批准不适用（NOT_APPLICABLE）的批准与原因载体尚未落库（PM-G56），不提供该选项以免绕过审批。"
        style="margin-bottom: 12px"
      />
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="120px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="所属项目" prop="projectId">
              <ProjectSelect v-model="form.projectId" :disabled="!!form.id" @update:model-value="onFormProjectChange" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属阶段" prop="phaseId">
              <el-select v-model="form.phaseId" placeholder="可选（须属于同一项目）" clearable filterable :disabled="!form.projectId" style="width: 100%">
                <el-option
                  v-for="item in formPhaseOptions"
                  :key="item.id"
                  :label="[item.phaseCode, item.phaseName].filter(Boolean).join(' - ')"
                  :value="item.id!"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="交付物名称" prop="deliverableName">
              <el-input v-model="form.deliverableName" placeholder="请输入交付物名称" maxlength="150" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="交付物类型" prop="deliverableType">
              <el-select v-model="form.deliverableType" placeholder="请选择类型" style="width: 100%">
                <el-option v-for="item in erp_pm_deliverable_type" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="交付模式" prop="sourceType">
              <el-select v-model="form.sourceType" style="width: 100%">
                <el-option label="NATIVE（PM 原生文件→DMS）" value="NATIVE" />
                <el-option label="REFERENCE（专业系统权威）" value="REFERENCE" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="业务版本" prop="versionNo">
              <el-input v-model="form.versionNo" placeholder="可选，如 A / 1.0" maxlength="30" />
            </el-form-item>
          </el-col>
          <template v-if="form.sourceType === 'REFERENCE'">
            <el-col :span="8">
              <el-form-item label="权威模块" prop="authorityModule">
                <el-select v-model="form.authorityModule" placeholder="REFERENCE 必填" style="width: 100%">
                  <el-option v-for="m in authorityModules" :key="m" :label="m" :value="m" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="权威对象ID" prop="authorityObjectId">
                <el-input v-model="form.authorityObjectId" placeholder="REFERENCE 必填" maxlength="64" />
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="权威版本号" prop="authorityVersion">
                <el-input v-model="form.authorityVersion" placeholder="REFERENCE 必填" maxlength="64" />
              </el-form-item>
            </el-col>
          </template>
          <el-col v-else :span="12">
            <el-form-item label="文件ID" prop="fileId">
              <el-input v-model="form.fileId" placeholder="可选，项目文件中心/DMS 文件ID（正整数）" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="必需性" prop="requiredFlag">
              <el-select v-model="form.requiredFlag" style="width: 100%">
                <el-option label="必需" :value="1" />
                <el-option label="可选" :value="0" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="需验收" prop="acceptRequired">
              <el-select v-model="form.acceptRequired" style="width: 100%">
                <el-option label="是" :value="1" />
                <el-option label="否" :value="0" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="责任人" prop="ownerUserId">
              <el-select v-model="form.ownerUserId" filterable clearable placeholder="可选" style="width: 100%">
                <el-option v-for="item in userOptions" :key="item.userId" :label="item.cnName || item.userName" :value="String(item.userId)" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="归口部门ID" prop="ownerDeptId">
              <el-input v-model="form.ownerDeptId" placeholder="可选（正整数）" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="关联产品ID" prop="productId">
              <el-input v-model="form.productId" placeholder="可选（正整数）" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="SOP版本ID" prop="sopVersionId">
              <el-input v-model="form.sopVersionId" placeholder="可选（SOP 成果填）" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="展示排序" prop="sortNo">
              <el-input-number v-model="form.sortNo" :min="0" :precision="0" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remark">
              <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="可选" maxlength="500" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <BzButton @click="formVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="formSubmitting" @click="submitForm">确定</BzButton>
      </template>
    </el-dialog>

    <!-- 旧主档审核 -->
    <el-dialog v-model="reviewVisible" title="交付物审核" width="520px" append-to-body>
      <el-form ref="reviewRef" :model="reviewForm" :rules="reviewRules" label-width="100px">
        <el-form-item label="交付物">
          <el-input :model-value="`${reviewTarget.deliverableCode || ''} ${reviewTarget.deliverableName || ''}`" disabled />
        </el-form-item>
        <el-form-item label="审核结论" prop="reviewStatus">
          <el-radio-group v-model="reviewForm.reviewStatus">
            <el-radio value="APPROVED">通过</el-radio>
            <el-radio value="REJECTED">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="审核意见" prop="remark">
          <el-input v-model="reviewForm.remark" type="textarea" :rows="3" :placeholder="reviewForm.reviewStatus === 'REJECTED' ? '驳回原因必填' : '可选，写入交付物备注'" maxlength="500" />
        </el-form-item>
        <el-alert type="info" :closable="false" show-icon title="主档审核为存量兼容路径；版本级验收请在详情「版本记录」中操作，历史验收结论保留不改写。" />
      </el-form>
      <template #footer>
        <BzButton @click="reviewVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="reviewSubmitting" @click="submitReview">确定</BzButton>
      </template>
    </el-dialog>

    <!-- 豁免 -->
    <el-dialog v-model="waiveVisible" title="交付物豁免" width="540px" append-to-body>
      <el-alert type="warning" :closable="false" show-icon style="margin-bottom: 10px" title="豁免与作废/删除不同：主档置 WAIVED 并追加原因留痕；已移交交付物不可豁免（服务端守卫）。" />
      <el-form ref="waiveRef" :model="waiveForm" :rules="waiveRules" label-width="90px">
        <el-form-item label="交付物">
          <el-input :model-value="`${waiveTarget.deliverableCode || ''} ${waiveTarget.deliverableName || ''}`" disabled />
        </el-form-item>
        <el-form-item label="豁免原因" prop="reason">
          <el-input v-model="waiveForm.reason" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="必填，保留豁免审计痕迹" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="waiveVisible = false">取消</BzButton>
        <el-button type="warning" :loading="waiveSubmitting" @click="submitWaive">确认豁免</el-button>
      </template>
    </el-dialog>

    <!-- 移交 -->
    <el-dialog v-model="handoverVisible" title="交付物移交确认" width="540px" append-to-body>
      <el-alert type="info" :closable="false" show-icon style="margin-bottom: 10px" title="移交前须存在已验收（ACCEPTED）版本；服务端将冻结该版本并置交付状态 HANDOVER，删除/豁免不可再用。" />
      <el-form label-width="90px">
        <el-form-item label="交付物">
          <el-input :model-value="`${handoverTarget.deliverableCode || ''} ${handoverTarget.deliverableName || ''}`" disabled />
        </el-form-item>
        <el-form-item label="移交说明">
          <el-input v-model="handoverForm.remark" type="textarea" :rows="3" maxlength="500" placeholder="可选" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="handoverVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="handoverSubmitting" @click="submitHandover">确认移交</BzButton>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.query-select-wrap {
  display: inline-block;
  width: 220px;
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
</style>
