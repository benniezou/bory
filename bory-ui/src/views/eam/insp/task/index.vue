<script setup name="GadInspTask" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { listInspTasks, refreshInspOverdue } from '@/api/eam/insp'
import {
  DOMAIN_OPTIONS,
  INSP_TASK_STATUS_OPTIONS,
  OBJECT_TYPE_OPTIONS,
  USAGE_OPTIONS,
  optionLabel,
  optionTagType,
  type InspRow
} from '@/types/eam/insp'
import { checkPermi } from '@/utils/permission'
import GadRefInput from '@/components/gad/common/GadRefInput.vue'
import InspTaskExecPanel from '../components/InspTaskExecPanel.vue'
import { notifyError } from '../shared'

const PERM = {
  list: 'eam:insp:task:list',
  query: 'eam:insp:task:query',
  execute: 'eam:insp:task:execute'
} as const

const loading = ref(false)
const rows = ref<InspRow[]>([])
const total = ref(0)
const query = reactive<Record<string, any>>({
  pageNum: 1,
  pageSize: 10,
  businessDomain: '',
  itemUsage: '',
  taskStatus: '',
  objectType: '',
  objectId: '',
  assigneeId: '',
  isOverdue: '',
  keyword: '',
  startDate: '',
  endDate: ''
})

const overdueOptions = [
  { label: '否', value: 0 },
  { label: '是', value: 1 }
]

function can(code: string): boolean {
  return checkPermi([code])
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await listInspTasks(query)
    rows.value = page.rows
    total.value = page.total
  } catch (error) {
    rows.value = []
    total.value = 0
    notifyError(error)
  } finally {
    loading.value = false
  }
}

function search(): void {
  query.pageNum = 1
  void load()
}

function resetQuery(): void {
  Object.assign(query, {
    pageNum: 1,
    businessDomain: '',
    itemUsage: '',
    taskStatus: '',
    objectType: '',
    objectId: '',
    assigneeId: '',
    isOverdue: '',
    keyword: '',
    startDate: '',
    endDate: ''
  })
  void load()
}

async function refreshOverdue(): Promise<void> {
  try {
    const count = await refreshInspOverdue()
    ElMessage.success(`已刷新逾期任务：${String(count ?? 0)} 条`)
    await load()
  } catch (error) {
    notifyError(error)
  }
}

// ---------------------------------------------------------------- 任务详情与执行
const detailVisible = ref(false)
const currentTaskId = ref<string | number | null>(null)

function openDetail(row: InspRow): void {
  currentTaskId.value = row.id
  detailVisible.value = true
}

function onPanelChanged(): void {
  void load()
}

function onDialogClosed(): void {
  currentTaskId.value = null
  void load()
}

onMounted(load)
</script>

<template>
  <div class="app-container insp-task-page">
    <el-form :inline="true" class="query-form" @submit.prevent>
      <el-form-item label="业务域">
        <el-select v-model="query.businessDomain" clearable placeholder="全部" class="w-120">
          <el-option v-for="o in DOMAIN_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="用途">
        <el-select v-model="query.itemUsage" clearable placeholder="全部" class="w-120">
          <el-option v-for="o in USAGE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.taskStatus" clearable placeholder="全部" class="w-120">
          <el-option v-for="o in INSP_TASK_STATUS_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="对象类型">
        <el-select v-model="query.objectType" clearable placeholder="全部" class="w-110">
          <el-option v-for="o in OBJECT_TYPE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="对象ID">
        <el-input v-model="query.objectId" clearable class="w-150" />
      </el-form-item>
      <el-form-item label="执行人">
        <GadRefInput v-model="query.assigneeId" kind="user" placeholder="选择执行人" class="w-180" />
      </el-form-item>
      <el-form-item label="逾期">
        <el-select v-model="query.isOverdue" clearable placeholder="全部" class="w-100">
          <el-option v-for="o in overdueOptions" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="计划日期">
        <el-date-picker
          v-model="query.startDate"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="开始日期"
          class="w-140"
        />
        <span class="range-sep">-</span>
        <el-date-picker
          v-model="query.endDate"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="结束日期"
          class="w-140"
        />
      </el-form-item>
      <el-form-item label="关键字">
        <el-input
          v-model="query.keyword"
          clearable
          placeholder="任务编号/对象"
          class="w-160"
          @keyup.enter="search"
        />
      </el-form-item>
      <el-form-item>
        <BzButton variant="primary" @click="search">查询</BzButton>
        <BzButton @click="resetQuery">重置</BzButton>
        <el-button v-if="can(PERM.list)" plain @click="refreshOverdue">刷新逾期</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="taskCode" label="任务编号" width="175">
        <template #default="{ row }">
          <span class="code-text">{{ row.taskCode || '-' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="巡检对象" min-width="180">
        <template #default="{ row }">
          <div>{{ row.objectNameSnapshot || '-' }}</div>
          <div class="sub-text">{{ row.objectCodeSnapshot || '-' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="对象类型" width="90">
        <template #default="{ row }">{{ optionLabel(OBJECT_TYPE_OPTIONS, row.objectType) }}</template>
      </el-table-column>
      <el-table-column label="业务域 / 用途" width="140">
        <template #default="{ row }">
          {{ optionLabel(DOMAIN_OPTIONS, row.businessDomain) }} / {{ optionLabel(USAGE_OPTIONS, row.itemUsage) }}
        </template>
      </el-table-column>
      <el-table-column prop="assigneeNameSnapshot" label="执行人" width="100">
        <template #default="{ row }">{{ row.assigneeNameSnapshot || '-' }}</template>
      </el-table-column>
      <el-table-column prop="departmentNameSnapshot" label="部门" width="120">
        <template #default="{ row }">{{ row.departmentNameSnapshot || '-' }}</template>
      </el-table-column>
      <el-table-column prop="scheduledDate" label="计划日期" width="110">
        <template #default="{ row }">{{ row.scheduledDate || '-' }}</template>
      </el-table-column>
      <el-table-column prop="scheduledAt" label="计划执行时间" width="160">
        <template #default="{ row }">{{ row.scheduledAt || '-' }}</template>
      </el-table-column>
      <el-table-column prop="dueAt" label="最晚完成时间" width="160">
        <template #default="{ row }">{{ row.dueAt || '-' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="95">
        <template #default="{ row }">
          <el-tag size="small" :type="optionTagType(INSP_TASK_STATUS_OPTIONS, row.taskStatus)">
            {{ optionLabel(INSP_TASK_STATUS_OPTIONS, row.taskStatus) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="逾期" width="105">
        <template #default="{ row }">
          <el-tag v-if="Number(row.isOverdue) === 1" size="small" type="danger">
            逾期{{ row.overdueMinutes ? ` ${row.overdueMinutes} 分钟` : '' }}
          </el-tag>
          <span v-else class="sub-text">否</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="110" fixed="right">
        <template #default="{ row }">
          <el-button
            v-if="can(PERM.query) || can(PERM.execute)"
            link
            type="primary"
            @click="openDetail(row)"
          >
            {{ ['PENDING', 'IN_PROGRESS'].includes(String(row.taskStatus)) && can(PERM.execute) ? '执行' : '查看' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      class="pager"
      v-model:current-page="query.pageNum"
      v-model:page-size="query.pageSize"
      :total="total"
      layout="total, sizes, prev, pager, next"
      @current-change="load"
      @size-change="search"
    />

    <el-drawer
      v-model="detailVisible"
      title="巡检任务"
      size="72%"
      destroy-on-close
      @closed="onDialogClosed"
    >
      <InspTaskExecPanel
        v-if="detailVisible && currentTaskId !== null"
        :task-id="currentTaskId"
        source="task"
        @changed="onPanelChanged"
      />
    </el-drawer>
  </div>
</template>

<style scoped lang="scss">
@use '@/assets/styles/tokens.scss' as t;

.insp-task-page {
  padding: 12px;
}

.query-form {
  margin-bottom: 4px;
}

.w-100 {
  width: 100px;
}

.w-110 {
  width: 110px;
}

.w-120 {
  width: 120px;
}

.w-140 {
  width: 140px;
}

.w-150 {
  width: 150px;
}

.w-160 {
  width: 160px;
}

.w-180 {
  width: 180px;
}

.range-sep {
  margin: 0 4px;
  color: t.$text-3;
}

.code-text {
  font-family: t.$font-mono;
  font-weight: 600;
  color: t.$code;
}

.sub-text {
  font-size: t.$font-xs;
  color: t.$text-3;
}

.pager {
  margin-top: 12px;
  justify-content: flex-end;
}
</style>
