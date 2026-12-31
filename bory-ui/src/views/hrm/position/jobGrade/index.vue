<script setup lang="ts" name="JobGrade">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * HRM 职等管理
 *
 * - gradeCode 修改时由服务端沿用原值（编辑态只读）
 * - 删除为逻辑删除，被岗位引用时由后端拒绝
 */
import { ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import type { JobGrade, JobGradeQuery, JobGradeSaveDTO } from '@/types/api/hrm'
import { addJobGrade, delJobGrade, listJobGrade, updateJobGrade } from '@/api/hrm/position/jobGrade'

const { proxy } = getCurrentInstance() as any

const list = ref<JobGrade[]>([])
const loading = ref(false)
const total = ref(0)
const queryRef = ref<FormInstance>()
const query = reactive<JobGradeQuery>({
  pageNum: 1,
  pageSize: 10,
  gradeCode: undefined,
  gradeName: undefined,
  status: undefined
})

function getList() {
  loading.value = true
  listJobGrade(query)
    .then((res) => {
      list.value = res.rows || []
      total.value = res.total || 0
    })
    .finally(() => {
      loading.value = false
    })
}

function handleQuery() {
  query.pageNum = 1
  getList()
}

function resetQuery() {
  proxy.resetForm('queryRef')
  handleQuery()
}

/* ==================== 新增 / 编辑 ==================== */

const dialogVisible = ref(false)
const dialogMode = ref<'create' | 'edit'>('create')
const submitting = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({
  id: undefined as string | undefined,
  gradeCode: '',
  gradeName: '',
  gradeRank: 1 as number | null,
  status: 'ACTIVE',
  remark: ''
})

const rules: FormRules = {
  gradeCode: [
    { required: true, message: '职等编码不能为空', trigger: 'blur' },
    { max: 32, message: '职等编码长度不能超过32个字符', trigger: 'blur' }
  ],
  gradeName: [
    { required: true, message: '职等名称不能为空', trigger: 'blur' },
    { max: 100, message: '职等名称长度不能超过100个字符', trigger: 'blur' }
  ],
  remark: [{ max: 500, message: '备注长度不能超过500个字符', trigger: 'blur' }]
}

const dialogTitle = computed(() => (dialogMode.value === 'create' ? '新增职等' : '编辑职等'))

function resetForm() {
  form.id = undefined
  form.gradeCode = ''
  form.gradeName = ''
  form.gradeRank = 1
  form.status = 'ACTIVE'
  form.remark = ''
  proxy.resetForm('formRef')
}

function openCreate() {
  dialogMode.value = 'create'
  resetForm()
  dialogVisible.value = true
}

function openEdit(row: JobGrade) {
  dialogMode.value = 'edit'
  resetForm()
  form.id = row.id
  form.gradeCode = row.gradeCode
  form.gradeName = row.gradeName
  form.gradeRank = row.gradeRank ?? 0
  form.status = row.status
  form.remark = row.remark || ''
  dialogVisible.value = true
}

function submitForm() {
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    submitting.value = true
    const payload: JobGradeSaveDTO = {
      id: form.id,
      gradeCode: form.gradeCode.trim(),
      gradeName: form.gradeName.trim(),
      gradeRank: form.gradeRank,
      status: form.status,
      remark: form.remark.trim() || null
    }
    const action = dialogMode.value === 'create' ? addJobGrade(payload) : updateJobGrade(payload)
    action
      .then(() => {
        proxy.$modal.msgSuccess(dialogMode.value === 'create' ? '职等已新增' : '职等已更新')
        dialogVisible.value = false
        getList()
      })
      .finally(() => {
        submitting.value = false
      })
  })
}

function handleDelete(row: JobGrade) {
  ElMessageBox.confirm(`确认删除职等「${row.gradeName}」？删除后不可恢复。`, '删除职等', {
    type: 'warning',
    confirmButtonText: '确定',
    cancelButtonText: '取消'
  })
    .then(() => delJobGrade(row.id))
    .then(() => {
      proxy.$modal.msgSuccess('职等已删除')
      getList()
    })
    .catch(() => {})
}

onMounted(getList)
</script>

<template>
  <div class="app-container">
    <el-card shadow="never">
      <el-form ref="queryRef" :model="query" :inline="true">
        <el-form-item label="职等编码" prop="gradeCode">
          <el-input v-model="query.gradeCode" placeholder="职等编码" clearable style="width: 160px" @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="职等名称" prop="gradeName">
          <el-input v-model="query.gradeName" placeholder="职等名称" clearable style="width: 160px" @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 120px">
            <el-option label="启用" value="ACTIVE" />
            <el-option label="停用" value="INACTIVE" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
          <el-button icon="Refresh" @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>

      <el-row :gutter="10" class="mb8">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Plus" v-hasPermi="['hrm:job-grade:add']" @click="openCreate">新增</el-button>
        </el-col>
      </el-row>

      <el-table v-loading="loading" :data="list" border size="small">
        <el-table-column prop="gradeCode" label="职等编码" min-width="120" show-overflow-tooltip />
        <el-table-column prop="gradeName" label="职等名称" min-width="140" show-overflow-tooltip />
        <el-table-column prop="gradeRank" label="职等排序" width="90" align="center" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status === 'ACTIVE' ? 'success' : 'info'">
              {{ row.status === 'ACTIVE' ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
        <el-table-column label="操作" width="140" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" icon="Edit" v-hasPermi="['hrm:job-grade:edit']" @click="openEdit(row)">修改</el-button>
            <el-button link type="danger" icon="Delete" v-hasPermi="['hrm:job-grade:remove']" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-show="total > 0"
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        class="hrm-pagination"
        @size-change="handleQuery"
        @current-change="getList"
      />
    </el-card>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="500px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="职等编码" prop="gradeCode">
          <!-- 修改时服务端沿用原值（JobGradeServiceImpl.update 强制写回 gradeCode） -->
          <el-input v-model="form.gradeCode" placeholder="请输入职等编码" maxlength="32" :disabled="dialogMode === 'edit'" />
        </el-form-item>
        <el-form-item label="职等名称" prop="gradeName">
          <el-input v-model="form.gradeName" placeholder="请输入职等名称" maxlength="100" />
        </el-form-item>
        <el-form-item label="职等排序">
          <el-input-number v-model="form.gradeRank" controls-position="right" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option label="启用" value="ACTIVE" />
            <el-option label="停用" value="INACTIVE" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="备注" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton variant="primary" :loading="submitting" @click="submitForm">确 定</BzButton>
        <BzButton @click="dialogVisible = false">取 消</BzButton>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.hrm-pagination {
  margin-top: 14px;
  justify-content: flex-end;
}
</style>
