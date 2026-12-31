<script setup name="GadInspRecord" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { onMounted, reactive, ref } from 'vue'
import { listInspRecords } from '@/api/eam/insp'
import {
  FORM_STYLE_OPTIONS,
  OBJECT_TYPE_OPTIONS,
  RECORD_RESULT_OPTIONS,
  optionLabel,
  optionTagType,
  type InspRow
} from '@/types/eam/insp'
import { checkPermi } from '@/utils/permission'
import GadRefInput from '@/components/gad/common/GadRefInput.vue'
import InspRemoteSelect from '../components/InspRemoteSelect.vue'
import InspTaskExecPanel from '../components/InspTaskExecPanel.vue'
import { notifyError } from '../shared'

const PERM = {
  list: 'eam:insp:record:list',
  query: 'eam:insp:record:query'
} as const

const loading = ref(false)
const rows = ref<InspRow[]>([])
const total = ref(0)
const query = reactive<Record<string, any>>({
  pageNum: 1,
  pageSize: 10,
  taskCode: '',
  keyword: '',
  objectType: '',
  objectId: '',
  planId: '',
  templateId: '',
  assigneeId: '',
  result: '',
  startDate: '',
  endDate: ''
})

function can(code: string): boolean {
  return checkPermi([code])
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await listInspRecords(query)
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
    taskCode: '',
    keyword: '',
    objectType: '',
    objectId: '',
    planId: '',
    templateId: '',
    assigneeId: '',
    result: '',
    startDate: '',
    endDate: ''
  })
  void load()
}

function onObjectTypeChange(): void {
  query.objectId = ''
}

// ---------------------------------------------------------------- 只读详情
const detailVisible = ref(false)
const currentRecordId = ref<string | number | null>(null)

function openDetail(row: InspRow): void {
  currentRecordId.value = row.id
  detailVisible.value = true
}

function onDialogClosed(): void {
  currentRecordId.value = null
}

onMounted(load)
</script>

<template>
  <div class="app-container insp-record-page">
    <el-form :inline="true" class="query-form" @submit.prevent>
      <el-form-item label="任务编号">
        <el-input
          v-model="query.taskCode"
          clearable
          placeholder="记录编号"
          class="w-150"
          @keyup.enter="search"
        />
      </el-form-item>
      <el-form-item label="关键字">
        <el-input
          v-model="query.keyword"
          clearable
          placeholder="编号/对象"
          class="w-150"
          @keyup.enter="search"
        />
      </el-form-item>
      <el-form-item label="对象类型">
        <el-select
          v-model="query.objectType"
          clearable
          placeholder="全部"
          class="w-110"
          @change="onObjectTypeChange"
        >
          <el-option v-for="o in OBJECT_TYPE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="巡检对象">
        <div class="w-200">
          <InspRemoteSelect
            v-if="query.objectType === 'LOCATION'"
            v-model="query.objectId"
            kind="SITE"
            placeholder="选择地点"
          />
          <InspRemoteSelect
            v-else-if="query.objectType === 'EQUIPMENT'"
            v-model="query.objectId"
            kind="EQUIPMENT"
            placeholder="选择设备"
          />
          <el-input v-else v-model="query.objectId" clearable placeholder="对象ID" />
        </div>
      </el-form-item>
      <el-form-item label="巡检计划">
        <div class="w-190">
          <InspRemoteSelect v-model="query.planId" kind="PLAN" placeholder="选择计划" />
        </div>
      </el-form-item>
      <el-form-item label="巡检标准">
        <div class="w-190">
          <InspRemoteSelect v-model="query.templateId" kind="TEMPLATE" placeholder="选择标准" />
        </div>
      </el-form-item>
      <el-form-item label="执行人">
        <div class="w-170">
          <GadRefInput v-model="query.assigneeId" kind="user" placeholder="选择执行人" />
        </div>
      </el-form-item>
      <el-form-item label="结果">
        <el-select v-model="query.result" clearable placeholder="全部" class="w-110">
          <el-option v-for="o in RECORD_RESULT_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="执行时间">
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
      <el-form-item>
        <BzButton variant="primary" @click="search">查询</BzButton>
        <BzButton @click="resetQuery">重置</BzButton>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="taskCode" label="记录编号" width="175">
        <template #default="{ row }">
          <span class="code-text">{{ row.taskCode || '-' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="巡检对象" min-width="170">
        <template #default="{ row }">
          <div>{{ row.objectNameSnapshot || '-' }}</div>
          <div class="sub-text">{{ row.objectCodeSnapshot || '-' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="对象类型" width="85">
        <template #default="{ row }">{{ optionLabel(OBJECT_TYPE_OPTIONS, row.objectType) }}</template>
      </el-table-column>
      <el-table-column label="巡检计划" min-width="130">
        <template #default="{ row }">{{ row.planName || '-' }}</template>
      </el-table-column>
      <el-table-column label="巡检标准" min-width="150">
        <template #default="{ row }">
          <div>{{ row.templateName || '-' }}</div>
          <div class="sub-text">{{ row.templateCode || '-' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="表单样式" width="90">
        <template #default="{ row }">{{ optionLabel(FORM_STYLE_OPTIONS, row.formStyle) }}</template>
      </el-table-column>
      <el-table-column prop="assigneeNameSnapshot" label="执行人" width="95">
        <template #default="{ row }">{{ row.assigneeNameSnapshot || '-' }}</template>
      </el-table-column>
      <el-table-column prop="departmentNameSnapshot" label="部门" width="120">
        <template #default="{ row }">{{ row.departmentNameSnapshot || '-' }}</template>
      </el-table-column>
      <el-table-column prop="scheduledDate" label="计划日期" width="105">
        <template #default="{ row }">{{ row.scheduledDate || '-' }}</template>
      </el-table-column>
      <el-table-column prop="submittedAt" label="执行完成时间" width="160">
        <template #default="{ row }">{{ row.submittedAt || '-' }}</template>
      </el-table-column>
      <el-table-column label="逾期" width="95">
        <template #default="{ row }">
          <el-tag v-if="Number(row.isOverdue) === 1" size="small" type="danger">
            逾期{{ row.overdueMinutes ? ` ${row.overdueMinutes} 分钟` : '' }}
          </el-tag>
          <span v-else class="sub-text">否</span>
        </template>
      </el-table-column>
      <el-table-column label="结果" width="80">
        <template #default="{ row }">
          <el-tag
            v-if="row.resultStatus"
            size="small"
            :type="optionTagType(RECORD_RESULT_OPTIONS, row.resultStatus)"
          >
            {{ optionLabel(RECORD_RESULT_OPTIONS, row.resultStatus) }}
          </el-tag>
          <span v-else class="sub-text">-</span>
        </template>
      </el-table-column>
      <el-table-column label="异常项" width="75">
        <template #default="{ row }">
          <span :class="{ 'abnormal-text': Number(row.abnormalCount) > 0 }">{{ row.abnormalCount ?? 0 }}</span>
        </template>
      </el-table-column>
      <el-table-column label="已填项" width="75">
        <template #default="{ row }">{{ row.filledCount ?? 0 }}</template>
      </el-table-column>
      <el-table-column label="操作" width="80" fixed="right">
        <template #default="{ row }">
          <el-button v-if="can(PERM.query)" link type="primary" @click="openDetail(row)">查看</el-button>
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
      title="巡检记录详情"
      size="72%"
      destroy-on-close
      @closed="onDialogClosed"
    >
      <InspTaskExecPanel
        v-if="detailVisible && currentRecordId !== null"
        :task-id="currentRecordId"
        source="record"
        readonly
      />
    </el-drawer>
  </div>
</template>

<style scoped lang="scss">
@use '@/assets/styles/tokens.scss' as t;

.insp-record-page {
  padding: 12px;
}

.query-form {
  margin-bottom: 4px;
}

.w-110 {
  width: 110px;
}

.w-140 {
  width: 140px;
}

.w-150 {
  width: 150px;
}

.w-170 {
  width: 170px;
}

.w-190 {
  width: 190px;
}

.w-200 {
  width: 200px;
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

.abnormal-text {
  color: t.$danger;
  font-weight: 600;
}

.pager {
  margin-top: 12px;
  justify-content: flex-end;
}
</style>
