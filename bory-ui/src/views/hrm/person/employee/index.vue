<script setup lang="ts" name="HrmEmployee">
/**
 * HRM 员工管理（列表 + 新增/编辑 + 详情跳转）
 *
 * - 人员类别创建后冻结（编辑态只读）；code 由服务端按类别生成全局唯一工号
 * - 列表仅展示主档摘要列；新增/编辑使用 EmployeeFormDrawer 单页整单维护主档 + 扩展信息 + 照片
 * - 扩展信息随详情一起返回并展示在详情顶部；证件/银行账号仅展示掩码
 * - 用户冻结规则：HRM 人员无账号，本页不存在任何账号列/账号输入
 * - 详情跳转 employee/detail.vue（隐藏路由 /hrm/employee-detail?id=）
 */
import { ElMessageBox } from 'element-plus'
import type { FormInstance } from 'element-plus'
import type { EmployeeQuery, EmployeeVo } from '@/types/api/hrm'
import { delEmployee, listEmployee } from '@/api/hrm/person/employee'
import EmployeeFormDrawer from '@/views/hrm/common/components/EmployeeFormDrawer.vue'

const { proxy } = getCurrentInstance() as any
const router = useRouter()

const PERSON_CATEGORIES = [
  { value: 'EMPLOYEE', label: '正式工' },
  { value: 'LABOR', label: '劳务工' },
  { value: 'CONTRACT', label: '合约工' },
  { value: 'MOM', label: '宝妈' }
]
const GENDERS = [
  { value: 'MALE', label: '男' },
  { value: 'FEMALE', label: '女' },
  { value: 'OTHER', label: '其他' }
]

const personCategoryLabel = (v?: string) => PERSON_CATEGORIES.find((c) => c.value === v)?.label || v || '-'
const genderLabel = (v?: string | null) => GENDERS.find((g) => g.value === v)?.label || v || '-'

const list = ref<EmployeeVo[]>([])
const loading = ref(false)
const total = ref(0)
const queryRef = ref<FormInstance>()
const query = reactive<EmployeeQuery>({
  pageNum: 1,
  pageSize: 10,
  code: undefined,
  employeeName: undefined,
  personCategory: undefined,
  employeeStatus: undefined
})

function getList() {
  loading.value = true
  listEmployee(query)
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

function goDetail(row: EmployeeVo) {
  router.push({ path: '/hrm/employee-detail', query: { id: row.id } })
}

/* ==================== 新增 / 编辑（完整表单抽屉） ==================== */

const formDrawerRef = ref<InstanceType<typeof EmployeeFormDrawer>>()

function openCreate() {
  formDrawerRef.value?.openCreate()
}

function openEdit(row: EmployeeVo) {
  formDrawerRef.value?.openEdit(row.id)
}

function handleDelete(row: EmployeeVo) {
  ElMessageBox.confirm(`确认删除员工「${row.employeeName}」？存在在职用工关系时后端将拒绝删除。`, '删除员工', {
    type: 'warning',
    confirmButtonText: '确定',
    cancelButtonText: '取消'
  })
    .then(() => delEmployee(row.id))
    .then(() => {
      proxy.$modal.msgSuccess('员工已删除')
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
        <el-form-item label="工号" prop="code">
          <el-input v-model="query.code" placeholder="工号" clearable style="width: 140px" @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="姓名" prop="employeeName">
          <el-input v-model="query.employeeName" placeholder="姓名" clearable style="width: 140px" @keyup.enter="handleQuery" />
        </el-form-item>
        <el-form-item label="人员类别" prop="personCategory">
          <el-select v-model="query.personCategory" placeholder="全部" clearable style="width: 130px">
            <el-option v-for="c in PERSON_CATEGORIES" :key="c.value" :label="c.label" :value="c.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态" prop="employeeStatus">
          <el-select v-model="query.employeeStatus" placeholder="全部" clearable style="width: 120px">
            <el-option label="在职" value="ACTIVE" />
            <el-option label="离职" value="INACTIVE" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
          <el-button icon="Refresh" @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>

      <el-row :gutter="10" class="mb8">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Plus" v-hasPermi="['hrm:employee:add']" @click="openCreate">新增</el-button>
        </el-col>
      </el-row>

      <el-table v-loading="loading" :data="list" border size="small">
        <el-table-column prop="code" label="工号" width="120" />
        <el-table-column prop="employeeName" label="姓名" min-width="110" show-overflow-tooltip />
        <el-table-column label="人员类别" width="100" align="center">
          <template #default="{ row }">{{ personCategoryLabel(row.personCategory) }}</template>
        </el-table-column>
        <el-table-column label="性别" width="70" align="center">
          <template #default="{ row }">{{ genderLabel(row.gender) }}</template>
        </el-table-column>
        <el-table-column prop="mobile" label="手机号" width="130" show-overflow-tooltip />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.employeeStatus === 'ACTIVE' ? 'success' : 'info'">
              {{ row.employeeStatus === 'ACTIVE' ? '在职' : '离职' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" icon="View" @click="goDetail(row)">详情</el-button>
            <el-button link type="primary" icon="Edit" v-hasPermi="['hrm:employee:edit']" @click="openEdit(row)">修改</el-button>
            <el-button link type="danger" icon="Delete" v-hasPermi="['hrm:employee:remove']" @click="handleDelete(row)">删除</el-button>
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

    <EmployeeFormDrawer ref="formDrawerRef" @saved="getList" />
  </div>
</template>

<style scoped>
.hrm-pagination {
  margin-top: 14px;
  justify-content: flex-end;
}
</style>
