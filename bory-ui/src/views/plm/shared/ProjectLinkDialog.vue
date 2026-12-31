<script setup lang="ts" name="ProjectLinkDialog">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * 项目关联通用弹窗（A04）
 *
 * mode:
 *  - link：补关联/改关联（projectId + changeReason 必填，approvalNo 可选；ON_HOLD 项目须带审批号）
 *  - unbind：解除关联（changeReason 必填）
 *  - inherit：QMS 从上游生产工单继承（仅 changeReason，不接受目标项目）
 * 无 pm:project:list 时降级为手工输入正整数项目ID，不把列表权限不足当成业务无权。
 */
import ProjectSelect from './ProjectSelect.vue'
import { checkPermi } from '@/utils/permission'

const props = withDefaults(
  defineProps<{
    modelValue: boolean
    mode?: 'link' | 'unbind' | 'inherit'
    bizName?: string
    bizNo?: string
    currentProjectId?: string
    submitting?: boolean
  }>(),
  {
    mode: 'link',
    bizName: '业务单据',
    bizNo: '',
    currentProjectId: undefined,
    submitting: false,
  },
)
const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'confirm', payload: { projectId?: string; changeReason: string; approvalNo?: string }): void
}>()

const canListProject = computed(() => checkPermi(['pm:project:list']))
const formRef = ref()
const form = reactive({
  projectId: undefined as string | undefined,
  changeReason: '',
  approvalNo: '',
})

const title = computed(() => {
  if (props.mode === 'unbind') return `解除${props.bizName}项目关联`
  if (props.mode === 'inherit') return `${props.bizName}从上游生产工单继承项目`
  return props.currentProjectId ? `改绑${props.bizName}项目` : `关联${props.bizName}到项目`
})

const rules = computed(() => ({
  projectId:
    props.mode === 'link'
      ? [
          { required: true, message: '请输入或选择目标项目', trigger: 'change' },
          {
            validator: (_r: any, value: string, callback: (e?: Error) => void) => {
              if (!value) return callback()
              if (!/^\d+$/.test(String(value)) || Number(value) <= 0) return callback(new Error('项目ID必须为正整数'))
              callback()
            },
            trigger: ['blur', 'change'],
          },
        ]
      : [],
  changeReason: [
    { required: true, message: '变更原因不能为空', trigger: 'blur' },
    { max: 500, message: '变更原因不能超过 500 字', trigger: 'blur' },
  ],
}))

const visible = computed({
  get: () => props.modelValue,
  set: (v: boolean) => emit('update:modelValue', v),
})

watch(
  () => props.modelValue,
  (open: boolean) => {
    if (!open) return
    form.projectId = undefined
    form.changeReason = ''
    form.approvalNo = ''
    nextTick(() => formRef.value?.clearValidate())
  },
)

function submit() {
  formRef.value
    ?.validate()
    .then(() => {
      emit('confirm', {
        projectId: props.mode === 'link' ? form.projectId : undefined,
        changeReason: form.changeReason.trim(),
        approvalNo: props.mode === 'link' && form.approvalNo.trim() ? form.approvalNo.trim() : undefined,
      })
    })
    .catch(() => {})
}
</script>

<template>
  <el-dialog v-model="visible" :title="title" width="560px" append-to-body>
    <el-alert
      v-if="mode === 'inherit'"
      type="info"
      :closable="false"
      show-icon
      class="mb10"
      title="继承来源固定为该检验任务的上游生产工单（productionOrderId），不接受手动指定目标项目；无上游项目、上游未关联项目或上游项目处于 ON_HOLD/CANCELLED/CLOSED 时由服务端拒绝，留痕来源记为系统自动（SYSTEM）。"
    />
    <el-alert
      v-if="mode === 'link' && currentProjectId"
      type="warning"
      :closable="false"
      show-icon
      class="mb10"
      title="当前已关联项目，本次为改绑：原归属历史保留在变更留痕中；目标项目处于 ON_HOLD/CANCELLED/CLOSED 时服务端拒绝改绑（例外审批单号仅适用于 ON_HOLD 项目的补关联）。"
    />
    <el-alert
      v-if="mode === 'link' && !currentProjectId"
      type="info"
      :closable="false"
      show-icon
      class="mb10"
      title="目标项目为 DRAFT/ACTIVE 可正常补关联；ON_HOLD 仅允许补关联且必须填写例外授权审批单号；CANCELLED/CLOSED 一律拒绝。"
    />
    <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
      <el-form-item :label="bizName">
        <el-input :model-value="bizNo || '-'" disabled />
      </el-form-item>
      <el-form-item v-if="currentProjectId && mode !== 'inherit'" label="当前项目">
        <el-input :model-value="String(currentProjectId)" disabled />
      </el-form-item>
      <el-form-item v-if="mode === 'link'" label="目标项目" prop="projectId">
        <template v-if="canListProject">
          <ProjectSelect v-model="form.projectId" placeholder="按项目编号/名称搜索" />
        </template>
        <template v-else>
          <el-input v-model="form.projectId" placeholder="请输入项目ID（正整数）" maxlength="20" />
          <div class="hint">当前账号缺少项目列表权限（pm:project:list），已降级为手工输入项目ID；不影响关联操作权限校验。</div>
        </template>
      </el-form-item>
      <el-form-item v-if="mode === 'link'" label="审批单号">
        <el-input
          v-model="form.approvalNo"
          :disabled="!!currentProjectId"
          placeholder="仅补关联 ON_HOLD 项目时必填"
          maxlength="64"
        />
        <div v-if="currentProjectId" class="hint">改绑场景不适用例外审批单号；ON_HOLD 项目改绑会被服务端拒绝。</div>
      </el-form-item>
      <el-form-item label="变更原因" prop="changeReason">
        <el-input
          v-model="form.changeReason"
          type="textarea"
          :rows="3"
          maxlength="500"
          show-word-limit
          placeholder="必填，写入项目关联变更留痕"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <BzButton @click="visible = false">取消</BzButton>
      <BzButton variant="primary" :loading="submitting" @click="submit">确定</BzButton>
    </template>
  </el-dialog>
</template>

<style scoped>
.mb10 {
  margin-bottom: 10px;
}
.hint {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.4;
  color: var(--el-text-color-secondary);
}
</style>
