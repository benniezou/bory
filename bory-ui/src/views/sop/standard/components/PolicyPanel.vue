<script setup lang="ts" name="SopPolicyPanel">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * 审核策略配置（标准页页内 tab；菜单未注册，见交付报告菜单项建议）
 *
 * 基线口径（§6.3）：
 * - 三层解析：分类+风险精确 → 分类通配 → DEFAULT 默认策略；必须存在默认策略，否则新分类无法提交；
 * - DEFAULT 由种子预置且保留编码不可新建；
 * - 策略变更只影响后续提交——在审轮次消费提交时固化的 policy_snapshot；
 * - 阶段 stageCode 值域由策略配置（CONTENT/SAFETY/DEPT/QA…），不写死；
 * - 权限归口 sop:standard:list / query / edit（后端自裁）。
 */
import type { SopCategory, SopReviewPolicy, SopReviewPolicyStage } from '@/api/sop/types'
import { addPolicy, listPolicy, listPolicyStages, updatePolicy } from '@/api/sop/policy'

const props = defineProps<{ categories: SopCategory[]; userOptions: Array<Record<string, any>>; roleOptions: Array<Record<string, any>> }>()

const { proxy } = getCurrentInstance() as any
const { sop_policy_status, sop_risk_level, sop_review_stage_code } = useDict('sop_policy_status', 'sop_risk_level', 'sop_review_stage_code')

const loading = ref(false)
const rows = ref<SopReviewPolicy[]>([])
const total = ref(0)
const query = reactive({ pageNum: 1, pageSize: 10 })

function categoryName(id?: string) {
  if (!id) return '通配（全部分类）'
  return props.categories.find((c: SopCategory) => c.id === id)?.categoryName || id
}

function load() {
  loading.value = true
  listPolicy({ ...query })
    .then((res) => {
      rows.value = res.rows || []
      total.value = res.total || 0
    })
    .finally(() => (loading.value = false))
}
load()

// ===== 策略 + 阶段复合表单 =====
const editVisible = ref(false)
const submitting = ref(false)
const policy = reactive<SopReviewPolicy>({
  id: undefined,
  version: undefined,
  policyCode: undefined,
  policyName: undefined,
  categoryId: undefined,
  riskLevel: undefined,
  status: 'ENABLED',
  effectiveTime: undefined,
  remark: undefined,
})
const stages = ref<SopReviewPolicyStage[]>([])
const formRef = ref()
const rules = {
  policyCode: [{ required: true, message: '策略编码必填', trigger: 'blur' }],
  policyName: [{ required: true, message: '策略名称必填', trigger: 'blur' }],
}

function blankStage(): SopReviewPolicyStage {
  return {
    stageNo: stages.value.length + 1,
    stageCode: undefined,
    stageName: undefined,
    reviewerRole: undefined,
    reviewerUserId: undefined,
    mustAllPass: 1,
    allowSkip: 0,
  }
}

async function openEdit(row?: SopReviewPolicy) {
  Object.assign(policy, {
    id: row?.id,
    version: row?.version,
    policyCode: row?.policyCode,
    policyName: row?.policyName,
    categoryId: row?.categoryId,
    riskLevel: row?.riskLevel,
    status: row?.status || 'ENABLED',
    effectiveTime: row?.effectiveTime,
    remark: row?.remark,
  })
  stages.value = []
  editVisible.value = true
  nextTick(() => formRef.value?.clearValidate())
  if (row?.id) {
    const res = await listPolicyStages(row.id)
    stages.value = (res.data || []).map((s) => ({ ...s }))
  } else {
    stages.value = [blankStage()]
  }
}

function addStage() {
  stages.value.push(blankStage())
}
function removeStage(idx: number) {
  stages.value.splice(idx, 1)
  stages.value.forEach((s: SopReviewPolicyStage, i: number) => (s.stageNo = i + 1))
}

async function submitForm() {
  const valid = await formRef.value.validate().then(() => true).catch(() => false)
  if (!valid) return
  if (!stages.value.length) {
    proxy?.$modal.msgWarning('至少配置一个审核阶段')
    return
  }
  if (stages.value.some((s: SopReviewPolicyStage) => !s.stageCode)) {
    proxy?.$modal.msgWarning('每个阶段必须填写阶段码')
    return
  }
  submitting.value = true
  try {
    const data = { policy: { ...policy }, stages: stages.value.map((s: SopReviewPolicyStage, i: number) => ({ ...s, stageNo: i + 1 })) }
    if (policy.id) {
      await updatePolicy(data)
      proxy?.$modal.msgSuccess('策略已更新（仅影响后续提交，在审轮次消费冻结快照）')
    } else {
      await addPolicy(data)
      proxy?.$modal.msgSuccess('策略已新增')
    }
    editVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div>
    <el-row class="mb8">
      <el-col :span="12">
        <el-button v-hasPermi="['sop:standard:edit']" type="primary" plain icon="Plus" @click="openEdit()">新增策略</el-button>
        <el-tag type="warning" style="margin-left: 10px">DEFAULT 兜底策略由种子预置，保留编码不可新建</el-tag>
      </el-col>
    </el-row>

    <el-table v-loading="loading" :data="rows" border size="small">
      <el-table-column label="编码" prop="policyCode" width="140" />
      <el-table-column label="名称" prop="policyName" min-width="140" show-overflow-tooltip />
      <el-table-column label="适用分类" min-width="130">
        <template #default="scope">{{ categoryName(scope.row.categoryId) }}</template>
      </el-table-column>
      <el-table-column label="适用风险" width="100" align="center">
        <template #default="scope">
          <dict-tag v-if="scope.row.riskLevel" :options="sop_risk_level" :value="scope.row.riskLevel" />
          <span v-else>通配</span>
        </template>
      </el-table-column>
      <el-table-column label="阶段数" prop="stageCount" width="80" align="center" />
      <el-table-column label="状态" width="90" align="center">
        <template #default="scope"><dict-tag :options="sop_policy_status" :value="scope.row.status" /></template>
      </el-table-column>
      <el-table-column label="生效时间" prop="effectiveTime" width="160" align="center" />
      <el-table-column label="操作" width="100" align="center">
        <template #default="scope">
          <el-button v-hasPermi="['sop:standard:edit']" link type="primary" @click="openEdit(scope.row)">编辑</el-button>
        </template>
      </el-table-column>
    </el-table>
    <pagination v-show="total > 0" v-model:page="query.pageNum" v-model:limit="query.pageSize" :total="total" @pagination="load" />

    <el-dialog v-model="editVisible" :title="policy.id ? '编辑审核策略' : '新增审核策略'" width="860px" append-to-body>
      <el-form ref="formRef" :model="policy" :rules="rules" label-width="100px">
        <el-row :gutter="12">
          <el-col :span="12"><el-form-item label="策略编码" prop="policyCode"><el-input v-model="policy.policyCode" :disabled="policy.policyCode === 'DEFAULT'" maxlength="64" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="策略名称" prop="policyName"><el-input v-model="policy.policyName" maxlength="100" /></el-form-item></el-col>
          <el-col :span="12">
            <el-form-item label="适用分类">
              <el-select v-model="policy.categoryId" clearable filterable placeholder="留空=通配" style="width: 100%">
                <el-option v-for="c in props.categories" :key="c.id" :label="c.categoryName" :value="c.id!" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="适用风险">
              <el-select v-model="policy.riskLevel" clearable placeholder="留空=通配" style="width: 100%">
                <el-option v-for="d in sop_risk_level" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-select v-model="policy.status" style="width: 100%">
                <el-option v-for="d in sop_policy_status" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="生效时间">
              <el-date-picker v-model="policy.effectiveTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-divider content-position="left">审核阶段（stageCode 值域由策略配置，不写死）</el-divider>
        <el-table :data="stages" border size="small">
          <el-table-column label="#" type="index" width="40" align="center" />
          <el-table-column label="阶段码" width="140">
            <template #default="scope">
              <el-select v-model="scope.row.stageCode" filterable allow-create default-first-option placeholder="CONTENT/SAFETY/DEPT/QA…" style="width: 100%">
                <el-option v-for="d in sop_review_stage_code" :key="d.value" :label="d.value" :value="d.value" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="阶段名" min-width="120">
            <template #default="scope"><el-input v-model="scope.row.stageName" size="small" /></template>
          </el-table-column>
          <el-table-column label="审核角色" width="150">
            <template #default="scope">
              <el-select v-model="scope.row.reviewerRole" clearable filterable size="small" placeholder="按角色" style="width: 100%">
                <el-option v-for="r in props.roleOptions" :key="r.roleKey" :label="r.roleName" :value="r.roleKey" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="指定审核人" width="150">
            <template #default="scope">
              <el-select v-model="scope.row.reviewerUserId" clearable filterable size="small" placeholder="可选" style="width: 100%">
                <el-option v-for="u in props.userOptions" :key="String(u.userId)" :label="u.cnName || u.userName" :value="String(u.userId)" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="全过" width="70" align="center">
            <template #default="scope"><el-switch v-model="scope.row.mustAllPass" :active-value="1" :inactive-value="0" size="small" /></template>
          </el-table-column>
          <el-table-column label="可跳过" width="70" align="center">
            <template #default="scope"><el-switch v-model="scope.row.allowSkip" :active-value="1" :inactive-value="0" size="small" /></template>
          </el-table-column>
          <el-table-column label="操作" width="60" align="center">
            <template #default="scope"><el-button link type="danger" @click="removeStage(scope.$index)">移除</el-button></template>
          </el-table-column>
        </el-table>
        <el-button link type="primary" icon="Plus" style="margin-top: 6px" @click="addStage">添加阶段</el-button>
      </el-form>
      <template #footer>
        <BzButton @click="editVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="submitting" @click="submitForm">保存</BzButton>
      </template>
    </el-dialog>
  </div>
</template>
