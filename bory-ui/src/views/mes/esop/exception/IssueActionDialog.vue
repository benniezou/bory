<script setup lang="ts" name="EsopIssueActionDialog">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * FE-06-04/05/06 流转动作弹窗（分派 / 处理 / 复核 / 有效关闭 / 无效关闭 / 重开 单组件多模式）
 *
 * 服务端硬约束在前、前端体验在后：
 * - assign：已关闭不可指派；改派（已有处理人）必填理由（U04 留痕）；默认预填 ownerUserId（SOP 责任人回填）
 * - process：rootCause + actionTaken 必填——"不能只改状态"（原文）
 * - review：复核人≠处理人；驳回约定 reviewComment 以 REJECT 开头（服务端解析）
 * - close（closeDecision=FIXED）：fixedVersionId 硬前置 + 子态须 RESOLVED（U03）；与 resume 分权（U10）
 * - closeRejected（closeDecision=REJECTED）：无效关闭判定异常不成立，免版本、closeReason 必填，仅要求未关闭（U02）
 * - reopen：仅 CLOSED；理由必填；reopen_count+1 不修改原历史（规则④⑤）
 */
import type { MesEsopIssue } from '@/api/mes/esop/issue'
import {
  assignEsopIssue,
  closeEsopIssue,
  processEsopIssue,
  reopenEsopIssue,
  reviewEsopIssue,
} from '@/api/mes/esop/issue'
import HandlerSelect from './HandlerSelect.vue'
import { RESUME_CLOSE_NOTE } from './constants'
import type { EsopActionMode } from './constants'

const emit = defineEmits<{ (e: 'success'): void }>()
const { proxy } = getCurrentInstance() as any

const visible = ref(false)
const submitting = ref(false)
const formRef = ref()
const mode = ref<EsopActionMode>('assign')
const issue = ref<MesEsopIssue>()

const form = reactive({
  handlerUserId: undefined as string | undefined,
  reassignReason: '',
  rootCause: '',
  actionTaken: '',
  reviewPass: true,
  reviewComment: '',
  fixedVersionId: '',
  closeReason: '',
  reopenReason: '',
})

const titles: Record<EsopActionMode, string> = {
  assign: '分派 / 改派',
  process: '处理结果提交',
  review: '专业复核',
  close: '有效关闭（closeDecision=FIXED，挂整改新版本）',
  closeRejected: '无效关闭（closeDecision=REJECTED，免版本须填理由）',
  reopen: '重开已关闭异常',
}

const isReassign = computed(() => mode.value === 'assign' && !!issue.value?.handlerUserId)

const rules = computed(() => {
  switch (mode.value) {
    case 'assign':
      return {
        handlerUserId: [{ required: true, message: '处理人必填', trigger: 'change' }],
        reassignReason: isReassign.value
          ? [{ required: true, message: '改派必须填写理由（留痕 reassignBy/Time）', trigger: 'blur' }]
          : [],
      }
    case 'process':
      return {
        rootCause: [{ required: true, message: '原因分析必填（不能只改状态）', trigger: 'blur' }],
        actionTaken: [{ required: true, message: '处置措施必填（不能只改状态）', trigger: 'blur' }],
      }
    case 'review':
      return {
        reviewComment: form.reviewPass
          ? []
          : [{ required: true, message: '驳回必须填写驳回意见', trigger: 'blur' }],
      }
    case 'close':
      return {
        fixedVersionId: [
          { required: true, message: 'CLOSED 硬前置：必须关联整改后发布的新版本 ID（U03）', trigger: 'blur' },
        ],
      }
    case 'closeRejected':
      return {
        closeReason: [{ required: true, message: '无效关闭（REJECTED）必须填写理由', trigger: 'blur' }],
      }
    case 'reopen':
      return {
        reopenReason: [{ required: true, message: '重开必须填写理由（独立操作 + 审计留痕）', trigger: 'blur' }],
      }
    default:
      return {}
  }
})

function open(target: MesEsopIssue, m: EsopActionMode) {
  mode.value = m
  issue.value = target
  Object.assign(form, {
    // U04：默认处理人预填 SOP 责任人回填（ownerUserId），可改选他人
    handlerUserId: m === 'assign' ? target.ownerUserId || undefined : undefined,
    reassignReason: '',
    rootCause: target.rootCause || '',
    actionTaken: target.actionTaken || '',
    reviewPass: true,
    reviewComment: '',
    fixedVersionId: target.fixedVersionId || '',
    closeReason: '',
    reopenReason: '',
  })
  visible.value = true
  nextTick(() => formRef.value?.clearValidate())
}

function handleSubmit() {
  const row = issue.value
  if (!row) return
  const act: EsopActionMode = mode.value
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    submitting.value = true
    let task: Promise<any>
    if (mode.value === 'assign') {
      task = assignEsopIssue({
        issueId: row.id,
        handlerUserId: form.handlerUserId,
        reassignReason: isReassign.value ? form.reassignReason : undefined,
      })
    } else if (mode.value === 'process') {
      task = processEsopIssue({ issueId: row.id, rootCause: form.rootCause, actionTaken: form.actionTaken })
    } else if (mode.value === 'review') {
      // 服务端约定：REJECT 前缀 = 驳回（回 PROCESSING）；通过 → RESOLVED
      const comment = form.reviewPass
        ? form.reviewComment || '复核通过'
        : 'REJECT:' + form.reviewComment
      task = reviewEsopIssue({ issueId: row.id, reviewComment: comment })
    } else if (mode.value === 'close') {
      task = closeEsopIssue({ issueId: row.id, closeDecision: 'FIXED', fixedVersionId: form.fixedVersionId })
    } else if (mode.value === 'closeRejected') {
      // 无效关闭：免 fixedVersionId、closeReason 必填（服务端 U02 校验；仅要求未关闭）
      task = closeEsopIssue({ issueId: row.id, closeDecision: 'REJECTED', closeReason: form.closeReason })
    } else {
      task = reopenEsopIssue({ issueId: row.id, reopenReason: form.reopenReason })
    }
    task
      .then(() => {
        proxy.$modal.msgSuccess(titles[act] + '成功')
        visible.value = false
        emit('success')
      })
      .finally(() => {
        submitting.value = false
      })
  })
}

defineExpose({ open })
</script>

<template>
  <el-dialog v-model="visible" :title="titles[mode]" width="620px" append-to-body :close-on-click-modal="false">
    <div v-if="issue" class="issue-head">
      <span class="no">{{ issue.issueNo }}</span>
      <el-tag size="small">{{ issue.issueType }}</el-tag>
      <el-tag size="small" type="warning">{{ issue.issueStatus }} / {{ issue.subStatus }}</el-tag>
    </div>

    <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
      <!-- 分派 -->
      <template v-if="mode === 'assign'">
        <el-form-item label="处理人" prop="handlerUserId">
          <HandlerSelect v-model="form.handlerUserId" />
        </el-form-item>
        <el-form-item v-if="isReassign" label="改派理由" prop="reassignReason">
          <el-input v-model="form.reassignReason" type="textarea" :rows="2" maxlength="200" show-word-limit placeholder="原处理人 + 改派原因（记录操作人与时间）" />
        </el-form-item>
        <div class="tip">默认处理人取 SOP 责任人（U04）；改派须留痕。专业归口见详情"分派矩阵"。</div>
      </template>

      <!-- 处理 -->
      <template v-if="mode === 'process'">
        <el-form-item label="原因分析" prop="rootCause">
          <el-input v-model="form.rootCause" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="根因（必填，不能只改状态）" />
        </el-form-item>
        <el-form-item label="处置措施" prop="actionTaken">
          <el-input v-model="form.actionTaken" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="措施与结果（必填）；证据走 DMS 引用，不复制" />
        </el-form-item>
        <div class="tip">处理完成（RESOLVED）≠ 允许恢复生产；恢复须另行 resume 核验（U10）。</div>
      </template>

      <!-- 复核 -->
      <template v-if="mode === 'review'">
        <el-form-item label="复核结论">
          <el-radio-group v-model="form.reviewPass">
            <el-radio :value="true">通过（→ RESOLVED）</el-radio>
            <el-radio :value="false">驳回（回 PROCESSING）</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="复核意见" prop="reviewComment">
          <el-input v-model="form.reviewComment" type="textarea" :rows="3" maxlength="500" show-word-limit :placeholder="form.reviewPass ? '可空，默认：复核通过' : '驳回原因（必填）'" />
        </el-form-item>
        <div class="tip">
          服务端硬校验：复核人不得为处理人（FE-T48）；{{ RESUME_CLOSE_NOTE }}
        </div>
      </template>

      <!-- 有效关闭 FIXED -->
      <template v-if="mode === 'close'">
        <el-form-item label="关闭决策">
          <el-tag size="small" type="success">FIXED（有效关闭：问题已整改）</el-tag>
        </el-form-item>
        <el-form-item label="整改新版本ID" prop="fixedVersionId">
          <el-input v-model="form.fixedVersionId" placeholder="整改后发布的 SOP 新版本 ID（fixedVersionId）" />
        </el-form-item>
        <div class="tip">U03：SOP 类异常未挂整改后新版本 ID 不得关闭（服务端同时要求子态 RESOLVED，即复核已通过）。close 与 resume 分权。</div>
      </template>

      <!-- 无效关闭 REJECTED -->
      <template v-if="mode === 'closeRejected'">
        <el-form-item label="关闭决策">
          <el-tag size="small" type="danger">REJECTED（无效关闭：判定异常不成立）</el-tag>
        </el-form-item>
        <el-form-item label="无效理由" prop="closeReason">
          <el-input v-model="form.closeReason" type="textarea" :rows="3" maxlength="300" show-word-limit placeholder="为何判定无效（必填；服务端子态置 REJECTED、理由落 remark 留痕）" />
        </el-form-item>
        <div class="tip">无效关闭免 fixedVersionId（服务端不校验整改版本，仅要求未关闭）；主态收敛 CLOSED、子态 REJECTED（U02 九态）。安全类异常经引用制不落本表，天然禁走此路径（U01/U12）。</div>
      </template>

      <!-- 重开 -->
      <template v-if="mode === 'reopen'">
        <el-form-item label="重开理由" prop="reopenReason">
          <el-input v-model="form.reopenReason" type="textarea" :rows="3" maxlength="300" show-word-limit placeholder="问题重新发生 → 建新记录并关联原异常；重开独立操作、审计留痕，不修改原历史" />
        </el-form-item>
        <div class="tip">重开权限为 mes:esop:exception:resume（后端 reopen 与 L1/L2 阻断解除复核共用 resume 权限）。reopen_count 已 {{ issue?.reopenCount ?? 0 }} 次。</div>
      </template>
    </el-form>

    <template #footer>
      <BzButton @click="visible = false">取 消</BzButton>
      <BzButton variant="primary" :loading="submitting" @click="handleSubmit">确 定</BzButton>
    </template>
  </el-dialog>
</template>

<style scoped>
.issue-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}
.issue-head .no {
  font-weight: 600;
}
.tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
}
</style>
