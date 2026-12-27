<script setup lang="ts" name="EsopResumeCheckPanel">
/**
 * CanResume 四项逐条核验面板（§八）
 *
 * CanResume = ProfessionalApproved ∧ RequiredEvidenceComplete ∧ BlockingConditionsCleared ∧ ContextRevalidated
 *
 * 口径：
 * - POST /{issueId}/resume-check 已上线（只读不写状态，权限 mes:esop:exception:resume）：
 *   点击"执行服务端核验"拉取 EsopResumeCheckVO，items 按服务端 key/pass/reason 原样渲染——
 *   pass=null 为无载体不可判定（如 L3/L4 FE-G49），前端不得猜测回填；canResume 同为三值汇总。
 * - 未执行服务端核验时，保留前端只读预估（由 GET /{id} 详情字段推导第 1、2 项部分事实），
 *   仅作预检参考，不构成放行依据。放行动作本身仍走 mes:esop:exception:resume 权限（/reopen 端点）。
 * - U10：处理完成 ≠ 允许恢复；U09：生产协调不得替代专业解除确认；
 *   U12/FE-T50：严重安全异常普通管理员不得解除，且安全类一律禁止 REJECTED 路径——
 *   本表不承载安全类（U01 引用制），安全恢复确认在安全专业单据侧进行。
 */
import type { EsopResumeCheckItem, EsopResumeCheckResult, MesEsopIssue } from '@/api/mes/esop/issue'
import { resumeCheckEsopIssue } from '@/api/mes/esop/issue'
import { CAN_RESUME_ITEMS, RESUME_CLOSE_NOTE } from './constants'

const props = defineProps<{ issue?: MesEsopIssue }>()

/* ---------- 服务端核验 ---------- */
const serverResult = ref<EsopResumeCheckResult>()
const checking = ref(false)

async function runResumeCheck() {
  const it = props.issue
  if (!it) return
  checking.value = true
  try {
    const res = await resumeCheckEsopIssue(it.id)
    serverResult.value = res.data
  } finally {
    checking.value = false
  }
}

/** 服务端单项：key 对不上 §八 定义时按原 key 展示（不合并、不猜） */
const serverItems = computed(() =>
  (serverResult.value?.items || []).map((s: EsopResumeCheckItem) => {
    const def = CAN_RESUME_ITEMS.find((d) => d.key === s.key)
    return {
      key: s.key,
      name: def?.name || s.key,
      desc: def?.desc || '',
      tri: s.pass === true ? 'PASS' : s.pass === false ? 'FAIL' : 'UNKNOWN',
      reason: s.reason || '（服务端未给理由）',
    }
  }),
)
const serverCanResume = computed<'PASS' | 'FAIL' | 'UNKNOWN' | undefined>(() => {
  const v = serverResult.value?.canResume
  if (v === true) return 'PASS'
  if (v === false) return 'FAIL'
  if (v === null) return 'UNKNOWN'
  return undefined
})

type Verdict = 'PASS' | 'FAIL' | 'UNKNOWN'

interface CheckItem {
  key: string
  name: string
  desc: string
  verdict: Verdict
  detail: string
}

/** 前端预估（未执行服务端核验时的预检口径） */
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
        ? '本行设 ' + it.blockingLevel + ' 阻断：解除须 resume 权限人员操作并留痕；解除状态请点上方"执行服务端恢复核验"取 resume-check 结果，勿以本预估代替。' +
          (it.blockingLevel === 'L3' || it.blockingLevel === 'L4' ? ' L3/L4 跨域阻断待 FE-G49，服务端对应项 pass=null。' : '')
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

/** 切换异常时清空服务端核验结果，避免串显 */
watch(
  () => props.issue?.id,
  () => {
    serverResult.value = undefined
  },
)
</script>

<template>
  <div>
    <div class="formula">
      CanResume = ProfessionalApproved ∧ RequiredEvidenceComplete ∧ BlockingConditionsCleared ∧ ContextRevalidated
    </div>

    <!-- 服务端核验（POST /{issueId}/resume-check，只读不写状态） -->
    <div v-if="issue" class="check-bar">
      <el-button type="primary" plain size="small" :loading="checking" @click="runResumeCheck" v-hasPermi="['mes:esop:exception:resume']">
        执行服务端恢复核验
      </el-button>
      <span class="bar-tip">核验只读不写状态；放行动作仍走 /reopen（同一 resume 权限）。pass=待核验 表示服务端无载体（如 L3/L4 FE-G49），不以前端猜测代替。</span>
    </div>
    <el-alert
      v-if="serverResult && serverCanResume"
      :type="serverCanResume === 'PASS' ? 'success' : serverCanResume === 'FAIL' ? 'error' : 'warning'"
      :closable="false"
      show-icon
      style="margin-bottom: 10px"
    >
      <template #title>
        服务端 canResume =
        {{ serverCanResume === 'PASS' ? 'true（四项全真，具备放行条件，执行仍须 resume 权限人员确认）' : serverCanResume === 'FAIL' ? 'false（存在不满足项，不得恢复生产）' : 'null（存在无载体项，不可判定，须线下核验后人工放行）' }}
        <template v-if="serverResult.execStatus">；关联执行状态 {{ serverResult.execStatus }}</template>
      </template>
    </el-alert>
    <el-table v-if="serverResult" :data="serverItems" size="small" border style="margin-bottom: 14px">
      <el-table-column label="核验项" width="220">
        <template #default="s">
          <b>{{ s.row.name }}</b>
          <div class="detail">{{ s.row.desc }}</div>
        </template>
      </el-table-column>
      <el-table-column label="判定" width="100" align="center">
        <template #default="s">
          <el-tag :type="verdictTag(s.row.tri as Verdict)" size="small">{{ verdictLabel(s.row.tri as Verdict) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="服务端理由（原样透出）" min-width="260">
        <template #default="s">{{ s.row.reason }}</template>
      </el-table-column>
    </el-table>

    <!-- 前端只读预估（未执行服务端核验时的预检口径） -->
    <el-divider content-position="left">前端只读预估（预检参考，不构成放行依据）</el-divider>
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
        {{ allPass ? '四项预估通过：请再点上方按钮取服务端 resume-check 结论后由 resume 权限人员放行' : anyFail ? '存在不满足项：不得恢复生产' : '存在待核验项：以服务端 resume-check 为准，无载体项（pass=null）须线下核验后人工放行' }}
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
.check-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}
.bar-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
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
