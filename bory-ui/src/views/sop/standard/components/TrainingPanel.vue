<script setup lang="ts" name="SopTrainingPanel">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * 培训记录（标准页页内 tab；菜单未注册，见交付报告菜单项建议）
 * 登记归口 sop:standard:edit、查询归口 sop:standard:list；
 * recordedBy/recordedTime 与 sopContentHash 由服务端注入，前端不传；培训结果与签收互不写。
 */
import type { SopStandardRow, SopTrainingRecord } from '@/api/sop/types'
import { addTraining, listTraining } from '@/api/sop/training'
import { listStandard } from '@/api/sop/standard'

const props = defineProps<{ userOptions: Array<Record<string, any>> }>()

const { proxy } = getCurrentInstance() as any
const { sop_training_type, sop_train_source, sop_training_result } = useDict('sop_training_type', 'sop_train_source', 'sop_training_result')

function userName(id?: string) {
  if (!id) return '-'
  const hit = props.userOptions.find((u: Record<string, any>) => String(u.userId) === String(id))
  return hit ? hit.cnName || hit.userName : id
}

const loading = ref(false)
const rows = ref<SopTrainingRecord[]>([])
const total = ref(0)
const query = reactive<Record<string, any>>({ pageNum: 1, pageSize: 10, employeeId: undefined, sopVersionId: undefined, trainingType: undefined, trainingResult: undefined })

function load() {
  loading.value = true
  listTraining({ ...query })
    .then((res) => {
      rows.value = res.rows || []
      total.value = res.total || 0
    })
    .finally(() => (loading.value = false))
}
load()

function resetQuery() {
  Object.assign(query, { pageNum: 1, employeeId: undefined, sopVersionId: undefined, trainingType: undefined, trainingResult: undefined })
  load()
}

// ===== 登记 =====
const formVisible = ref(false)
const submitting = ref(false)
const formRef = ref()
const form = reactive<SopTrainingRecord>({
  employeeId: undefined,
  sopVersionId: undefined,
  trainRound: 1,
  trainSource: 'INTERNAL',
  trainerId: undefined,
  trainingType: 'INITIAL',
  trainingTime: undefined,
  validUntil: undefined,
  assessmentScore: undefined,
  trainingResult: 'PASS',
  conclusion: undefined,
  evidenceType: undefined,
  evidenceRef: undefined,
})
const rules = {
  employeeId: [{ required: true, message: '受训员工必填', trigger: 'change' }],
  sopVersionId: [{ required: true, message: 'SOP 版本必填', trigger: 'change' }],
  trainingType: [{ required: true, message: '培训类型必填', trigger: 'change' }],
}

/** 版本候选：从标准档案取（受 sop:standard:list 权限约束） */
const versionOptions = ref<Array<{ value: string; label: string }>>([])
function loadVersions() {
  if (versionOptions.value.length) return
  listStandard({ pageNum: 1, pageSize: 200, status: 'ACTIVE' }).then((res) => {
    const opts: Array<{ value: string; label: string }> = []
    ;(res.rows || []).forEach((r: SopStandardRow) => {
      if (r.currentEffectiveVersionId) {
        opts.push({ value: r.currentEffectiveVersionId, label: `${r.sopCode} ${r.currentVersionNo || ''}（生效中）` })
      }
      if (r.draftVersionId) {
        opts.push({ value: r.draftVersionId, label: `${r.sopCode} 草稿版本` })
      }
    })
    versionOptions.value = opts
  })
}

function openAdd() {
  Object.assign(form, {
    employeeId: undefined,
    sopVersionId: undefined,
    trainRound: 1,
    trainSource: 'INTERNAL',
    trainerId: undefined,
    trainingType: 'INITIAL',
    trainingTime: undefined,
    validUntil: undefined,
    assessmentScore: undefined,
    trainingResult: 'PASS',
    conclusion: undefined,
    evidenceType: undefined,
    evidenceRef: undefined,
  })
  loadVersions()
  formVisible.value = true
  nextTick(() => formRef.value?.clearValidate())
}

async function submitForm() {
  const valid = await formRef.value.validate().then(() => true).catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    await addTraining({ ...form })
    proxy?.$modal.msgSuccess('培训记录已登记（登记人/时间由服务端注入）')
    formVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div>
    <el-form :model="query" inline>
      <el-form-item label="员工">
        <el-select v-model="query.employeeId" clearable filterable placeholder="全部" style="width: 180px">
          <el-option v-for="u in props.userOptions" :key="String(u.userId)" :label="u.cnName || u.userName" :value="String(u.userId)" />
        </el-select>
      </el-form-item>
      <el-form-item label="培训类型">
        <el-select v-model="query.trainingType" clearable placeholder="全部" style="width: 140px">
          <el-option v-for="d in sop_training_type" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="结果">
        <el-select v-model="query.trainingResult" clearable placeholder="全部" style="width: 110px">
          <el-option v-for="d in sop_training_result" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="load">查询</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
        <el-button v-hasPermi="['sop:standard:edit']" type="success" plain icon="Plus" @click="openAdd">登记培训</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border size="small">
      <el-table-column label="记录编号" prop="trainingRecordCode" width="150" show-overflow-tooltip />
      <el-table-column label="员工" width="110" align="center">
        <template #default="scope">{{ userName(scope.row.employeeId) }}</template>
      </el-table-column>
      <el-table-column label="SOP版本" prop="sopVersionId" width="150" show-overflow-tooltip />
      <el-table-column label="轮次" prop="trainRound" width="60" align="center" />
      <el-table-column label="类型" width="100" align="center">
        <template #default="scope"><dict-tag :options="sop_training_type" :value="scope.row.trainingType" /></template>
      </el-table-column>
      <el-table-column label="来源" width="80" align="center">
        <template #default="scope"><dict-tag :options="sop_train_source" :value="scope.row.trainSource" /></template>
      </el-table-column>
      <el-table-column label="培训时间" prop="trainingTime" width="150" align="center" />
      <el-table-column label="有效期止" prop="validUntil" width="150" align="center">
        <template #default="scope">{{ scope.row.validUntil || '-' }}</template>
      </el-table-column>
      <el-table-column label="考核分" prop="assessmentScore" width="70" align="center" />
      <el-table-column label="结果" width="80" align="center">
        <template #default="scope"><dict-tag :options="sop_training_result" :value="scope.row.trainingResult" /></template>
      </el-table-column>
      <el-table-column label="内容哈希" prop="sopContentHash" min-width="120" show-overflow-tooltip>
        <template #default="scope">{{ scope.row.sopContentHash || '-' }}</template>
      </el-table-column>
      <el-table-column label="登记人" width="100" align="center">
        <template #default="scope">{{ userName(scope.row.recordedBy) }}</template>
      </el-table-column>
    </el-table>
    <pagination v-show="total > 0" v-model:page="query.pageNum" v-model:limit="query.pageSize" :total="total" @pagination="load" />

    <el-dialog v-model="formVisible" title="登记培训记录" width="640px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="受训员工" prop="employeeId">
              <el-select v-model="form.employeeId" filterable placeholder="必选" style="width: 100%">
                <el-option v-for="u in props.userOptions" :key="String(u.userId)" :label="u.cnName || u.userName" :value="String(u.userId)" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="SOP 版本" prop="sopVersionId">
              <el-select v-model="form.sopVersionId" filterable placeholder="必选（默认列出生效/草稿版本）" style="width: 100%">
                <el-option v-for="o in versionOptions" :key="o.value" :label="o.label" :value="o.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="培训类型" prop="trainingType">
              <el-select v-model="form.trainingType" style="width: 100%">
                <el-option v-for="d in sop_training_type" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="培训轮次">
              <el-input-number v-model="form.trainRound" :min="1" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="来源">
              <el-select v-model="form.trainSource" style="width: 100%">
                <el-option v-for="d in sop_train_source" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="培训人">
              <el-select v-model="form.trainerId" filterable clearable placeholder="可选；字符串ID" style="width: 100%">
                <el-option v-for="u in props.userOptions" :key="String(u.userId)" :label="u.cnName || u.userName" :value="String(u.userId)" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="培训时间">
              <el-date-picker v-model="form.trainingTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="有效期止">
              <el-date-picker v-model="form.validUntil" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="考核得分">
              <el-input-number v-model="form.assessmentScore" :min="0" :max="100" :precision="1" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="结果">
              <el-select v-model="form.trainingResult" style="width: 100%">
                <el-option v-for="d in sop_training_result" :key="d.value" :label="d.label" :value="d.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="结论/证据">
              <el-input v-model="form.conclusion" placeholder="结论" style="margin-bottom: 6px" />
              <el-input v-model="form.evidenceType" placeholder="证据类型（可选）" style="margin-bottom: 6px" />
              <el-input v-model="form.evidenceRef" placeholder="证据引用（可选，与签收互不写）" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <BzButton @click="formVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="submitting" @click="submitForm">登记</BzButton>
      </template>
    </el-dialog>
  </div>
</template>
