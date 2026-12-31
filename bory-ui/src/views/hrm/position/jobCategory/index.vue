<script setup lang="ts" name="JobCategory">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * HRM 职务类别管理
 *
 * - categoryCode 修改时由服务端沿用原值（编辑态只读）
 * - 删除为逻辑删除，被职务或岗位引用时由后端拒绝
 */
import { ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import type { JobCategory, JobCategoryQuery, JobCategorySaveDTO } from '@/types/api/hrm'
import {
  addJobCategory,
  delJobCategory,
  listJobCategory,
  updateJobCategory
} from '@/api/hrm/position/jobCategory'

const { proxy } = getCurrentInstance() as any

const list = ref<JobCategory[]>([])
const loading = ref(false)
const total = ref(0)
const queryRef = ref<FormInstance>()
const query = reactive<JobCategoryQuery>({
  pageNum: 1,
  pageSize: 10,
  categoryCode: undefined,
  categoryName: undefined,
  status: undefined
})

function getList() {
  loading.value = true
  listJobCategory(query)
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
  categoryCode: '',
  categoryName: '',
  sortOrder: 1 as number | null,
  status: 'ACTIVE',
  remark: ''
})

const rules: FormRules = {
  categoryCode: [
    { required: true, message: '职务类别编码不能为空', trigger: 'blur' },
    { max: 32, message: '职务类别编码长度不能超过32个字符', trigger: 'blur' }
  ],
  categoryName: [
    { required: true, message: '职务类别名称不能为空', trigger: 'blur' },
    { max: 100, message: '职务类别名称长度不能超过100个字符', trigger: 'blur' }
  ],
  remark: [{ max: 500, message: '备注长度不能超过500个字符', trigger: 'blur' }]
}

const dialogTitle = computed(() => (dialogMode.value === 'create' ? '新增职务类别' : '编辑职务类别'))

function resetForm() {
  form.id = undefined
  form.categoryCode = ''
  form.categoryName = ''
  form.sortOrder = 1
  form.status = 'ACTIVE'
  form.remark = ''
  proxy.resetForm('formRef')
}

function openCreate() {
  dialogMode.value = 'create'
  resetForm()
  dialogVisible.value = true
}

function openEdit(row: JobCategory) {
  dialogMode.value = 'edit'
  resetForm()
  form.id = row.id
  form.categoryCode = row.categoryCode
  form.categoryName = row.categoryName
  form.sortOrder = row.sortOrder ?? 0
  form.status = row.status
  form.remark = row.remark || ''
  dialogVisible.value = true
}

function submitForm() {
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    submitting.value = true
    const payload: JobCategorySaveDTO = {
      id: form.id,
      categoryCode: form.categoryCode.trim(),
      categoryName: form.categoryName.trim(),
      sortOrder: form.sortOrder,
      status: form.status,
      remark: form.remark.trim() || null
    }
    const action = dialogMode.value === 'create' ? addJobCategory(payload) : updateJobCategory(payload)
    action
      .then(() => {
        proxy.$modal.msgSuccess(dialogMode.value === 'create' ? '职务类别已新增' : '职务类别已更新')
        dialogVisible.value = false
        getList()
      })
      .finally(() => {
        submitting.value = false
      })
  })
}

function handleDelete(row: JobCategory) {
  ElMessageBox.confirm(`确认删除职务类别「${row.categoryName}」？删除后不可恢复。`, '删除职务类别', {
    type: 'warning',
    confirmButtonText: '确定',
    cancelButtonText: '取消'
  })
    .then(() => delJobCategory(row.id))
    .then(() => {
      proxy.$modal.msgSuccess('职务类别已删除')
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
        <el-form-item label="类别编码" prop="categoryCode">
          <el-input v-model="query.categoryCode" placeholder="类别编码" clearable style="width: 160px" @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="类别名称" prop="categoryName">
          <el-input v-model="query.categoryName" placeholder="类别名称" clearable style="width: 160px" @keyup.enter="handleQuery" />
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
          <el-button type="primary" plain icon="Plus" v-hasPermi="['hrm:job-category:add']" @click="openCreate">新增</el-button>
        </el-col>
      </el-row>

      <el-table v-loading="loading" :data="list" border size="small">
        <el-table-column prop="categoryCode" label="类别编码" min-width="120" show-overflow-tooltip />
        <el-table-column prop="categoryName" label="类别名称" min-width="140" show-overflow-tooltip />
        <el-table-column prop="sortOrder" label="显示顺序" width="90" align="center" />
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
            <el-button link type="primary" icon="Edit" v-hasPermi="['hrm:job-category:edit']" @click="openEdit(row)">修改</el-button>
            <el-button link type="danger" icon="Delete" v-hasPermi="['hrm:job-category:remove']" @click="handleDelete(row)">删除</el-button>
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

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="520px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="类别编码" prop="categoryCode">
          <!-- 修改时服务端沿用原值（JobCategoryServiceImpl.update 强制写回 categoryCode） -->
          <el-input v-model="form.categoryCode" placeholder="请输入职务类别编码" maxlength="32" :disabled="dialogMode === 'edit'" />
        </el-form-item>
        <el-form-item label="类别名称" prop="categoryName">
          <el-input v-model="form.categoryName" placeholder="请输入职务类别名称" maxlength="100" />
        </el-form-item>
        <el-form-item label="显示顺序">
          <el-input-number v-model="form.sortOrder" controls-position="right" :min="0" style="width: 100%" />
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
