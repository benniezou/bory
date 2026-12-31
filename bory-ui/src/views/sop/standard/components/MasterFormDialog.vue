<script setup lang="ts" name="SopMasterFormDialog">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * SOP 新建 / 编辑（FE-01-02 分区表单）
 *
 * 基线口径：
 * - SOP 编号由编码中心后端生成、前端只读（X08），新建页不出现可编辑编号输入框；
 * - 适用范围/资源范围只读展示 + 跳转 ESOP 规则管理（X04），SOP 页不写 MES 表；
 * - 工艺路线 / 路线版本控件一期禁用置灰（X05，42 张 routing 表已归档）；
 * - 主档状态与版本状态互不表达（X09），本表单不含版本状态字段；
 * - 新建成功即自动创建 V1.0 草稿版本（服务端行为），生效/失效时间在版本面板维护。
 * - 编辑需回传 version 乐观锁；他人并发在审/发布时后端拒绝，前端提示刷新重载。
 */
import type { SopCategory, SopMaster } from '@/api/sop/types'
import type { SopApplicabilityRow } from '@/api/sop/standard'
import { addStandard, listApplicabilityBySop, updateStandard } from '@/api/sop/standard'
import { buildCategoryTree } from '../../shared'

const props = defineProps<{
  modelValue: boolean
  /** 编辑目标主档；为空表示新增 */
  master?: SopMaster
  categories: SopCategory[]
  userOptions: Array<Record<string, any>>
  deptOptions: Array<Record<string, any>>
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', v: boolean): void
  (e: 'saved'): void
}>()

const { proxy } = getCurrentInstance() as any
const { sop_risk_level } = useDict('sop_risk_level')

const submitting = ref(false)
const formRef = ref()
const isEdit = computed(() => !!form.id)

const form = reactive<SopMaster>({
  id: undefined,
  version: undefined,
  sopCode: undefined,
  sopName: undefined,
  categoryId: undefined,
  ownerUserId: undefined,
  ownerDeptId: undefined,
  riskLevel: 'NORMAL',
  safetyFlag: 0,
  keyProcessFlag: 0,
  remark: undefined,
})

const categoryTree = computed(() => buildCategoryTree(props.categories))

const applicabilityRows = ref<SopApplicabilityRow[]>([])
const applicabilityLoading = ref(false)
const applicabilityFailed = ref(false)
const applicabilityEmptyTitle = computed(() => {
  if (applicabilityLoading.value) return '正在加载适用关系…'
  if (applicabilityFailed.value) return '适用关系加载失败（可能无查看权限），请到 ESOP 规则管理查看'
  return '暂无 ESOP 适用规则引用本 SOP'
})

async function loadApplicability(sopId?: string) {
  applicabilityRows.value = []
  applicabilityFailed.value = false
  if (!sopId) return
  applicabilityLoading.value = true
  try {
    const res = await listApplicabilityBySop(sopId)
    applicabilityRows.value = res.data || []
  } catch {
    applicabilityFailed.value = true
  } finally {
    applicabilityLoading.value = false
  }
}

const ruleStatusLabel: Record<string, string> = { DRAFT: '草稿', ACTIVE: '生效', INACTIVE: '停用', STALE: '失效(STALE)' }
function productText(row: SopApplicabilityRow) {
  return row.productMatchMode === 'EXACT' ? `产品#${row.productId ?? '—'}` : '不限'
}
function operationText(row: SopApplicabilityRow) {
  if (row.operationMatchMode !== 'EXACT') return '不限'
  return [row.operationSeq, row.operationName].filter((v) => v !== undefined && v !== null && v !== '').join(' ') || '—'
}
function resourceText(row: SopApplicabilityRow) {
  const parts: string[] = []
  if (row.equipmentTypeMatchMode === 'EXACT') parts.push('设备类型:' + (row.equipmentTypeCode || '—'))
  if (row.equipmentMatchMode === 'EXACT') parts.push('设备:' + (row.equipmentCode || '—'))
  if (row.moldTypeMatchMode === 'EXACT') parts.push('模具类型:' + (row.moldTypeCode || '—'))
  if (row.workstationMatchMode === 'EXACT') parts.push('工位:' + (row.workstationSiteId || '—'))
  return parts.length ? parts.join(' / ') : '不限'
}
function intervalText(row: SopApplicabilityRow) {
  if (!row.effectiveTime) return '未设置'
  return `${row.effectiveTime} ~ ${row.expireTime || '无预设结束'}`
}

const rules = {
  sopName: [{ required: true, message: 'SOP 名称不能为空', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择 SOP 分类', trigger: 'change' }],
  ownerUserId: [{ required: true, message: '责任人必填（问题单默认处理人依赖）', trigger: 'change' }],
  ownerDeptId: [{ required: true, message: '归口部门必填', trigger: 'change' }],
}

watch(
  () => props.modelValue,
  (visible: boolean) => {
    if (!visible) return
    Object.assign(form, {
      id: props.master?.id,
      version: props.master?.version,
      sopCode: props.master?.sopCode,
      sopName: props.master?.sopName,
      categoryId: props.master?.categoryId,
      ownerUserId: props.master?.ownerUserId,
      ownerDeptId: props.master?.ownerDeptId,
      riskLevel: props.master?.riskLevel || 'NORMAL',
      safetyFlag: props.master?.safetyFlag ?? 0,
      keyProcessFlag: props.master?.keyProcessFlag ?? 0,
      remark: props.master?.remark,
    })
    nextTick(() => formRef.value?.clearValidate())
    loadApplicability(props.master?.id ? String(props.master.id) : undefined)
  },
)

async function submitForm() {
  const valid = await formRef.value
    .validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    if (isEdit.value) {
      await updateStandard({ ...form })
      proxy?.$modal.msgSuccess('主档已更新')
    } else {
      await addStandard({ ...form })
      proxy?.$modal.msgSuccess('创建成功，已自动生成 V1.0 草稿版本')
    }
    emit('update:modelValue', false)
    emit('saved')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog
    :model-value="props.modelValue"
    :title="isEdit ? `编辑 SOP 主档（${form.sopCode || ''}）` : '新建 SOP'"
    width="720px"
    append-to-body
    @update:model-value="emit('update:modelValue', $event)"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
      <el-divider content-position="left">基础资料</el-divider>
      <el-form-item label="SOP 编号">
        <el-input :model-value="isEdit ? form.sopCode : '由编码中心自动生成（创建后不可改）'" disabled />
      </el-form-item>
      <el-form-item label="SOP 名称" prop="sopName">
        <el-input v-model="form.sopName" placeholder="请输入标准名称" maxlength="200" show-word-limit />
      </el-form-item>
      <el-form-item label="SOP 分类" prop="categoryId">
        <el-tree-select
          v-model="form.categoryId"
          :data="categoryTree"
          :props="{ label: 'label', children: 'children' }"
          node-key="id"
          check-strictly
          filterable
          placeholder="多级分类树选择（仅启用节点可选）"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="SOP 说明">
        <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="可选" maxlength="500" show-word-limit />
      </el-form-item>
      <el-form-item label="责任人" prop="ownerUserId">
        <el-select v-model="form.ownerUserId" filterable clearable placeholder="必选" style="width: 100%">
          <el-option
            v-for="item in props.userOptions"
            :key="String(item.userId)"
            :label="item.cnName || item.userName"
            :value="String(item.userId)"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="归口部门" prop="ownerDeptId">
        <el-select v-model="form.ownerDeptId" filterable clearable placeholder="必选" style="width: 100%">
          <el-option
            v-for="item in props.deptOptions"
            :key="String(item.deptId)"
            :label="item.deptName"
            :value="String(item.deptId)"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="风险等级" prop="riskLevel">
        <el-select v-model="form.riskLevel" style="width: 100%">
          <el-option v-for="item in sop_risk_level" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
        <div class="field-tip">审核策略三层解析（分类+风险 → 分类 → DEFAULT）的输入项</div>
      </el-form-item>

      <el-divider content-position="left">适用范围（只读，X04）</el-divider>
      <el-form-item label="产品 / 工序">
        <el-alert
          type="info"
          :closable="false"
          show-icon
          title="适用关系由 ESOP 规则管理（mes_esop_applicability，MES 域）维护；SOP 页只读展示、不跨域写入。"
        />
      </el-form-item>
      <el-form-item v-if="isEdit" label="适用关系">
        <div style="width: 100%">
          <el-table
            v-if="applicabilityRows.length"
            v-loading="applicabilityLoading"
            :data="applicabilityRows"
            size="small"
            border
            max-height="220"
          >
            <el-table-column label="规则编号 / 版本" min-width="150">
              <template #default="{ row }">
                <div>{{ row.applicabilityCode || '—' }}</div>
                <div class="field-tip">v{{ row.versionSeq ?? '—' }} · {{ row.ruleName || '未命名' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">{{ ruleStatusLabel[row.ruleStatus || ''] || row.ruleStatus || '—' }}</template>
            </el-table-column>
            <el-table-column label="条件（只读）" min-width="220">
              <template #default="{ row }">
                <div>产品：{{ productText(row) }}；工序：{{ operationText(row) }}</div>
                <div>资源：{{ resourceText(row) }}</div>
              </template>
            </el-table-column>
            <el-table-column label="生效区间" min-width="170">
              <template #default="{ row }">{{ intervalText(row) }}</template>
            </el-table-column>
          </el-table>
          <el-alert
            v-else
            :type="applicabilityFailed ? 'warning' : 'info'"
            :closable="false"
            show-icon
            :title="applicabilityEmptyTitle"
          />
        </div>
      </el-form-item>
      <el-form-item label="工艺路线">
        <el-input placeholder="一期禁用：路线维度待裁决（routing 表已归档，X05）" disabled />
      </el-form-item>
      <el-form-item label="路线版本">
        <el-input placeholder="一期禁用：G01 未拍板" disabled />
      </el-form-item>

      <el-divider content-position="left">资源范围（只读跳转）</el-divider>
      <el-form-item label="设备 / 模具 / 工位">
        <el-alert
          type="info"
          :closable="false"
          show-icon
          title="一期基线落 equipment_code / mold_type_code（具体设备/模具ID二期）；请在 ESOP 规则管理中维护。"
        />
      </el-form-item>

      <el-divider content-position="left">控制属性</el-divider>
      <el-form-item label="关键作业">
        <el-switch v-model="form.keyProcessFlag" :active-value="1" :inactive-value="0" active-text="是" inactive-text="否" />
      </el-form-item>
      <el-form-item label="安全类指导">
        <el-switch v-model="form.safetyFlag" :active-value="1" :inactive-value="0" active-text="是" inactive-text="否" />
        <div class="field-tip">“是否安全关键”独立列待 FE-G05 冻结；一期以本标记 + SAFETY 审核阶段表达</div>
      </el-form-item>
      <el-form-item label="必须确认">
        <el-radio-group model-value="pending" disabled>
          <el-radio value="pending">落点待冻结（FE-G05）</el-radio>
        </el-radio-group>
      </el-form-item>

      <el-divider content-position="left">版本属性</el-divider>
      <el-form-item label="版本说明">
        <el-alert
          type="warning"
          :closable="false"
          show-icon
          title="版本号由版本规则管理（uk(sop_id, version_seq)），不在主档编辑页修改；生效/失效时间在「版本管理」面板维护，受不变量 I2（区间不相交）约束。发布后不得通过编辑主档覆盖已发布内容。"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <BzButton @click="emit('update:modelValue', false)">取消</BzButton>
      <BzButton variant="primary" :loading="submitting" @click="submitForm">保存</BzButton>
    </template>
  </el-dialog>
</template>

<style scoped>
.field-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 18px;
}
</style>
