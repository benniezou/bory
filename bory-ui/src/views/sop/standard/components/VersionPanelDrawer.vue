<script setup lang="ts" name="SopVersionPanelDrawer">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * SOP 版本管理面板（FE-01-04 + FE-01-05 审核发布，页内抽屉）
 *
 * 基线口径：
 * - 版本 7 态（X01），驳回/审核通过是 sop_review 结论而非版本状态，前端不实现状态机判定；
 * - I1 同一 SOP 任一时刻最多一个 EFFECTIVE；I2 EFFECTIVE 区间两两不相交（左闭右开）；
 *   I3 SCHEDULED→EFFECTIVE、EFFECTIVE→SUPERSEDED 只由定时任务/发布事务推动，
 *   前端不提供任何手工改状态入口（本页只有命令端点）。
 * - 版本查看按快照还原，不读当前最新内容；已发布历史版本禁止直接修改。
 * - 比较版本差异一期降级为并排查看两份快照（X10/FE-G07）。
 * - 审核策略：提交弹窗只读展示三层解析预览（分类+风险 → 分类 → DEFAULT），
 *   提交时后端立刻固化 policy_snapshot；审核人 ≠ 提交人（同人不同阶段也不行）。
 */
import type { SopReview, SopStandardRow, SopVersion, SopVersionDetailVO } from '@/api/sop/types'
import {
  createVersion,
  getVersionDetail,
  listVersions,
  publishVersion,
  retireVersion,
  reviewVersion,
  submitVersion,
  suspendVersion,
  updateVersionMeta,
  getVersionContent,
  resumeVersion,
} from '@/api/sop/standard'
import { listPolicy, listPolicyStages } from '@/api/sop/policy'
import { parsePolicySnapshot, newRequestKey, versionActions } from '../../shared'
import SnapshotViewer from '../../components/SnapshotViewer.vue'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{
  modelValue: boolean
  /** 列表行（含主档状态/分类等展示信息） */
  row?: SopStandardRow
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', v: boolean): void
  (e: 'edit-content', versionId: string): void
  (e: 'changed'): void
}>()

const { proxy } = getCurrentInstance() as any
const { sop_version_status, sop_review_result, sop_release_type } = useDict(
  'sop_version_status',
  'sop_review_result',
  'sop_release_type',
)

const loading = ref(false)
const versions = ref<SopVersion[]>([])
const versionById = computed(() => {
  const map: Record<string, SopVersion> = {}
  versions.value.forEach((v: SopVersion) => v.id && (map[v.id] = v))
  return map
})

async function load() {
  if (!props.row?.id) return
  loading.value = true
  try {
    const res = await listVersions(props.row.id)
    versions.value = res.data || []
  } finally {
    loading.value = false
  }
}

watch(
  () => props.modelValue,
  (v: boolean) => v && load(),
)

function afterCommand(msg: string) {
  proxy?.$modal.msgSuccess(msg)
  load()
  emit('changed')
}

// ===== 版本属性（DRAFT：生效/失效时间、变更说明；PUT /sop/standard/version/{versionId} 唯一写入口） =====
const metaVisible = ref(false)
const metaSubmitting = ref(false)
const metaForm = reactive({ versionId: '', effectiveTime: '', expireTime: '', changeReason: '' })
function openMeta(v: SopVersion) {
  Object.assign(metaForm, {
    versionId: v.id!,
    effectiveTime: v.effectiveTime || '',
    expireTime: v.expireTime || '',
    changeReason: v.changeReason || '',
  })
  metaVisible.value = true
}
async function submitMeta() {
  if (metaForm.expireTime && metaForm.effectiveTime && metaForm.expireTime <= metaForm.effectiveTime) {
    proxy?.$modal.msgWarning('失效时间必须晚于生效时间（区间左闭右开，I2 前置）')
    return
  }
  metaSubmitting.value = true
  try {
    await updateVersionMeta(metaForm.versionId, {
      effectiveTime: metaForm.effectiveTime || undefined,
      expireTime: metaForm.expireTime || undefined,
      changeReason: metaForm.changeReason || undefined,
    })
    afterCommand('版本属性已保存')
    metaVisible.value = false
  } finally {
    metaSubmitting.value = false
  }
}

// ===== 提交审核（策略只读预览） =====
const submitVisible = ref(false)
const submitTarget = ref<SopVersion>({})
const submitPreview = ref<Array<Record<string, any>>>([])
const submitPolicyCode = ref('')
const submitLoading = ref(false)
async function openSubmit(v: SopVersion) {
  if (!v.effectiveTime) {
    proxy?.$modal.msgWarning('提交审核前必须设定生效时间（后端强校验），请先在「版本属性」填写。')
    if (checkPermi(['sop:standard:edit'])) {
      openMeta(v)
    }
    return
  }
  submitTarget.value = v
  submitVisible.value = true
  // 三层解析预览（仅展示；权威快照在提交时由服务端固化）
  try {
    const res = await listPolicy({ pageNum: 1, pageSize: 100 })
    const policies = (res.rows || []).filter((p) => p.status === 'ENABLED')
    const exact = policies.find((p) => p.categoryId === props.row?.categoryId && p.riskLevel === props.row?.riskLevel)
    const wildcard = policies.find((p) => p.categoryId === props.row?.categoryId && !p.riskLevel)
    const fallback = policies.find((p) => p.policyCode === 'DEFAULT')
    const hit = exact || wildcard || fallback
    if (!hit) {
      submitPolicyCode.value = '未解析到可用策略（DEFAULT 缺失将无法提交）'
      submitPreview.value = []
      return
    }
    submitPolicyCode.value = `${hit.policyCode} ${hit.policyName || ''}（解析层：${exact ? '分类+风险精确' : wildcard ? '分类通配' : 'DEFAULT 兜底'}）`
    const stageRes = await listPolicyStages(hit.id!)
    submitPreview.value = stageRes.data || []
  } catch {
    submitPolicyCode.value = '策略预览加载失败（不影响提交，以后端固化快照为准）'
  }
}
async function doSubmit() {
  submitLoading.value = true
  try {
    await submitVersion(submitTarget.value.id!)
    submitVisible.value = false
    afterCommand('已提交审核，策略与内容快照已固化')
  } finally {
    submitLoading.value = false
  }
}

// ===== 审核（当前阶段/剩余阶段 + 结论） =====
const reviewVisible = ref(false)
const reviewLoading = ref(false)
const reviewSubmitting = ref(false)
const reviewDetail = ref<SopVersionDetailVO>({})
const reviewTarget = ref<SopVersion>({})
const decision = reactive({ result: 'APPROVED', comment: '' })
const reviewRules = computed(() => ({
  result: [{ required: true, message: '请选择审核结论', trigger: 'change' }],
  comment:
    decision.result === 'REJECTED' || decision.result === 'RETURNED'
      ? [{ required: true, message: '驳回/退回必须填写意见', trigger: 'blur' }]
      : [],
}))
const reviewRef = ref()
const previewStages = computed(() => parsePolicySnapshot(reviewDetail.value.policySnapshot)?.stages || [])
async function openReview(v: SopVersion) {
  reviewTarget.value = v
  decision.result = 'APPROVED'
  decision.comment = ''
  reviewVisible.value = true
  reviewLoading.value = true
  try {
    const res = await getVersionDetail(v.id!)
    reviewDetail.value = res.data || {}
  } finally {
    reviewLoading.value = false
  }
}
async function doReview() {
  const valid = await reviewRef.value?.validate().then(() => true).catch(() => false)
  if (!valid) return
  reviewSubmitting.value = true
  try {
    await reviewVersion(reviewTarget.value.id!, { result: decision.result, comment: decision.comment || undefined })
    reviewVisible.value = false
    const label = decision.result === 'APPROVED' ? '本阶段通过' : decision.result === 'REJECTED' ? '已驳回（版本退回 DRAFT）' : '已退回（版本退回 DRAFT）'
    afterCommand(label)
  } finally {
    reviewSubmitting.value = false
  }
}
function stageDone(stageCode?: string): boolean {
  return (reviewDetail.value.reviews || []).some(
    (r: SopReview) => r.reviewRound === reviewDetail.value.reviewRound && r.reviewStage === stageCode && r.reviewResult === 'APPROVED',
  )
}

// ===== 发布 =====
const publishVisible = ref(false)
const publishTarget = ref<SopVersion>({})
const publishForm = reactive({ releaseType: 'NORMAL', requestKey: '' })
const publishLoading = ref(false)
function openPublish(v: SopVersion) {
  reviewTargetGuard(v)
  publishTarget.value = v
  publishForm.releaseType = 'NORMAL'
  publishForm.requestKey = newRequestKey('pub')
  publishVisible.value = true
}
function reviewTargetGuard(_v: SopVersion) {}
async function doPublish() {
  publishLoading.value = true
  try {
    const res = await publishVersion(publishTarget.value.id!, { ...publishForm })
    const vo = res.data
    publishVisible.value = false
    proxy?.$modal.msgSuccess(vo?.message || `发布成功：${vo?.versionStatus || ''}`)
    load()
    emit('changed')
  } finally {
    publishLoading.value = false
  }
}

// ===== 暂停 / 恢复 / 废止 =====
async function openSuspend(v: SopVersion) {
  try {
    const res = await proxy?.$modal.prompt(
      `紧急暂停版本 ${v.versionNo}？原因必填（内容错误类以「内容错误」开头将禁止恢复，须走新版本，G07）`,
    )
    await suspendVersion(v.id!, { reason: res.value })
    afterCommand('已暂停')
  } catch {}
}
async function openResume(v: SopVersion) {
  if ((v.suspendReason || '').startsWith('内容错误')) {
    proxy?.$modal.msgWarning('内容错误类暂停不允许恢复，请基于历史版本创建新版本（G07）')
    return
  }
  try {
    await proxy?.$modal.confirm('恢复将进入新一轮审核流转（G07 口径），且 expire_time 保持原值。确认恢复？')
    await resumeVersion(v.id!, { newReviewRoundConfirmed: true })
    afterCommand('已恢复')
  } catch {}
}
async function openRetire(v: SopVersion) {
  try {
    const res = await proxy?.$modal.prompt(`废止版本 ${v.versionNo}？RETIRED 不可回、不物理删除。原因必填`)
    await retireVersion(v.id!, { reason: res.value })
    afterCommand('已废止')
  } catch {}
}

// ===== 基于此版新建 =====
const newVerVisible = ref(false)
const newVerTarget = ref<SopVersion>({})
const newVerForm = reactive({ changeReason: '', copyContent: true })
const newVerLoading = ref(false)
function openNewVersion(v: SopVersion) {
  newVerTarget.value = v
  newVerForm.changeReason = ''
  newVerForm.copyContent = true
  newVerVisible.value = true
}
async function doNewVersion() {
  if (!props.row?.id) return
  newVerLoading.value = true
  try {
    await createVersion(props.row.id, {
      sourceVersionId: newVerTarget.value.id,
      changeReason: newVerForm.changeReason || undefined,
      copyContent: newVerForm.copyContent,
    })
    newVerVisible.value = false
    afterCommand('新草稿已创建')
  } finally {
    newVerLoading.value = false
  }
}

// ===== 快照查看（支持并排两份，X10 一期降级口径） =====
const snapVisible = ref(false)
const snapLoadingA = ref(false)
const snapLoadingB = ref(false)
const snapA = ref<any>(null)
const snapB = ref<any>(null)
const snapTargetId = ref<string>('')
async function openSnapshot(v: SopVersion, compare?: SopVersion) {
  snapVisible.value = true
  snapTargetId.value = v.id || ''
  compareSel.value = compare?.id || ''
  snapA.value = null
  snapB.value = null
  snapLoadingA.value = true
  getVersionContent(v.id!)
    .then((res) => (snapA.value = res.data))
    .finally(() => (snapLoadingA.value = false))
  if (compare) {
    snapLoadingB.value = true
    getVersionContent(compare.id!)
      .then((res) => (snapB.value = res.data))
      .finally(() => (snapLoadingB.value = false))
  }
}
const compareSel = ref<string>('')

// ===== 审核记录 =====
const auditVisible = ref(false)
const auditLoading = ref(false)
const auditReviews = ref<SopReview[]>([])
async function openAudit(v: SopVersion) {
  auditVisible.value = true
  auditLoading.value = true
  try {
    const res = await getVersionDetail(v.id!)
    auditReviews.value = res.data?.reviews || []
  } finally {
    auditLoading.value = false
  }
}

/** 并排对比可选项：同 SOP 其它有快照的版本 */
const compareOptions = computed(() => versions.value.filter((v: SopVersion) => v.snapshotId))

/** 切换对比版本时加载右侧快照 */
watch(compareSel, async (id: string) => {
  if (!id) {
    snapB.value = null
    return
  }
  snapLoadingB.value = true
  try {
    const res = await getVersionContent(id)
    snapB.value = res.data
  } finally {
    snapLoadingB.value = false
  }
})
</script>

<template>
  <el-drawer
    :model-value="props.modelValue"
    :title="`版本管理 · ${props.row?.sopCode || ''} ${props.row?.sopName || ''}`"
    size="86%"
    append-to-body
    @update:model-value="emit('update:modelValue', $event)"
  >
    <el-alert type="info" :closable="false" show-icon style="margin-bottom: 10px">
      <template #title>
        不变量：I1 同一 SOP 任一时刻最多一个生效版本；I2 生效区间两两不相交（左闭右开）；
        I3 预定→生效、生效→顶替只由定时任务/发布事务推动 —— 前端不提供手工改状态入口，最终校验以后端为准。
      </template>
    </el-alert>

    <el-table v-loading="loading" :data="versions" border size="small">
      <el-table-column label="版本号" width="110" align="center">
        <template #default="scope">
          <el-text :bold="scope.row.id === props.row?.currentEffectiveVersionId">{{ scope.row.versionNo }}</el-text>
        </template>
      </el-table-column>
      <el-table-column label="版本状态" width="110" align="center">
        <template #default="scope"><dict-tag :options="sop_version_status" :value="scope.row.versionStatus" /></template>
      </el-table-column>
      <el-table-column label="生效时间" prop="effectiveTime" width="150" align="center">
        <template #default="scope">{{ scope.row.effectiveTime || '—（提交前必填）' }}</template>
      </el-table-column>
      <el-table-column label="失效时间" width="150" align="center">
        <template #default="scope">{{ scope.row.expireTime || '不设上限' }}</template>
      </el-table-column>
      <el-table-column label="修改说明" prop="changeReason" min-width="140" show-overflow-tooltip>
        <template #default="scope">{{ scope.row.changeReason || '-' }}</template>
      </el-table-column>
      <el-table-column label="提交/发布" width="150" align="center">
        <template #default="scope">
          <div class="cell-line">{{ scope.row.submittedTime || '-' }}</div>
          <div class="cell-line">{{ scope.row.publishedTime || '未发布' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="快照哈希（content_hash）" min-width="150" show-overflow-tooltip>
        <template #default="scope">{{ scope.row.contentHash || '未固化' }}</template>
      </el-table-column>
      <el-table-column label="顶替关系" width="110" align="center">
        <template #default="scope">{{ versionById[scope.row.supersededByVersionId || '']?.versionNo || '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="330" align="left" fixed="right">
        <template #default="scope">
          <el-button
            v-hasPermi="['sop:standard:version', 'mes:esop:replay:query']"
            link
            type="primary"
            @click="openSnapshot(scope.row, compareSel ? versionById[compareSel] : undefined)"
          >
            查看快照
          </el-button>
          <el-button
            v-hasPermi="['sop:standard:query', 'sop:standard:edit', 'sop:standard:approve', 'mes:esop:replay:query']"
            link
            type="primary"
            @click="openAudit(scope.row)"
          >审核记录</el-button>
          <template v-if="versionActions(scope.row.versionStatus).editContent">
            <el-button v-hasPermi="['sop:standard:edit']" link type="primary" @click="emit('edit-content', scope.row.id!)">内容维护</el-button>
            <el-button v-hasPermi="['sop:standard:edit']" link type="primary" @click="openMeta(scope.row)">版本属性</el-button>
          </template>
          <el-button v-if="versionActions(scope.row.versionStatus).submit" v-hasPermi="['sop:standard:submit']" link type="success" @click="openSubmit(scope.row)">提交审核</el-button>
          <template v-if="versionActions(scope.row.versionStatus).review">
            <el-button v-hasPermi="['sop:standard:approve']" link type="warning" @click="openReview(scope.row)">审核</el-button>
            <el-button v-hasPermi="['sop:standard:publish']" link type="success" @click="openPublish(scope.row)">发布</el-button>
          </template>
          <el-button v-if="versionActions(scope.row.versionStatus).suspend" v-hasPermi="['sop:standard:withdraw']" link type="danger" @click="openSuspend(scope.row)">暂停</el-button>
          <el-button v-if="versionActions(scope.row.versionStatus).resume" v-hasPermi="['sop:standard:withdraw']" link type="success" @click="openResume(scope.row)">恢复</el-button>
          <el-button v-if="versionActions(scope.row.versionStatus).retire" v-hasPermi="['sop:standard:withdraw']" link type="danger" @click="openRetire(scope.row)">废止</el-button>
          <el-button v-if="versionActions(scope.row.versionStatus).newVersion" v-hasPermi="['sop:standard:add']" link type="primary" @click="openNewVersion(scope.row)">基于此版新建</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 版本属性（仅 DRAFT） -->
    <el-dialog v-model="metaVisible" title="版本属性（草稿）" width="520px" append-to-body>
      <el-form label-width="100px">
        <el-form-item label="生效时间">
          <el-date-picker v-model="metaForm.effectiveTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="提交审核前必填（FE-G01：发布时必填，草稿可空）" style="width: 100%" />
        </el-form-item>
        <el-form-item label="失效时间">
          <el-date-picker v-model="metaForm.expireTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="可选；空=不设上限（受 I2 约束）" style="width: 100%" />
        </el-form-item>
        <el-form-item label="变更说明">
          <el-input v-model="metaForm.changeReason" type="textarea" :rows="2" placeholder="发布前必填（sop_release.change_reason 展示源）" />
        </el-form-item>
        <el-alert type="info" :closable="false" show-icon title="写入口：PUT /sop/standard/version/{versionId}（仅 DRAFT 可改，服务端拒绝非草稿；生效时间为提交审核必填项）。" />
      </el-form>
      <template #footer>
        <BzButton @click="metaVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="metaSubmitting" @click="submitMeta">保存</BzButton>
      </template>
    </el-dialog>

    <!-- 提交审核：策略只读预览 -->
    <el-dialog v-model="submitVisible" title="提交审核" width="560px" append-to-body>
      <el-alert type="info" :closable="false" show-icon :title="`解析策略：${submitPolicyCode}（提交时立刻固化快照；事后改策略不影响在审文件）`" style="margin-bottom: 10px" />
      <el-table :data="submitPreview" border size="small" style="margin-bottom: 10px">
        <el-table-column label="阶段序" prop="stageNo" width="70" align="center" />
        <el-table-column label="阶段码" prop="stageCode" width="100" align="center" />
        <el-table-column label="阶段名" prop="stageName" min-width="110" />
        <el-table-column label="审核角色" prop="reviewerRole" min-width="100" />
        <el-table-column label="指定审核人" width="110" align="center">
          <template #default="scope">{{ scope.row.reviewerUserId || '按角色' }}</template>
        </el-table-column>
        <el-table-column label="全过" width="60" align="center">
          <template #default="scope">{{ scope.row.mustAllPass === 1 ? '是' : '否' }}</template>
        </el-table-column>
        <el-table-column label="可跳过" width="70" align="center">
          <template #default="scope">{{ scope.row.allowSkip === 1 ? '是' : '否' }}</template>
        </el-table-column>
      </el-table>
      <el-alert type="warning" :closable="false" show-icon :title="`审核人不能是提交人（同人不同阶段也不行）；生效时间：${submitTarget.effectiveTime}`" />
      <template #footer>
        <BzButton @click="submitVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="submitLoading" @click="doSubmit">确认提交</BzButton>
      </template>
    </el-dialog>

    <!-- 审核 -->
    <el-dialog v-model="reviewVisible" title="SOP 审核" width="640px" append-to-body>
      <div v-loading="reviewLoading">
        <el-descriptions :column="3" border size="small" style="margin-bottom: 10px">
          <el-descriptions-item label="版本">{{ reviewTarget.versionNo }}</el-descriptions-item>
          <el-descriptions-item label="当前阶段">
            {{ reviewDetail.currentStage || '-' }}
          </el-descriptions-item>
          <el-descriptions-item label="轮次">第 {{ reviewDetail.reviewRound || '-' }} 轮</el-descriptions-item>
        </el-descriptions>
        <div class="audit-title">阶段进度（冻结快照）</div>
        <el-steps :active="0" align-center size="small" style="margin-bottom: 12px">
          <el-step
            v-for="s in previewStages"
            :key="s.stageNo"
            :title="s.stageName || s.stageCode"
            :status="stageDone(s.stageCode) ? 'success' : s.stageCode === reviewDetail.currentStage ? 'process' : 'wait'"
          />
        </el-steps>
        <el-form ref="reviewRef" :model="decision" :rules="reviewRules" label-width="90px">
          <el-form-item label="审核结论" prop="result">
            <el-radio-group v-model="decision.result">
              <el-radio value="APPROVED">通过</el-radio>
              <el-radio value="RETURNED">退回</el-radio>
              <el-radio value="REJECTED">驳回</el-radio>
            </el-radio-group>
            <div class="field-tip">驳回/退回：版本退回 DRAFT——是审核结论不是版本状态（X01）；末阶段通过后状态仍为 REVIEWING，发布是独立命令。</div>
          </el-form-item>
          <el-form-item label="意见" prop="comment">
            <el-input v-model="decision.comment" type="textarea" :rows="3" placeholder="驳回/退回必填" maxlength="1000" />
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <BzButton @click="reviewVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="reviewSubmitting" @click="doReview">提交结论</BzButton>
      </template>
    </el-dialog>

    <!-- 发布 -->
    <el-dialog v-model="publishVisible" title="发布（T1 事务：主档行锁 + I1/I2 校验）" width="520px" append-to-body>
      <el-form label-width="100px">
        <el-form-item label="发布类型">
          <el-select v-model="publishForm.releaseType" style="width: 100%">
            <el-option v-for="d in sop_release_type" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="幂等键">
          <el-input v-model="publishForm.requestKey" disabled />
        </el-form-item>
        <el-alert type="info" :closable="false" show-icon title="后端按生效时间判定结果：effective ≤ now → 立即生效（EFFECTIVE）；future → 预定生效（SCHEDULED，由定时任务推动，I3）。审核通过不等于立即生效。" />
      </el-form>
      <template #footer>
        <BzButton @click="publishVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="publishLoading" @click="doPublish">确认发布</BzButton>
      </template>
    </el-dialog>

    <!-- 基于此版新建 -->
    <el-dialog v-model="newVerVisible" :title="`基于 ${newVerTarget.versionNo} 创建新草稿`" width="520px" append-to-body>
      <el-form label-width="100px">
        <el-form-item label="变更说明">
          <el-input v-model="newVerForm.changeReason" type="textarea" :rows="2" placeholder="修改原因（发布前必填）" />
        </el-form-item>
        <el-form-item label="复制内容">
          <el-switch v-model="newVerForm.copyContent" active-text="复制步骤与资料" inactive-text="空白草稿" />
        </el-form-item>
        <el-alert type="warning" :closable="false" show-icon title="禁止直接修改已发布历史版本：原版本不动，复制为新 DRAFT（回退=基于历史版本建新版本走审核发布，不把 SUPERSEDED 改回）。" />
      </el-form>
      <template #footer>
        <BzButton @click="newVerVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="newVerLoading" @click="doNewVersion">创建</BzButton>
      </template>
    </el-dialog>

    <!-- 快照查看 / 并排对比（X10 一期降级） -->
    <el-dialog v-model="snapVisible" title="内容快照（按快照还原，不读当前最新内容）" width="80%">
      <div style="margin-bottom: 8px">
        <el-select v-model="compareSel" clearable placeholder="并排对比版本（可选，一期降级口径；差异高亮二期）" style="width: 280px">
          <el-option v-for="v in compareOptions.filter((x: SopVersion) => x.id !== snapTargetId)" :key="v.id" :label="v.versionNo" :value="v.id!" />
        </el-select>
      </div>
      <el-row :gutter="12">
        <el-col :span="compareSel ? 12 : 24"><SnapshotViewer :snapshot="snapA" :loading="snapLoadingA" /></el-col>
        <el-col v-if="compareSel" :span="12"><SnapshotViewer :snapshot="snapB" :loading="snapLoadingB" /></el-col>
      </el-row>
    </el-dialog>

    <!-- 审核记录（sop_review 全程追加不可改） -->
    <el-dialog v-model="auditVisible" title="审核记录" width="760px" append-to-body>
      <el-table v-loading="auditLoading" :data="auditReviews" border size="small">
        <el-table-column label="轮次" prop="reviewRound" width="60" align="center" />
        <el-table-column label="阶段" prop="reviewStage" width="90" align="center" />
        <el-table-column label="序" prop="reviewOrder" width="50" align="center" />
        <el-table-column label="审核人" width="130" align="center">
          <template #default="scope">{{ scope.row.reviewerId || '提交占位' }}</template>
        </el-table-column>
        <el-table-column label="角色" prop="reviewerRole" width="110" align="center" />
        <el-table-column label="结论" width="90" align="center">
          <template #default="scope"><dict-tag :options="sop_review_result" :value="scope.row.reviewResult" /></template>
        </el-table-column>
        <el-table-column label="意见" prop="reviewComment" min-width="140" show-overflow-tooltip />
        <el-table-column label="时间" prop="reviewTime" width="150" align="center" />
        <el-table-column label="内容一致断言" width="110" align="center">
          <template #default="scope">{{ scope.row.reviewSnapshotHash ? '已固化' : '-' }}</template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </el-drawer>
</template>

<style scoped>
.cell-line {
  font-size: 12px;
  line-height: 18px;
}
.audit-title {
  font-weight: 600;
  margin-bottom: 6px;
}
.field-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
