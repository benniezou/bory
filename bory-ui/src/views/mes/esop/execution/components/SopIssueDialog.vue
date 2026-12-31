<script setup lang="ts" name="SopIssueDialog">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * 现场异常入口（FE-04 §六 + W11）
 *
 * - 落 mes_esop_issue，issue_type 四值：内容错误/与实际不符/缺少步骤/表述不清；
 *   现场"内容疑问"映射"表述不清（UNCLEAR）"。
 * - 设备异常属 EAM，不入 ESOP 问题单——只留跳转入口（W11/FE-G36）。
 * - handler_user_id 默认 SOP 责任人（服务端缺省）；CLOSED 必须关联整改后发布的新版本（后端硬前置）。
 */
import { addEsopIssue, type EsopCandidate, type EsopIssueRegister } from '@/api/mes/esop/site'

const visible = defineModel<boolean>({ required: true })
const props = defineProps<{
  context?: { moNo?: string; reportId?: string; operationSeq?: number }
  focusCandidate?: EsopCandidate
}>()

const { proxy } = getCurrentInstance() as any
const { mes_esop_issue_type, mes_esop_blocking_level } = useDict('mes_esop_issue_type', 'mes_esop_blocking_level')

const submitting = ref(false)
const formRef = ref()
const form = reactive<EsopIssueRegister>({
  issueType: 'UNCLEAR',
  issueDesc: '',
  blockingLevel: undefined as string | undefined,
  sopId: undefined,
  sopVersionId: undefined,
  reportId: undefined,
  operationSeq: undefined,
  executionStepId: undefined,
})

watch(visible, (v: boolean) => {
  if (v) {
    form.sopId = props.focusCandidate?.sopId
    form.sopVersionId = props.focusCandidate?.sopVersionId
    form.reportId = props.context?.reportId
    form.operationSeq = props.context?.operationSeq
  }
})

function submit() {
  if (!form.issueDesc.trim()) {
    proxy?.$modal.msgWarning('请填写异常描述（提交异常并承担责任需已确认人员身份）')
    return
  }
  submitting.value = true
  addEsopIssue({ ...form })
    .then(() => {
      proxy?.$modal.msgSuccess('异常已登记（mes_esop_issue），默认由 SOP 责任人跟进')
      visible.value = false
      form.issueDesc = ''
    })
    .finally(() => {
      submitting.value = false
    })
}

/** 设备异常：转 EAM 维修单，不入 ESOP 问题单（只留跳转，W11/FE-G36） */
function gotoEam() {
  const router = proxy?.$router
  proxy?.$modal
    .confirm('设备异常应走 EAM 设备维修流程（不登记 ESOP 问题单）。是否跳转 EAM 报修入口？')
    .then(() => {
      if (!router) return
      // 路由由后端动态下发，仅当 EAM 报修菜单已注册时跳转，否则提示走菜单进入
      const candidates = ['/eam/repair/order', '/eam/order/repair', '/eam/repair']
      const hit = candidates.find((p) => {
        try {
          const r = router.resolve(p)
          return r.matched.length > 0 && String(r.name || '') !== 'NotFound'
        } catch {
          return false
        }
      })
      if (hit) router.push(hit)
      else proxy?.$modal.msg('EAM 报修菜单路径以后端动态菜单为准，请从 EAM 模块进入设备报修')
    })
    .catch(() => {})
}
</script>

<template>
  <el-dialog v-model="visible" title="现场异常登记（SOP 内容问题四值）" width="560px">
    <el-form ref="formRef" :model="form" label-width="100px">
      <el-form-item label="异常类型" required>
        <el-radio-group v-model="form.issueType">
          <el-radio v-for="d in mes_esop_issue_type" :key="d.value" :value="d.value">{{ d.label }}</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="关联 SOP">
        <el-input :model-value="focusCandidate ? `${focusCandidate.sopName || focusCandidate.sopCode} ${focusCandidate.versionNo || ''}` : '（未选焦点，可全局登记）'" readonly />
      </el-form-item>
      <el-form-item label="阻断层级">
        <el-select v-model="form.blockingLevel" clearable placeholder="是否阻断作业（按级别字典）" style="width: 220px">
          <el-option v-for="d in mes_esop_blocking_level" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="异常描述" required>
        <el-input v-model="form.issueDesc" type="textarea" :rows="4" maxlength="500" show-word-limit
          placeholder="现象、位置、影响；SOP 缺失/EMPTY 场景请在此登记" />
      </el-form-item>
      <el-form-item label="设备异常">
        <el-button link type="warning" @click="gotoEam">设备故障 → 转 EAM 维修单（不计入 SOP 问题）</el-button>
      </el-form-item>
    </el-form>
    <template #footer>
      <BzButton @click="visible = false">取消</BzButton>
      <BzButton v-hasPermi="['mes:esop:exception:add']" variant="primary" :loading="submitting" @click="submit">
        提交异常
      </BzButton>
    </template>
  </el-dialog>
</template>
