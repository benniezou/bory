<script setup lang="ts" name="EsopIssueFormDialog">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * FE-06-02 异常登记表单
 *
 * - 只受理 SOP 文件缺陷类（issueType 四值）；来源九类 × 二级 15 类作选择入口，
 *   选中"引用类"（设备/模具/安全等）时给出专业单据跳转占位说明，不允许落本表（U01）
 * - 二级分类 → issueType 显式映射展示（FE-G52），不允许前端自猜
 * - 同源幂等键提示（U07）：执行步骤+类型+未关闭，服务端判重
 * - 默认处理人（U04）：登记成功后由前端补调 assign 落人（后端 register 不收 handlerUserId）
 * - 阻断级别一期仅 L1/L2；L3/L4 无载体（FE-G49）置灰说明
 * - 严重程度不推导处理权限（U08），仅按二级分类默认展示
 */
import type { EsopIssueType, EsopIssueRegisterForm } from '@/api/mes/esop/issue'
import { assignEsopIssue, registerEsopIssue } from '@/api/mes/esop/issue'
import { checkPermi } from '@/utils/permission'
import { ESOP_SOURCE_CATEGORIES, DEFAULT_HANDLER_NOTE, IDEMPOTENT_KEY_NOTE } from './constants'
import HandlerSelect from './HandlerSelect.vue'

const emit = defineEmits<{ (e: 'success'): void }>()
const { proxy } = getCurrentInstance() as any

const visible = ref(false)
const submitting = ref(false)
const formRef = ref()

const canAssign = computed(() => checkPermi(['mes:esop:exception:assign']))
const sourceCode = ref<string>('SOP_CONTENT_ERROR')
const form = reactive({
  sopId: undefined as string | undefined,
  sopVersionId: undefined as string | undefined,
  reportId: undefined as string | undefined,
  operationSeq: undefined as number | undefined,
  executionStepId: undefined as string | undefined,
  blockingLevel: undefined as 'L1' | 'L2' | undefined,
  issueDesc: '',
  handlerUserId: undefined as string | undefined,
})

const rules = {
  issueDesc: [{ required: true, message: '异常描述必填', trigger: 'blur' }],
  sopId: [
    {
      validator: (_r: any, _v: any, cb: any) => {
        if (!form.sopId && !form.executionStepId) {
          cb(new Error('异常须挂 SOP 或执行步骤（至少其一）'))
        } else {
          cb()
        }
      },
      trigger: 'change',
    },
  ],
}

const sourceOptions = computed(() =>
  ESOP_SOURCE_CATEGORIES.map((c) => ({
    value: c.code,
    label: c.family + ' / ' + c.name,
    carrier: c.carrier,
  })),
)

const selectedSource = computed(() => ESOP_SOURCE_CATEGORIES.find((c) => c.code === sourceCode.value)!)
const mappedIssueType = computed(() => selectedSource.value?.issueType as EsopIssueType | undefined)
const defaultSeverity = computed(() => selectedSource.value?.defaultSeverity || 'MEDIUM')
/** 选中的是引用类来源：本表不承载，只给跳转占位 */
const isReferenceSource = computed(() => selectedSource.value?.carrier === 'REF')

const severityLabel: Record<string, string> = { HIGH: '高', MEDIUM: '中', LOW: '低' }
const issueTypeLabel: Record<string, string> = {
  CONTENT_ERROR: '内容错误',
  NOT_MATCH_REALITY: '与实际不符',
  MISSING_STEP: '缺少步骤',
  UNCLEAR: '表述不清',
}

function open(prefill?: Partial<typeof form> & { sourceCode?: string }) {
  sourceCode.value = prefill?.sourceCode || 'SOP_CONTENT_ERROR'
  Object.assign(form, {
    sopId: prefill?.sopId,
    sopVersionId: prefill?.sopVersionId,
    reportId: prefill?.reportId,
    operationSeq: prefill?.operationSeq,
    executionStepId: prefill?.executionStepId,
    blockingLevel: undefined,
    issueDesc: '',
    handlerUserId: undefined,
  })
  visible.value = true
  nextTick(() => formRef.value?.clearValidate())
}

function handleSubmit() {
  if (isReferenceSource.value) {
    proxy.$modal.msgWarning('该来源属专业处置单据承载（' + (selectedSource.value?.refModule || '') + '），ESOP 异常中心仅登记 SOP 文件缺陷类并展示引用')
    return
  }
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    submitting.value = true
    const payload: EsopIssueRegisterForm = {
      issueType: mappedIssueType.value!,
      sopId: form.sopId || undefined,
      sopVersionId: form.sopVersionId || undefined,
      reportId: form.reportId || undefined,
      operationSeq: form.operationSeq || undefined,
      executionStepId: form.executionStepId || undefined,
      blockingLevel: form.blockingLevel,
      issueDesc: form.issueDesc,
    }
    registerEsopIssue(payload)
      .then((res) => {
        const issueId = res.data
        // U04：登记接口不收处理人，选了默认处理人则登记成功后补派
        if (issueId && form.handlerUserId && canAssign.value) {
          return assignEsopIssue({ issueId: String(issueId), handlerUserId: form.handlerUserId })
        }
        return null
      })
      .then(() => {
        proxy.$modal.msgSuccess('登记成功')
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
  <el-dialog v-model="visible" title="异常登记（SOP 文件缺陷类）" width="720px" append-to-body :close-on-click-modal="false">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
      <el-form-item label="异常来源分类" required>
        <el-select v-model="sourceCode" style="width: 100%" placeholder="九类来源 / 15 项二级分类">
          <el-option v-for="o in sourceOptions" :key="o.value" :label="o.label" :value="o.value">
            <span>{{ o.label }}</span>
            <el-tag v-if="o.carrier === 'REF'" size="small" type="info" style="margin-left: 8px">专业单据引用</el-tag>
          </el-option>
        </el-select>
        <div class="tip">U01 两层结构：仅 SOP 文件缺陷三类落 mes_esop_issue；设备 / 模具 / 安全等专业异常只存引用跳转，不复制、不塞进四值类型。</div>
      </el-form-item>

      <template v-if="!isReferenceSource">
        <el-form-item label="映射缺陷类型">
          <el-tag type="danger">{{ issueTypeLabel[mappedIssueType || ''] || '-' }}</el-tag>
          <span class="tip" style="margin-left: 8px">二级分类 → issue_type 四值显式映射（FE-G52），服务端强校验四值之一</span>
        </el-form-item>
        <el-form-item label="默认严重程度">
          <el-tag :type="defaultSeverity === 'HIGH' ? 'danger' : defaultSeverity === 'MEDIUM' ? 'warning' : 'info'">
            {{ severityLabel[defaultSeverity] }}
          </el-tag>
          <span class="tip" style="margin-left: 8px">U08：严重程度仅为展示口径，不推导处理权限与阻断范围</span>
        </el-form-item>

        <el-form-item label="SOP ID">
          <el-input v-model="form.sopId" placeholder="关联 SOP（sopId，字符串）" clearable />
        </el-form-item>
        <el-form-item label="SOP 版本 ID">
          <el-input v-model="form.sopVersionId" placeholder="发现异常时的版本（sopVersionId）" clearable />
        </el-form-item>
        <el-form-item label="生产上下文">
          <el-input v-model="form.reportId" placeholder="MES 报工单 reportId" clearable style="width: 46%; margin-right: 4%" />
          <el-input-number v-model="form.operationSeq" :min="1" placeholder="工序号" controls-position="right" style="width: 26%" />
        </el-form-item>
        <el-form-item label="执行步骤 ID">
          <el-input v-model="form.executionStepId" placeholder="executionStepId（FE-T43/T52 追溯链）" clearable />
          <div class="tip">同源幂等（U07）：{{ IDEMPOTENT_KEY_NOTE }}</div>
        </el-form-item>
        <el-form-item label="阻断级别">
          <el-radio-group v-model="form.blockingLevel">
            <el-radio value="L1">L1 步骤级</el-radio>
            <el-radio value="L2">L2 作业级</el-radio>
            <el-radio value="L3" disabled>L3 设备/模具</el-radio>
            <el-radio value="L4" disabled>L4 生产范围</el-radio>
          </el-radio-group>
          <div class="tip">一期阻断层级仅 L1/L2；L3/L4 属跨域门禁，基线无载体（FE-G49），须专业授权 + 影响面清单后另行落地。</div>
        </el-form-item>
        <el-form-item v-if="canAssign" label="默认处理人">
          <HandlerSelect v-model="form.handlerUserId" />
          <div class="tip">{{ DEFAULT_HANDLER_NOTE }}</div>
        </el-form-item>
        <el-form-item label="异常描述" prop="issueDesc">
          <el-input v-model="form.issueDesc" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="现象 / 影响 / 发现位置（必填）" />
        </el-form-item>
      </template>

      <el-alert v-else type="warning" :closable="false" show-icon>
        <template #title>该二级分类由专业处置单据承载</template>
        归口：{{ selectedSource?.owner }}；去向（占位）：{{ selectedSource?.refModule }}。
        ESOP 异常中心只做发现登记与阻断控制，此分类不在 mes_esop_issue 建单；专业单据路由落地后此处改为跳转按钮。
      </el-alert>
    </el-form>

    <template #footer>
      <BzButton @click="visible = false">取 消</BzButton>
      <BzButton v-if="!isReferenceSource" variant="primary" :loading="submitting" @click="handleSubmit">登 记</BzButton>
    </template>
  </el-dialog>
</template>

<style scoped>
.tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
  width: 100%;
}
</style>
