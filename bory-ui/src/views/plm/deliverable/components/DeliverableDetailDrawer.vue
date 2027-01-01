<script setup lang="ts" name="DeliverableDetailDrawer">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * 交付物详情抽屉（A03 §15 六页签 + 八项可解释信息）
 *
 * - 基本信息：交付要求属性 + 八项可解释信息（不伪造缺失验收/冻结事实）
 * - 版本记录：版本链 + NATIVE/REFERENCE 新建 + 提交/评审/撤回（无覆盖、SUPERSEDED 派生展示）
 * - 任务关系：PRODUCES/CONTRIBUTES/USES/VERIFIES 四关系
 * - 验收记录：版本级验收事实 + 原意见（不改写历史）
 * - 来源追溯：NATIVE 精确 DMS 文件版本 / REFERENCE 权威对象与版本
 * - 阶段门引用：targetSnapshot 载体缺口 PM-G45 如实标注，仅展示版本冻结标记
 */
import type {
  DeliverableVersion,
  DeliverableVersionReviewForm,
  DeliverableVersionSaveForm,
  ProjectDeliverable,
  TaskDeliverableLink,
  TaskDeliverableLinkForm,
  TaskDeliverableRelationType,
} from '@/types/api/plm/deliverable'
import type { ProjectTask } from '@/types/api/plm/task'
import {
  createDeliverableVersion,
  getDeliverable,
  listDeliverableTaskLinks,
  listDeliverableVersions,
  reviewDeliverableVersion,
  submitDeliverableVersion,
  withdrawDeliverableVersion,
  addTaskDeliverableLink,
  delTaskDeliverableLink,
} from '@/api/plm/deliverable'
import { listProjectTasks } from '@/api/plm/task'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{ modelValue: boolean; deliverableId?: string; projectLabel?: string; phaseLabel?: string; userNameFn?: (id?: string) => string }>()
const emit = defineEmits<{ (e: 'update:modelValue', value: boolean): void; (e: 'changed'): void }>()

const { proxy } = getCurrentInstance() as any
const visible = computed({
  get: () => props.modelValue,
  set: (v: boolean) => emit('update:modelValue', v),
})

const canQuery = computed(() => checkPermi(['pm:deliverable:query']))
const canAddVersion = computed(() => checkPermi(['pm:deliverable:add']))
const canSubmit = computed(() => checkPermi(['pm:deliverable:submit']))
const canAccept = computed(() => checkPermi(['pm:deliverable:accept']))
const canWithdraw = computed(() => checkPermi(['pm:deliverable:edit']))
const canLinkTask = computed(() => checkPermi(['pm:task:edit', 'pm:deliverable:edit']))
const canQueryTask = computed(() => checkPermi(['pm:task:query', 'pm:deliverable:query']))

const activeTab = ref('basic')
const loading = ref(false)
const deliverable = ref<ProjectDeliverable>({})
const versions = ref<DeliverableVersion[]>([])
const taskLinks = ref<TaskDeliverableLink[]>([])
const projectTasks = ref<ProjectTask[]>([])

const sourceTypeLabel = (v?: string) => (v === 'REFERENCE' ? 'REFERENCE（专业系统权威）' : v === 'NATIVE' ? 'NATIVE（PM 原生文件）' : '-')
const versionStatusLabel = (v?: string) =>
  ({ DRAFT: '草稿', SUBMITTED: '已提交', UNDER_REVIEW: '审核中', ACCEPTED: '已验收', REJECTED: '已拒绝', WITHDRAWN: '已撤回' })[v || ''] || v || '-'
const versionStatusTag = (v?: string) =>
  (({ ACCEPTED: 'success', REJECTED: 'danger', UNDER_REVIEW: 'warning', SUBMITTED: 'warning', WITHDRAWN: 'info', DRAFT: 'info' }) as Record<string, string>)[v || ''] || 'info'
const relationLabel = (v?: string) =>
  ({ PRODUCES: '形成/产出', CONTRIBUTES: '贡献', USES: '使用', VERIFIES: '验证' } as Record<string, string>)[v || ''] || v || '-'
const userText = (id?: string) => (props.userNameFn ? props.userNameFn(id) : id || '-')
const fmtTime = (v?: string) => (v ? String(v).replace('T', ' ').slice(0, 19) : '-')

/** 当前有效已验收版本：按版本链顺序取最近一条 ACCEPTED（历史验收事实不改写） */
const acceptedVersions = computed(() =>
  versions.value.filter((version: DeliverableVersion) => version.submitStatus === 'ACCEPTED'),
)
const currentAccepted = computed(() => acceptedVersions.value[0])
const frozenVersions = computed(() =>
  versions.value.filter((version: DeliverableVersion) => Number(version.frozenFlag) === 1),
)
const acceptanceRecords = computed(() =>
  versions.value.filter(
    (version: DeliverableVersion) => version.reviewResult || version.submitStatus === 'ACCEPTED',
  ),
)

function isSuperseded(version: DeliverableVersion): boolean {
  const accepted = currentAccepted.value
  if (!version.id || !accepted?.id || version.id === accepted.id || version.submitStatus !== 'ACCEPTED') return false
  return versions.value.indexOf(version) > versions.value.indexOf(accepted)
}

function load() {
  if (!props.deliverableId || !canQuery.value) return
  loading.value = true
  Promise.all([
    getDeliverable(props.deliverableId),
    listDeliverableVersions(props.deliverableId),
    listDeliverableTaskLinks(props.deliverableId).catch(() => ({ data: [] as TaskDeliverableLink[] })),
  ])
    .then(([d, v, l]) => {
      deliverable.value = d.data || {}
      versions.value = v.data || []
      taskLinks.value = l.data || []
      if (canQueryTask.value && deliverable.value.projectId) {
        listProjectTasks(deliverable.value.projectId)
          .then((res) => (projectTasks.value = res.data || []))
          .catch(() => (projectTasks.value = []))
      }
    })
    .finally(() => {
      loading.value = false
    })
}

watch(
  () => props.modelValue,
  (open: boolean) => {
    if (!open) return
    activeTab.value = 'basic'
    versions.value = []
    taskLinks.value = []
    load()
  },
)
watch(
  () => props.deliverableId,
  (id?: string) => {
    if (props.modelValue && id) load()
  },
)

function refreshAll() {
  load()
  emit('changed')
}

/* ===== 新建版本 ===== */
const versionDialogVisible = ref(false)
const versionSubmitting = ref(false)
const versionFormRef = ref()
const versionForm = reactive<DeliverableVersionSaveForm>({
  versionNo: '',
  sourceType: 'NATIVE',
  fileId: '',
  fileVersionId: '',
  contentHash: '',
  authorityObjectId: '',
  authorityVersion: '',
  remark: '',
})
const versionRules = computed(() => ({
  versionNo: [{ required: true, message: '请填写 PM 版本号（如 V1.0）', trigger: 'blur' }],
  fileId: versionForm.sourceType === 'NATIVE' ? [{ required: true, message: 'NATIVE 必须绑定 DMS 文件ID', trigger: 'blur' }] : [],
  fileVersionId: versionForm.sourceType === 'NATIVE' ? [{ required: true, message: 'NATIVE 必须精确到 DMS 文件版本ID', trigger: 'blur' }] : [],
  contentHash: versionForm.sourceType === 'NATIVE' ? [{ required: true, message: 'NATIVE 必须填写内容校验摘要', trigger: 'blur' }] : [],
  authorityObjectId: versionForm.sourceType === 'REFERENCE' ? [{ required: true, message: 'REFERENCE 必须填写权威对象ID', trigger: 'blur' }] : [],
  authorityVersion: versionForm.sourceType === 'REFERENCE' ? [{ required: true, message: 'REFERENCE 必须填写权威版本号', trigger: 'blur' }] : [],
}))

function openCreateVersion() {
  const st = deliverable.value.sourceType || 'NATIVE'
  Object.assign(versionForm, {
    versionNo: '',
    sourceType: st,
    fileId: '',
    fileVersionId: '',
    contentHash: '',
    authorityObjectId: deliverable.value.authorityObjectId || '',
    authorityVersion: deliverable.value.authorityVersion || '',
    remark: '',
  })
  versionDialogVisible.value = true
  nextTick(() => versionFormRef.value?.clearValidate())
}

async function submitCreateVersion() {
  const valid = await versionFormRef.value
    ?.validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return
  versionSubmitting.value = true
  try {
    const payload: DeliverableVersionSaveForm = {
      versionNo: versionForm.versionNo.trim(),
      sourceType: versionForm.sourceType,
      remark: versionForm.remark || undefined,
    }
    if (versionForm.sourceType === 'NATIVE') {
      payload.fileId = versionForm.fileId
      payload.fileVersionId = versionForm.fileVersionId
      payload.contentHash = versionForm.contentHash
    } else {
      payload.authorityObjectId = versionForm.authorityObjectId
      payload.authorityVersion = versionForm.authorityVersion
    }
    await createDeliverableVersion(deliverable.value.id!, payload)
    proxy?.$modal.msgSuccess('版本已创建（草稿），历史版本不被覆盖')
    versionDialogVisible.value = false
    refreshAll()
  } finally {
    versionSubmitting.value = false
  }
}

/* ===== 提交/撤回/评审 ===== */
function handleSubmitVersion(row: DeliverableVersion) {
  proxy?.$modal
    .confirm(`确认提交版本「${row.versionNo}」进入审核？提交后引用对象与文件内容不可替换。`)
    .then(() => submitDeliverableVersion(row.id!))
    .then(() => {
      proxy?.$modal.msgSuccess('已提交')
      refreshAll()
    })
    .catch(() => {})
}

function handleWithdrawVersion(row: DeliverableVersion) {
  proxy?.$modal
    .confirm(`确认撤回版本「${row.versionNo}」？撤回后保留历史记录，不删除。`)
    .then(() => withdrawDeliverableVersion(row.id!))
    .then(() => {
      proxy?.$modal.msgSuccess('已撤回')
      refreshAll()
    })
    .catch(() => {})
}

const reviewDialogVisible = ref(false)
const reviewSubmitting = ref(false)
const reviewFormRef = ref()
const reviewTarget = ref<DeliverableVersion>({})
const reviewForm = reactive<DeliverableVersionReviewForm>({ result: 'ACCEPT', opinion: '' })
const reviewRules = {
  result: [{ required: true, message: '请选择评审结论', trigger: 'change' }],
  opinion: [{ required: true, message: '评审意见必填（通过/拒绝都保留原始意见）', trigger: 'blur' }],
}

function openReview(row: DeliverableVersion) {
  reviewTarget.value = row
  Object.assign(reviewForm, { result: 'ACCEPT', opinion: '' })
  reviewDialogVisible.value = true
  nextTick(() => reviewFormRef.value?.clearValidate())
}

async function submitReview() {
  const valid = await reviewFormRef.value
    ?.validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return
  reviewSubmitting.value = true
  try {
    await reviewDeliverableVersion(reviewTarget.value.id!, { result: reviewForm.result, opinion: reviewForm.opinion.trim() })
    proxy?.$modal.msgSuccess(reviewForm.result === 'ACCEPT' ? '版本已验收' : '版本已拒绝（原记录保留）')
    reviewDialogVisible.value = false
    refreshAll()
  } finally {
    reviewSubmitting.value = false
  }
}

const canReviewRow = (row: DeliverableVersion) => row.submitStatus === 'SUBMITTED' || row.submitStatus === 'UNDER_REVIEW'
const canWithdrawRow = (row: DeliverableVersion) => ['SUBMITTED', 'UNDER_REVIEW', 'REJECTED'].includes(row.submitStatus || '')

/* ===== 任务关系 ===== */
const linkForm = reactive<TaskDeliverableLinkForm>({ deliverableId: '', taskId: '', relationType: 'PRODUCES', primaryFlag: 0, remark: '' } as any)
function resetLinkForm() {
  linkForm.deliverableId = deliverable.value.id || ''
  ;(linkForm as any).taskId = undefined
  linkForm.relationType = 'PRODUCES'
  linkForm.primaryFlag = 0
  linkForm.remark = ''
}
watch(() => deliverable.value.id, resetLinkForm)

async function submitTaskLink() {
  const taskId = (linkForm as any).taskId
  if (!taskId) {
    proxy?.$modal.msgWarning('请选择或填写任务')
    return
  }
  if (Number(linkForm.primaryFlag) === 1 && linkForm.relationType !== 'PRODUCES') {
    proxy?.$modal.msgWarning('主关系（primaryFlag=1）仅允许 PRODUCES')
    return
  }
  await addTaskDeliverableLink(String(taskId), {
    deliverableId: deliverable.value.id!,
    relationType: linkForm.relationType,
    primaryFlag: Number(linkForm.primaryFlag) || 0,
    remark: linkForm.remark || undefined,
  })
  proxy?.$modal.msgSuccess('任务关系已建立')
  resetLinkForm()
  refreshAll()
}

function handleUnlinkTask(row: TaskDeliverableLink) {
  proxy?.$modal
    .confirm('确认解除该任务-交付物关系？关系逻辑删除并保留审计。')
    .then(() => delTaskDeliverableLink(row.taskId!, row.id!))
    .then(() => {
      proxy?.$modal.msgSuccess('关系已解除')
      refreshAll()
    })
    .catch(() => {})
}

function taskText(taskId?: string): string {
  const hit = projectTasks.value.find((t: ProjectTask) => t.id === taskId)
  return hit ? [hit.taskNo, hit.taskName].filter(Boolean).join(' ') : taskId || '-'
}

/** 八项可解释信息 */
const explainItems = computed(() => {
  const acc = currentAccepted.value
  const anyAccepted = acceptedVersions.value.length > 0
  const hasNewer = acc ? versions.value.indexOf(acc) > 0 : false
  const src = acc || versions.value[0]
  return [
    { label: '谁验收的', value: acc ? userText(acc.reviewerUserId) : '尚未验收（无 ACCEPTED 版本）' },
    { label: '验收时间', value: acc ? fmtTime(acc.reviewedAt) : '-' },
    { label: '验收依据', value: acc?.reviewResult ? `${acc.reviewResult} · ${acc.reviewOpinion || '未填写意见'}` : '-' },
    { label: '对应什么版本', value: acc?.versionNo || '-' },
    {
      label: '原始文件或专业对象在哪里',
      value: !src
        ? '-'
        : src.sourceType === 'REFERENCE'
          ? `权威模块 ${src.authorityObjectId ? deliverable.value.authorityModule || deliverable.value.authorityObjectId : '-'} / 对象 ${src.authorityObjectId || '-'} / 版本 ${src.authorityVersion || '-'}`
          : `DMS 文件 ${src.fileId || '-'} / 文件版本 ${src.fileVersionId || '-'} / 摘要 ${src.contentHash || '-'}`,
    },
    {
      label: '为什么允许该版本用于阶段门',
      value:
        acc && Number(acc.frozenFlag) === 1
          ? `该版本于 ${fmtTime(acc.frozenAt)} 已冻结（frozenFlag=1）；阶段门引用快照表列 targetSnapshot 尚未落库（PM-G45），不伪造冻结清单`
          : '未记录冻结；阶段门引用快照载体 targetSnapshot 未落库（PM-G45），当前无法给出冻结引用依据',
    },
    {
      label: '后来是否被新版本替代',
      value: hasNewer
        ? '存在更新的版本记录；被替代为关系派生展示（SUPERSEDED 不落库、不改写历史 ACCEPTED 事实）'
        : anyAccepted
          ? '当前为最新已验收记录，未发现后续替代版本'
          : '-',
    },
    {
      label: '原来有哪些验收意见',
      value: acceptedVersions.value.length
        ? acceptedVersions.value.map((v: DeliverableVersion) => `${v.versionNo}: ${v.reviewResult || '-'} / ${v.reviewOpinion || '无意见'}`).join('；')
        : '暂无历史验收意见',
    },
  ]
})

function close() {
  visible.value = false
}
</script>

<template>
  <el-drawer v-model="visible" size="82%" append-to-body destroy-on-close>
    <template #header>
      <div>
        <span class="drawer-title">交付物详情</span>
        <span v-if="deliverable.deliverableCode" class="drawer-sub">{{ deliverable.deliverableCode }} · {{ deliverable.deliverableName }}</span>
      </div>
    </template>

    <div v-loading="loading">
      <el-alert v-if="!canQuery" type="warning" :closable="false" show-icon class="mb8" title="当前账号缺少 pm:deliverable:query，未发起交付物详情、版本链与任务关系请求。" />

      <template v-if="canQuery">
        <el-tabs v-model="activeTab">
          <!-- 基本信息 -->
          <el-tab-pane label="基本信息" name="basic">
            <el-descriptions :column="3" border size="small">
              <el-descriptions-item label="交付物编号">{{ deliverable.deliverableCode || '-' }}</el-descriptions-item>
              <el-descriptions-item label="交付物名称">{{ deliverable.deliverableName || '-' }}</el-descriptions-item>
              <el-descriptions-item label="交付模式">{{ sourceTypeLabel(deliverable.sourceType) }}</el-descriptions-item>
              <el-descriptions-item label="项目">{{ projectLabel || deliverable.projectId || '-' }}</el-descriptions-item>
              <el-descriptions-item label="阶段">{{ phaseLabel || deliverable.phaseId || '-' }}</el-descriptions-item>
              <el-descriptions-item label="交付物类型">{{ deliverable.deliverableType || '-' }}</el-descriptions-item>
              <el-descriptions-item label="必需性">{{ Number(deliverable.requiredFlag) === 1 ? '必需' : '可选' }}</el-descriptions-item>
              <el-descriptions-item label="需验收">{{ Number(deliverable.acceptRequired) === 1 ? '是' : '否' }}</el-descriptions-item>
              <el-descriptions-item label="责任人">{{ userText(deliverable.ownerUserId) }}</el-descriptions-item>
              <el-descriptions-item label="归口部门">{{ deliverable.ownerDeptId || '-' }}</el-descriptions-item>
              <el-descriptions-item label="关联产品">{{ deliverable.productId || '-' }}</el-descriptions-item>
              <el-descriptions-item label="SOP 版本ID">{{ deliverable.sopVersionId || '-' }}</el-descriptions-item>
              <el-descriptions-item label="业务版本">{{ deliverable.versionNo || '-' }}</el-descriptions-item>
              <el-descriptions-item label="审核状态">{{ deliverable.reviewStatus || '-' }}</el-descriptions-item>
              <el-descriptions-item label="交付状态">{{ deliverable.deliveryStatus || '-' }}</el-descriptions-item>
              <el-descriptions-item label="权威模块">{{ deliverable.authorityModule || '-' }}</el-descriptions-item>
              <el-descriptions-item label="权威对象">{{ deliverable.authorityObjectId || '-' }}</el-descriptions-item>
              <el-descriptions-item label="权威版本">{{ deliverable.authorityVersion || '-' }}</el-descriptions-item>
              <el-descriptions-item label="实际交付时间">{{ fmtTime(deliverable.deliveredAt) }}</el-descriptions-item>
              <el-descriptions-item label="最后更新">{{ deliverable.updateByName || '-' }} / {{ deliverable.version ?? '-' }}</el-descriptions-item>
              <el-descriptions-item label="备注" :span="3">{{ deliverable.remark || '-' }}</el-descriptions-item>
            </el-descriptions>

            <el-alert
              type="info"
              :closable="false"
              show-icon
              class="mt8"
              title="必需性当前仅有二元字段（1必需/0可选）；「经批准不适用（NOT_APPLICABLE）」的批准与原因载体尚未落库（PM-G56），本页不伪造该状态。"
            />

            <div class="sec-title">八项可解释信息（不能只显示“已验收”）</div>
            <el-descriptions :column="1" border size="small">
              <el-descriptions-item v-for="item in explainItems" :key="item.label" :label="item.label">
                {{ item.value }}
              </el-descriptions-item>
            </el-descriptions>
          </el-tab-pane>

          <!-- 版本记录 -->
          <el-tab-pane label="版本记录" name="versions">
            <div class="toolbar-line">
              <span class="muted">版本不可覆盖：提交后不可改引用对象；被拒绝/已验收记录永久保留；SUPERSEDED 仅为关系派生展示。</span>
              <el-button v-if="canAddVersion" type="primary" size="small" @click="openCreateVersion">新建版本</el-button>
            </div>
            <el-table :data="versions" border size="small" empty-text="暂无版本记录">
              <el-table-column label="PM版本" prop="versionNo" width="95" />
              <el-table-column label="交付模式" width="100">
                <template #default="scope">{{ scope.row.sourceType || deliverable.sourceType || '-' }}</template>
              </el-table-column>
              <el-table-column label="版本状态" width="110" align="center">
                <template #default="scope">
                  <el-tag size="small" :type="versionStatusTag(scope.row.submitStatus) as any">{{ versionStatusLabel(scope.row.submitStatus) }}</el-tag>
                  <el-tag v-if="isSuperseded(scope.row)" size="small" type="info" effect="plain" class="ml4">已被替代（派生）</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="NATIVE 绑定 / REFERENCE 引用" min-width="230" show-overflow-tooltip>
                <template #default="scope">
                  <template v-if="(scope.row.sourceType || deliverable.sourceType) === 'REFERENCE'">
                    对象 {{ scope.row.authorityObjectId || deliverable.authorityObjectId || '-' }} / 版本 {{ scope.row.authorityVersion || deliverable.authorityVersion || '-' }}
                  </template>
                  <template v-else>
                    fileId={{ scope.row.fileId || '-' }} / fileVersionId={{ scope.row.fileVersionId || '-' }} / hash={{ scope.row.contentHash ? scope.row.contentHash.slice(0, 16) + '…' : '-' }}
                  </template>
                </template>
              </el-table-column>
              <el-table-column label="评审结论" width="95" align="center">
                <template #default="scope">{{ scope.row.reviewResult || '-' }}</template>
              </el-table-column>
              <el-table-column label="评审意见" min-width="150" show-overflow-tooltip>
                <template #default="scope">{{ scope.row.reviewOpinion || '-' }}</template>
              </el-table-column>
              <el-table-column label="评审人/时间" width="175">
                <template #default="scope">{{ userText(scope.row.reviewerUserId) }}<br />{{ fmtTime(scope.row.reviewedAt) }}</template>
              </el-table-column>
              <el-table-column label="冻结" width="150">
                <template #default="scope">
                  <template v-if="Number(scope.row.frozenFlag) === 1">
                    <el-tag size="small" type="danger" effect="plain">已冻结</el-tag>
                    <div class="sub">{{ fmtTime(scope.row.frozenAt) }}</div>
                  </template>
                  <span v-else class="muted">未冻结</span>
                </template>
              </el-table-column>
              <el-table-column label="备注" min-width="120" show-overflow-tooltip>
                <template #default="scope">{{ scope.row.remark || '-' }}</template>
              </el-table-column>
              <el-table-column label="操作" width="170" fixed="right" align="center">
                <template #default="scope">
                  <BzButton v-if="scope.row.submitStatus === 'DRAFT' && canSubmit" variant="primary" appearance="link" @click="handleSubmitVersion(scope.row)">提交</BzButton>
                  <el-button v-if="canReviewRow(scope.row) && canAccept" link type="success" @click="openReview(scope.row)">评审</el-button>
                  <el-button v-if="canWithdrawRow(scope.row) && canWithdraw" link type="warning" @click="handleWithdrawVersion(scope.row)">撤回</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <!-- 任务关系 -->
          <el-tab-pane label="任务关系" name="tasks">
            <el-form v-if="canLinkTask" :inline="true" class="link-form">
              <el-form-item label="任务">
                <el-select v-if="projectTasks.length" v-model="(linkForm as any).taskId" filterable clearable placeholder="选择任务" style="width: 230px">
                  <el-option v-for="t in projectTasks" :key="t.id!" :label="[t.taskNo, t.taskName].filter(Boolean).join(' ')" :value="t.id!" />
                </el-select>
                <el-input v-else v-model="(linkForm as any).taskId" placeholder="任务ID（正整数）" style="width: 190px" />
              </el-form-item>
              <el-form-item label="用途">
                <el-select v-model="linkForm.relationType" style="width: 130px">
                  <el-option label="形成/产出 PRODUCES" value="PRODUCES" />
                  <el-option label="贡献 CONTRIBUTES" value="CONTRIBUTES" />
                  <el-option label="使用 USES" value="USES" />
                  <el-option label="验证 VERIFIES" value="VERIFIES" />
                </el-select>
              </el-form-item>
              <el-form-item label="主关系">
                <el-switch v-model="(linkForm as any).primaryFlag" :active-value="1" :inactive-value="0" :disabled="linkForm.relationType !== 'PRODUCES'" />
              </el-form-item>
              <el-form-item label="备注">
                <el-input v-model="linkForm.remark" placeholder="可选" style="width: 150px" maxlength="200" />
              </el-form-item>
              <el-form-item>
                <BzButton variant="primary" @click="submitTaskLink">建立关系</BzButton>
              </el-form-item>
            </el-form>
            <el-alert
              v-if="canLinkTask"
              type="info"
              :closable="false"
              show-icon
              class="mb8"
              title="主关系仅允许 PRODUCES，且同一交付物最多一个主关系（用于进度防重复计算）。"
            />
            <el-table :data="taskLinks" border size="small" empty-text="暂无任务关系">
              <el-table-column label="任务" min-width="220" show-overflow-tooltip>
                <template #default="scope">{{ taskText(scope.row.taskId) }}</template>
              </el-table-column>
              <el-table-column label="关系用途" width="140" align="center">
                <template #default="scope">{{ relationLabel(scope.row.relationType) }}</template>
              </el-table-column>
              <el-table-column label="主关系" width="80" align="center">
                <template #default="scope">
                  <el-tag v-if="Number(scope.row.primaryFlag) === 1" size="small" type="success">主</el-tag>
                  <span v-else>-</span>
                </template>
              </el-table-column>
              <el-table-column label="建立人/时间" width="180">
                <template #default="scope">{{ scope.row.linkedBy || '-' }}<br />{{ fmtTime(scope.row.linkedAt) }}</template>
              </el-table-column>
              <el-table-column label="备注" min-width="140" show-overflow-tooltip>
                <template #default="scope">{{ scope.row.remark || '-' }}</template>
              </el-table-column>
              <el-table-column label="操作" width="90" align="center">
                <template #default="scope">
                  <BzButton v-if="canLinkTask" variant="danger" appearance="link" @click="handleUnlinkTask(scope.row)">解除</BzButton>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <!-- 验收记录 -->
          <el-tab-pane label="验收记录" name="acceptance">
            <el-alert
              type="info"
              :closable="false"
              show-icon
              class="mb8"
              title="验收结果保留在版本自身历史记录中；旧版本验收结论不会被新版本改写。验收权归属/专业验收人角色缺口（A01/A02/A03 同源）待业务收口，本页仅展示现有角色权限允许的动作。"
            />
            <el-table :data="acceptanceRecords" border size="small" empty-text="暂无版本验收记录">
              <el-table-column label="PM版本" prop="versionNo" width="100" />
              <el-table-column label="版本状态" width="110">
                <template #default="scope">{{ versionStatusLabel(scope.row.submitStatus) }}</template>
              </el-table-column>
              <el-table-column label="验收结论" width="100">
                <template #default="scope">{{ scope.row.reviewResult || '-' }}</template>
              </el-table-column>
              <el-table-column label="验收意见（原样保留）" min-width="220" show-overflow-tooltip>
                <template #default="scope">{{ scope.row.reviewOpinion || '-' }}</template>
              </el-table-column>
              <el-table-column label="验收人" width="140">
                <template #default="scope">{{ userText(scope.row.reviewerUserId) }}</template>
              </el-table-column>
              <el-table-column label="验收时间" width="170">
                <template #default="scope">{{ fmtTime(scope.row.reviewedAt) }}</template>
              </el-table-column>
              <el-table-column label="冻结" width="130">
                <template #default="scope">
                  <el-tag v-if="Number(scope.row.frozenFlag) === 1" size="small" type="danger" effect="plain">已冻结 {{ fmtTime(scope.row.frozenAt) }}</el-tag>
                  <span v-else class="muted">未冻结</span>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <!-- 来源追溯 -->
          <el-tab-pane label="来源追溯" name="trace">
            <el-alert
              v-if="deliverable.sourceType === 'REFERENCE'"
              type="warning"
              :closable="false"
              show-icon
              class="mb8"
              title="REFERENCE：PM 不复制专业系统数据作为第二权威；追溯指向权威模块/对象/版本，文件可用性与专业状态以来源系统实时为准（本页不伪造访问状态）。"
            />
            <el-alert
              v-else
              type="info"
              :closable="false"
              show-icon
              class="mb8"
              title="NATIVE：文件本体应统一进 DMS，PM 只保存与具体 DMS 文件版本的关联与摘要；PM 验收结论不代表 DMS 文件发布/归档生命周期。存量 file_id 当前可能指向项目文件中心（PM-A05 待专项审计）。"
            />
            <el-descriptions :column="2" border size="small">
              <el-descriptions-item label="主档权威模块">{{ deliverable.authorityModule || '-' }}</el-descriptions-item>
              <el-descriptions-item label="主档权威对象">{{ deliverable.authorityObjectId || '-' }}</el-descriptions-item>
              <el-descriptions-item label="主档权威版本">{{ deliverable.authorityVersion || '-' }}</el-descriptions-item>
              <el-descriptions-item label="主档文件ID">{{ deliverable.fileId || '-' }}</el-descriptions-item>
            </el-descriptions>
            <div class="sec-title">版本级来源（精确到版本）</div>
            <el-table :data="versions" border size="small" empty-text="暂无版本来源">
              <el-table-column label="PM版本" prop="versionNo" width="90" />
              <el-table-column label="模式" width="100">
                <template #default="scope">{{ scope.row.sourceType || deliverable.sourceType || '-' }}</template>
              </el-table-column>
              <el-table-column label="DMS 文件ID" prop="fileId" width="150" />
              <el-table-column label="DMS 文件版本ID" prop="fileVersionId" width="150" />
              <el-table-column label="内容摘要 contentHash" min-width="200" show-overflow-tooltip>
                <template #default="scope">{{ scope.row.contentHash || '-' }}</template>
              </el-table-column>
              <el-table-column label="权威对象ID" min-width="170" show-overflow-tooltip>
                <template #default="scope">{{ scope.row.authorityObjectId || '-' }}</template>
              </el-table-column>
              <el-table-column label="权威版本" prop="authorityVersion" width="120" />
              <el-table-column label="备注" min-width="140" show-overflow-tooltip>
                <template #default="scope">{{ scope.row.remark || '-' }}</template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <!-- 阶段门引用 -->
          <el-tab-pane label="阶段门引用" name="gate">
            <el-alert
              type="warning"
              :closable="false"
              show-icon
              class="mb8"
              title="阶段门冻结十项要求目标快照（targetSnapshot），但当前阶段门实体无该列（PM-G45 待裁定）；因此无法展示可信的阶段门冻结引用清单，本页不伪造。"
            />
            <div class="sec-title">本交付物版本冻结标记（真实字段 frozenFlag / frozenAt）</div>
            <el-table :data="frozenVersions" border size="small" empty-text="尚无冻结版本">
              <el-table-column label="PM版本" prop="versionNo" width="100" />
              <el-table-column label="版本状态" width="110">
                <template #default="scope">{{ versionStatusLabel(scope.row.submitStatus) }}</template>
              </el-table-column>
              <el-table-column label="已验收" width="110">
                <template #default="scope">
                  <template v-if="scope.row.submitStatus === 'ACCEPTED'">
                    {{ userText(scope.row.reviewerUserId) }} / {{ fmtTime(scope.row.reviewedAt) }}
                  </template>
                  <span v-else>-</span>
                </template>
              </el-table-column>
              <el-table-column label="冻结时间" width="170">
                <template #default="scope">{{ fmtTime(scope.row.frozenAt) }}</template>
              </el-table-column>
              <el-table-column label="备注" min-width="180" show-overflow-tooltip>
                <template #default="scope">{{ scope.row.remark || '-' }}</template>
              </el-table-column>
            </el-table>
          </el-tab-pane>
        </el-tabs>
      </template>
      <el-empty v-else description="当前账号缺少交付物查询权限" :image-size="60" />
    </div>

    <!-- 新建版本 -->
    <el-dialog v-model="versionDialogVisible" title="新建交付物版本" width="620px" append-to-body>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        class="mb8"
        :title="`交付模式跟随主档：${sourceTypeLabel(deliverable.sourceType || 'NATIVE')}；新建版本仅为草稿，提交后引用对象与内容不可替换。`"
      />
      <el-form ref="versionFormRef" :model="versionForm" :rules="versionRules" label-width="130px">
        <el-form-item label="PM 版本号" prop="versionNo">
          <el-input v-model="versionForm.versionNo" placeholder="如 V1.0 / V1.1（不替代 DMS 或专业版本号）" maxlength="40" />
        </el-form-item>
        <el-form-item label="交付模式">
          <el-input :model-value="sourceTypeLabel(deliverable.sourceType || versionForm.sourceType)" disabled />
        </el-form-item>
        <template v-if="(deliverable.sourceType || versionForm.sourceType) === 'REFERENCE'">
          <el-form-item label="权威对象ID" prop="authorityObjectId">
            <el-input v-model="versionForm.authorityObjectId" placeholder="专业系统对象主键" maxlength="64" />
          </el-form-item>
          <el-form-item label="权威版本号" prop="authorityVersion">
            <el-input v-model="versionForm.authorityVersion" placeholder="如 Rev.B / 版本快照" maxlength="64" />
          </el-form-item>
        </template>
        <template v-else>
          <el-form-item label="DMS 文件ID" prop="fileId">
            <el-input v-model="versionForm.fileId" placeholder="DMS 文件标识（精确文件对象）" maxlength="64" />
          </el-form-item>
          <el-form-item label="DMS 文件版本ID" prop="fileVersionId">
            <el-input v-model="versionForm.fileVersionId" placeholder="必须精确到文件版本（不能只绑文件ID）" maxlength="64" />
          </el-form-item>
          <el-form-item label="内容校验摘要" prop="contentHash">
            <el-input v-model="versionForm.contentHash" placeholder="contentHash（用于验证内容未被静默替换）" maxlength="128" />
          </el-form-item>
        </template>
        <el-form-item label="备注">
          <el-input v-model="versionForm.remark" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="versionDialogVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="versionSubmitting" @click="submitCreateVersion">创建草稿版本</BzButton>
      </template>
    </el-dialog>

    <!-- 版本评审 -->
    <el-dialog v-model="reviewDialogVisible" title="版本评审" width="520px" append-to-body>
      <el-form ref="reviewFormRef" :model="reviewForm" :rules="reviewRules" label-width="90px">
        <el-form-item label="版本">
          <el-input :model-value="`${reviewTarget.versionNo || ''} · ${versionStatusLabel(reviewTarget.submitStatus)}`" disabled />
        </el-form-item>
        <el-form-item label="结论" prop="result">
          <el-radio-group v-model="reviewForm.result">
            <el-radio value="ACCEPT">验收通过 ACCEPT</el-radio>
            <el-radio value="REJECT">拒绝 REJECT</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="评审意见" prop="opinion">
          <el-input v-model="reviewForm.opinion" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="必填，原始意见永久保留" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="reviewDialogVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="reviewSubmitting" @click="submitReview">提交评审</BzButton>
      </template>
    </el-dialog>
  </el-drawer>
</template>

<style scoped>
.drawer-title {
  font-weight: 600;
  font-size: 15px;
}
.drawer-sub {
  margin-left: 10px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.mb8 {
  margin-bottom: 8px;
}
.mt8 {
  margin-top: 8px;
}
.ml4 {
  margin-left: 4px;
}
.sec-title {
  margin: 14px 0 8px;
  font-weight: 600;
  font-size: 13px;
}
.sub {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.toolbar-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
  gap: 10px;
}
.link-form {
  margin-bottom: 4px;
}
</style>
