<script setup lang="ts" name="EsopIssueDetailDrawer">
/**
 * FE-06-03/04/05/06 异常详情（上下文 / 处置流水 / 阻断范围 / CanResume 核验 四视图）
 *
 * - 处置流水优先取 GET /{issueId}/history（服务端单轮重建：node/nodeName/done/time/operatorId/note）；
 *   接口异常或历史空时回退实体留痕字段重建（登记→分派/改派→处理→复核→关闭/重开）
 * - 专业单据引用：只存"引用 + 状态 + 阻断影响"，不复制处置内容（U01/FE-G57）；
 *   目标路由未注册前为禁用占位按钮
 * - 底部动作与列表页同守卫同权限，close（FIXED/REJECTED 双决策）与 resume 分权展示
 */
import type { EsopIssueHistoryNode, MesEsopIssue } from '@/api/mes/esop/issue'
import { getEsopIssue, getEsopIssueHistory } from '@/api/mes/esop/issue'
import { DISPATCH_MATRIX, ESOP_SOURCE_CATEGORIES, IDEMPOTENT_KEY_NOTE } from './constants'
import type { EsopActionMode } from './constants'
import IssueActionDialog from './IssueActionDialog.vue'
import BlockingScopePanel from './BlockingScopePanel.vue'
import ResumeCheckPanel from './ResumeCheckPanel.vue'

const emit = defineEmits<{ (e: 'success'): void }>()

const visible = ref(false)
const loading = ref(false)
const issue = ref<MesEsopIssue>()
const activeTab = ref('base')
const actionDialogRef = ref()
const historyNodes = ref<EsopIssueHistoryNode[]>([])

async function open(id: string) {
  visible.value = true
  activeTab.value = 'base'
  await reload(id)
}

async function reload(id?: string) {
  const target = id || issue.value?.id
  if (!target) return
  loading.value = true
  try {
    const res = await getEsopIssue(target)
    issue.value = res.data
    // 处置流水服务端历史（失败不阻断详情，回退字段重建）
    try {
      const h = await getEsopIssueHistory(target)
      historyNodes.value = h.data || []
    } catch {
      historyNodes.value = []
    }
  } finally {
    loading.value = false
  }
}

/* ---------- 主/子状态展示 ---------- */
const mainLabel: Record<string, string> = { OPEN: '待受理', ACKED: '已受理', FIXING: '处理中', CLOSED: '已关闭' }
const subLabel: Record<string, string> = {
  REPORTED: '已上报', PENDING_ASSIGNMENT: '待分配', ASSIGNED: '已分配', PROCESSING: '处理中',
  PENDING_REVIEW: '待复核', RESOLVED: '已解决', PENDING_RESUME: '待恢复', REJECTED: '已驳回',
  REOPENED: '已重开', CLOSED: '已关闭',
}
const typeLabel: Record<string, string> = {
  CONTENT_ERROR: '内容错误', NOT_MATCH_REALITY: '与实际不符', MISSING_STEP: '缺少步骤', UNCLEAR: '表述不清',
}
const sevLabel: Record<string, string> = { HIGH: '高', MEDIUM: '中', LOW: '低' }
const sevTag: Record<string, string> = { HIGH: 'danger', MEDIUM: 'warning', LOW: 'info' }

/* ---------- 处置流水：服务端 history 优先，字段重建兜底 ---------- */
interface FlowNode { label: string; time?: string; actor?: string; note?: string; done: boolean }
/** 实体留痕字段重建（history 空/异常时兜底，仅覆盖本轮单据可见节点） */
function flowFromFields(it: MesEsopIssue): FlowNode[] {
  return [
    { label: '登记上报', time: it.createTime, actor: it.reporterId, note: '编号 ' + it.issueNo + '，同源判重通过', done: true },
    {
      label: it.reassignTime ? '改派' : '分派',
      time: it.reassignTime || undefined,
      actor: it.reassignBy || it.handlerUserId,
      note: it.reassignReason ? '理由：' + it.reassignReason : it.handlerUserId ? '处理人 ' + it.handlerUserId : '未分派',
      done: !!it.handlerUserId,
    },
    { label: '专业处理', time: it.handledTime, actor: it.handledBy, note: it.actionTaken ? '原因+措施已留痕' : '未提交', done: !!it.handledTime },
    {
      label: '专业复核',
      time: it.reviewTime,
      actor: it.reviewerId,
      note: it.reviewComment || (it.subStatus === 'RESOLVED' ? '已通过' : '未复核'),
      done: !!it.reviewerId,
    },
    {
      label: it.closedTime ? '关闭' : '重开历史（第 ' + (it.reopenCount || 0) + ' 次）',
      time: it.closedTime,
      actor: it.closedBy,
      note: it.fixedVersionId ? '整改新版本 ' + it.fixedVersionId : undefined,
      done: it.issueStatus === 'CLOSED',
    },
  ]
}
const flowSource = computed<'server' | 'fields'>(() => (historyNodes.value.length ? 'server' : 'fields'))
const flow = computed<FlowNode[]>(() => {
  if (historyNodes.value.length) {
    return historyNodes.value.map((n: EsopIssueHistoryNode) => ({
      label: n.nodeName || n.node || '-',
      time: n.time,
      actor: n.operatorId,
      note: n.note,
      done: n.done !== false,
    }))
  }
  const it = issue.value
  return it ? flowFromFields(it) : []
})

/* ---------- 专业引用跳转占位（U01 引用制） ---------- */
const refTargets = computed(() =>
  ESOP_SOURCE_CATEGORIES.filter((c) => c.carrier === 'REF').map((c) => ({
    code: c.code,
    family: c.family,
    name: c.name,
    owner: c.owner,
    module: c.refModule,
  })),
)

/* ---------- 分派矩阵（按本行类型近似匹配展示） ---------- */
const matchedMatrixRow = computed(() => {
  const t = issue.value?.issueType
  if (!t) return null
  if (t === 'CONTENT_ERROR' || t === 'UNCLEAR') return DISPATCH_MATRIX[0]
  if (t === 'MISSING_STEP') return DISPATCH_MATRIX[1]
  if (t === 'NOT_MATCH_REALITY') return DISPATCH_MATRIX[0]
  return null
})

/* ---------- 动作守卫（与服务端一致，权限由 v-hasPermi 控制） ---------- */
function canAssign() { return !!issue.value && issue.value.issueStatus !== 'CLOSED' }
function canProcess() { return !!issue.value && issue.value.issueStatus !== 'CLOSED' }
function canReview() { return issue.value?.issueStatus === 'FIXING' }
function canClose() { return issue.value?.subStatus === 'RESOLVED' }
/** REJECTED 无效关闭：免 fixedVersionId、closeReason 必填；仅要求未关闭（服务端口径） */
function canRejectClose() { return !!issue.value && issue.value.issueStatus !== 'CLOSED' }
function canReopen() { return issue.value?.issueStatus === 'CLOSED' }

function handleAction(mode: EsopActionMode) {
  if (issue.value) actionDialogRef.value?.open(issue.value, mode)
}
function onActionSuccess() {
  reload()
  emit('success')
}

defineExpose({ open })
</script>

<template>
  <el-drawer v-model="visible" size="72%" :title="'异常详情 ' + (issue?.issueNo || '')" append-to-body>
    <div v-loading="loading">
      <template v-if="issue">
        <!-- 概要条 -->
        <div class="summary">
          <el-descriptions :column="4" size="small" border>
            <el-descriptions-item label="主状态">
              <el-tag size="small">{{ mainLabel[issue.issueStatus] || issue.issueStatus }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="子状态">
              <el-tag size="small" type="warning">{{ subLabel[issue.subStatus] || issue.subStatus }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="严重程度">
              <el-tag :type="(sevTag[issue.severity] as any) || 'info'" size="small">{{ sevLabel[issue.severity] || issue.severity }}</el-tag>
              <el-tooltip content="U08：严重程度不推导处理权限与阻断范围（正交展示）" placement="top">
                <el-icon style="margin-left: 4px"><InfoFilled /></el-icon>
              </el-tooltip>
            </el-descriptions-item>
            <el-descriptions-item label="阻断级别">
              {{ issue.blockingLevel || '未设' }}
            </el-descriptions-item>
            <el-descriptions-item label="缺陷类型">{{ typeLabel[issue.issueType] || issue.issueType }}</el-descriptions-item>
            <el-descriptions-item label="重开次数">{{ issue.reopenCount ?? 0 }}</el-descriptions-item>
            <el-descriptions-item label="上报人">{{ issue.reporterId || '-' }}</el-descriptions-item>
            <el-descriptions-item label="SOP 责任人">{{ issue.ownerUserId || '未回填（登记时无 sop_master 快照）' }}</el-descriptions-item>
            <el-descriptions-item label="处理人">{{ issue.handlerUserId || '未分派' }}</el-descriptions-item>
            <el-descriptions-item label="异常描述" :span="4">{{ issue.issueDesc }}</el-descriptions-item>
          </el-descriptions>
        </div>

        <!-- 动作按钮：close 与 resume 分权（U10） -->
        <div class="actions">
          <el-button type="primary" plain size="small" :disabled="!canAssign()" @click="handleAction('assign')" v-hasPermi="['mes:esop:exception:assign']">分派 / 改派</el-button>
          <el-button type="primary" plain size="small" :disabled="!canProcess()" @click="handleAction('process')" v-hasPermi="['mes:esop:exception:process']">处理提交</el-button>
          <el-button type="warning" plain size="small" :disabled="!canReview()" @click="handleAction('review')" v-hasPermi="['mes:esop:exception:review']">专业复核</el-button>
          <el-button type="success" plain size="small" :disabled="!canClose()" @click="handleAction('close')" v-hasPermi="['mes:esop:exception:close']">有效关闭</el-button>
          <el-tooltip content="REJECTED 无效关闭：判定异常无效，免整改版本但理由必填（U02）；安全类经引用制不落本表，天然禁走此路径" placement="top">
            <el-button type="danger" plain size="small" :disabled="!canRejectClose()" @click="handleAction('closeRejected')" v-hasPermi="['mes:esop:exception:close']">驳回关闭</el-button>
          </el-tooltip>
          <el-button type="danger" plain size="small" :disabled="!canReopen()" @click="handleAction('reopen')" v-hasPermi="['mes:esop:exception:resume']">重开 / 阻断解除复核</el-button>
        </div>

        <el-tabs v-model="activeTab">
          <el-tab-pane label="上下文与处置流水" name="base">
            <el-descriptions title="生产上下文（FE-T43/T52 追溯链）" :column="3" size="small" border>
              <el-descriptions-item label="SOP">{{ issue.sopId || '-' }}</el-descriptions-item>
              <el-descriptions-item label="发现版本">{{ issue.sopVersionId || '-' }}</el-descriptions-item>
              <el-descriptions-item label="整改新版本">{{ issue.fixedVersionId || '未挂（CLOSED 硬前置）' }}</el-descriptions-item>
              <el-descriptions-item label="报工单 reportId">{{ issue.reportId || '-' }}</el-descriptions-item>
              <el-descriptions-item label="工序号">{{ issue.operationSeq ?? '-' }}</el-descriptions-item>
              <el-descriptions-item label="执行步骤">{{ issue.executionStepId || '-' }}</el-descriptions-item>
            </el-descriptions>
            <div class="tip idem">幂等键（U07）：{{ IDEMPOTENT_KEY_NOTE }}</div>

            <el-descriptions title="处置记录（不能只改状态）" :column="1" size="small" border style="margin-top: 12px">
              <el-descriptions-item label="原因分析">{{ issue.rootCause || '-' }}</el-descriptions-item>
              <el-descriptions-item label="处置措施">{{ issue.actionTaken || '-' }}</el-descriptions-item>
              <el-descriptions-item label="复核意见">{{ issue.reviewComment || '-' }}</el-descriptions-item>
            </el-descriptions>

            <el-divider content-position="left">
              处置流水
              <el-tag size="small" :type="flowSource === 'server' ? 'success' : 'info'" class="ml4">
                {{ flowSource === 'server' ? '服务端 GET /{issueId}/history（单轮重建，多轮细节见节点说明）' : '字段重建兜底（history 暂无节点）' }}
              </el-tag>
            </el-divider>
            <el-timeline>
              <el-timeline-item
                v-for="(n, idx) in flow"
                :key="idx"
                :timestamp="n.time || ''"
                :type="n.done ? 'primary' : 'info'"
                :hollow="!n.done"
              >
                <b>{{ n.label }}</b>
                <span v-if="n.actor" class="actor">操作人 {{ n.actor }}</span>
                <div v-if="n.note" class="note">{{ n.note }}</div>
              </el-timeline-item>
            </el-timeline>
          </el-tab-pane>

          <el-tab-pane label="分派与专业引用" name="dispatch">
            <el-descriptions title="本行责任归口" :column="3" size="small" border>
              <el-descriptions-item label="主要责任部门">{{ matchedMatrixRow?.dept || '-' }}</el-descriptions-item>
              <el-descriptions-item label="恢复确认">{{ matchedMatrixRow?.resumeConfirm || '-' }}</el-descriptions-item>
              <el-descriptions-item label="备注">最终归口以后端处理人为准</el-descriptions-item>
            </el-descriptions>
            <el-divider content-position="left">八行专业分派矩阵（§六，展示口径）</el-divider>
            <el-table :data="DISPATCH_MATRIX" size="small" border>
              <el-table-column prop="category" label="异常类别" min-width="140" />
              <el-table-column prop="dept" label="主要责任部门" min-width="150" />
              <el-table-column prop="resumeConfirm" label="恢复确认" min-width="160" />
            </el-table>
            <el-divider content-position="left">专业单据引用跳转（占位：ESOP 只存引用与状态，不复制处置内容 U01/FE-G57）</el-divider>
            <div class="refs">
              <el-tooltip v-for="r in refTargets" :key="r.code || r.name" content="目标专业页面路由未注册（FE-G47 两层结构第二层），落地后改为可点击跳转" placement="top">
                <el-button size="small" disabled>
                  {{ r.name }} → {{ r.module }}（{{ r.owner }}）
                </el-button>
              </el-tooltip>
            </div>
            <div class="tip">生产协调可催办协调，但不得替代技术 / 质量 / 设备 / 安全专业责任人的风险解除确认（U09）。</div>
          </el-tab-pane>

          <el-tab-pane label="阻断范围" name="blocking" lazy>
            <BlockingScopePanel :issue="issue" />
          </el-tab-pane>

          <el-tab-pane label="恢复核验 CanResume" name="resume" lazy>
            <ResumeCheckPanel :issue="issue" />
          </el-tab-pane>
        </el-tabs>
      </template>
      <el-empty v-else description="加载中…" />
    </div>

    <IssueActionDialog ref="actionDialogRef" @success="onActionSuccess" />
  </el-drawer>
</template>

<style scoped>
.summary {
  margin-bottom: 12px;
}
.actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}
.actions .el-button + .el-button {
  margin-left: 0;
}
.tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
}
.idem {
  margin-top: 6px;
}
.actor {
  margin-left: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.ml4 {
  margin-left: 4px;
}
.note {
  font-size: 12px;
  margin-top: 2px;
}
.refs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
</style>
