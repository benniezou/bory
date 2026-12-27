<script setup lang="ts" name="EsopResumeCheckPanel">
/**
 * CanResume 四项逐条核验面板（§八）
 *
 * CanResume = ProfessionalApproved ∧ RequiredEvidenceComplete ∧ BlockingConditionsCleared ∧ ContextRevalidated
 *
 * 口径：
 * - 面板为只读核验展示。后端 GET /{id} 详情字段可推导第 1、2 项的部分事实；
 *   第 3、4 项（阻断解除状态、上下文重新校验）当前无查询载体（resume-check / blocking-scope 端点缺失），
 *   显示"待核验"并说明依据，放行动作本身走 mes:esop:exception:resume 权限（后端当前载体为 /reopen 端点）。
 * - U10：处理完成 ≠ 允许恢复；U09：生产协调不得替代专业解除确认；
 *   U12/FE-T50：严重安全异常普通管理员不得解除，且安全类一律禁止 REJECTED 路径——
 *   本表不承载安全类（U01 引用制），安全恢复确认在安全专业单据侧进行。
 */
import type { MesEsopIssue } from '@/api/mes/esop/issue'
import { CAN_RESUME_ITEMS, RESUME_CLOSE_NOTE } from './constants'

const props = defineProps<{ issue?: MesEsopIssue }>()

type Verdict = 'PASS' | 'FAIL' | 'UNKNOWN'

interface CheckItem {
  key: string
  name: string
  desc: string
  verdict: Verdict
  detail: string
}

const items = computed<CheckItem[]>(() => {
  const it = props.issue
  const defs = CAN_RESUME_ITEMS
  if (!it) {
    return defs.map((d) => ({ ...d, verdict: 'UNKNOWN' as Verdict, detail: '未选择异常' }))
  }
  const reviewed = !!it.reviewerId && it.subStatus !== 'PROCESSING'
  const rejected = (it.reviewComment || '').startsWith('REJECT')
  const approved = reviewed && !rejected && ['RESOLVED', 'PENDING_RESUME', 'CLOSED'].includes(it.subStatus)
  const processed = !!it.rootCause && !!it.actionTaken
  return [
    {
      ...defs[0],
      verdict: approved ? 'PASS' : 'FAIL',
      detail: approved
        ? '复核人 ' + it.reviewerId + ' 已通过（子态 ' + it.subStatus + '）'
        : rejected
          ? '复核被驳回（REJECT 前缀），回处理中'
          : reviewed
            ? '复核意见存在但子态未达 RESOLVED'
            : '尚无专业复核记录（reviewerId 为空）',
    },
    {
      ...defs[1],
      verdict: processed ? 'PASS' : 'FAIL',
      detail: processed
        ? '原因与处置措施已留痕；处理证据的 DMS 引用字段尚无表列载体，证据完成度以处置记录 + 专业单据为准'
        : '根因 / 措施未提交完整（不能只改状态）',
    },
    {
      ...defs[2],
      verdict: it.blockingLevel ? 'UNKNOWN' : 'PASS',
      detail: it.blockingLevel
        ? '本行设 ' + it.blockingLevel + ' 阻断：解除须 resume 权限人员操作并留痕；解除状态查询端点（resume-check / blocking-scope）无载体，暂无法自动判定。' +
          (it.blockingLevel === 'L3' || it.blockingLevel === 'L4' ? ' L3/L4 跨域阻断待 FE-G49。' : '')
        : '本行未设阻断，视为无待解除项',
    },
    {
      ...defs[3],
      verdict: 'UNKNOWN',
      detail: '订单/工序/设备/模具/工位重新校验及重新匹配（新快照不覆盖旧，U11）由 FE-05 现场工作台执行，异常中心暂无校验结果回传载体',
    },
  ]
})

const allPass = computed(() => items.value.every((i: CheckItem) => i.verdict === 'PASS'))
const anyFail = computed(() => items.value.some((i: CheckItem) => i.verdict === 'FAIL'))

const verdictTag = (v: Verdict) => (v === 'PASS' ? 'success' : v === 'FAIL' ? 'danger' : 'warning')
const verdictLabel = (v: Verdict) => (v === 'PASS' ? '满足' : v === 'FAIL' ? '不满足' : '待核验')
</script>

<template>
  <div>
    <div class="formula">
      CanResume = ProfessionalApproved ∧ RequiredEvidenceComplete ∧ BlockingConditionsCleared ∧ ContextRevalidated
    </div>

    <el-steps v-if="issue" direction="vertical" space="70px" :active="4">
      <el-step v-for="i in items" :key="i.key" :status="i.verdict === 'PASS' ? 'success' : i.verdict === 'FAIL' ? 'error' : 'wait'">
        <template #title>
          <span class="name">{{ i.name }}</span>
          <el-tag :type="verdictTag(i.verdict)" size="small" style="margin-left: 8px">{{ verdictLabel(i.verdict) }}</el-tag>
        </template>
        <template #description>
          <div class="desc">{{ i.desc }}</div>
          <div class="detail">{{ i.detail }}</div>
        </template>
      </el-step>
    </el-steps>

    <el-alert v-if="issue" :type="allPass ? 'success' : anyFail ? 'error' : 'warning'" :closable="false" show-icon style="margin-top: 4px">
      <template #title>
        {{ allPass ? '四项核验通过：具备恢复放行条件（放行动作仍须 resume 权限人员确认执行）' : anyFail ? '存在不满足项：不得恢复生产' : '存在待核验项：后端核验载体（resume-check 端点）落地前不可仅凭本面板放行' }}
      </template>
      {{ RESUME_CLOSE_NOTE }}
    </el-alert>
    <el-empty v-else description="未选择异常" :image-size="60" />
  </div>
</template>

<style scoped>
.formula {
  font-family: var(--el-font-family-mono, monospace);
  font-size: 12px;
  background: var(--el-fill-color-light);
  padding: 6px 10px;
  border-radius: 4px;
  margin-bottom: 12px;
}
.name {
  font-weight: 600;
}
.desc {
  font-size: 12px;
  color: var(--el-text-color-regular);
}
.detail {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-top: 2px;
}
</style>
