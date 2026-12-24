<template>
  <el-dialog
    :model-value="modelValue"
    title="文件操作日志"
    width="980px"
    top="6vh"
    append-to-body
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
    @open="handleOpen"
  >
    <el-form :model="query" :inline="true" @submit.prevent>
      <el-form-item label="文件ID">
        <el-input v-model="query.fileId" placeholder="文件ID" clearable style="width: 180px" @keyup.enter="handleSearch" />
      </el-form-item>
      <el-form-item label="操作类型">
        <el-select v-model="query.operationType" placeholder="全部操作" clearable style="width: 130px">
          <el-option
            v-for="item in FILE_OPERATION_TYPE_OPTIONS"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="操作人">
        <el-input v-model="query.operatorId" placeholder="操作人ID" clearable style="width: 140px" @keyup.enter="handleSearch" />
      </el-form-item>
      <el-form-item label="时间范围">
        <el-date-picker
          v-model="dateRange"
          type="datetimerange"
          value-format="YYYY-MM-DD HH:mm:ss"
          range-separator="至"
          start-placeholder="开始时间"
          end-placeholder="结束时间"
          style="width: 330px"
          @change="handleDateChange"
        />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleSearch">搜索</el-button>
        <el-button icon="Refresh" @click="handleReset">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" size="small" border height="420px" empty-text="暂无操作日志">
      <el-table-column label="时间" width="160">
        <template #default="{ row }">{{ formatFileTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="86">
        <template #default="{ row }">{{ fileOperationText(row.operationType) }}</template>
      </el-table-column>
      <el-table-column label="结果" prop="operationResult" width="72" />
      <el-table-column label="文件ID" prop="fileId" min-width="150" show-overflow-tooltip />
      <el-table-column label="操作人" prop="operatorId" width="110" show-overflow-tooltip />
      <el-table-column label="来源IP" prop="sourceIp" width="120" show-overflow-tooltip />
      <el-table-column label="请求ID" prop="requestId" min-width="140" show-overflow-tooltip />
      <el-table-column label="失败原因" prop="failureReason" min-width="120" show-overflow-tooltip />
    </el-table>

    <div class="file-audit__pager">
      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        @current-change="loadRows"
        @size-change="handleSizeChange"
      />
    </div>
  </el-dialog>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'

import {
  FILE_OPERATION_TYPE_OPTIONS,
  adminPageLogs,
  fileErrorMessage,
  type FileOperationLogVO
} from '@/api/common/file'
import { fileOperationText, formatFileTime } from '@/utils/file/fileFormat'

/** 文件管理后台：操作审计日志（分页 + 条件筛选）。 */
const props = defineProps<{
  modelValue: boolean
  fileId?: string
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
}>()

const loading = ref(false)
const rows = ref<FileOperationLogVO[]>([])
const total = ref(0)
const dateRange = ref<string[] | null>(null)

const query = reactive({
  fileId: '',
  operationType: '',
  operatorId: '',
  beginTime: undefined as string | undefined,
  endTime: undefined as string | undefined,
  pageNum: 1,
  pageSize: 10
})

function handleDateChange(value: string[] | null): void {
  if (value && value.length === 2) {
    query.beginTime = value[0]
    query.endTime = value[1]
  } else {
    query.beginTime = undefined
    query.endTime = undefined
  }
}

async function loadRows(): Promise<void> {
  loading.value = true
  try {
    const page = await adminPageLogs({
      fileId: query.fileId.trim() || undefined,
      operationType: query.operationType || undefined,
      operatorId: query.operatorId.trim() || undefined,
      beginTime: query.beginTime,
      endTime: query.endTime,
      pageNum: query.pageNum,
      pageSize: query.pageSize
    })
    rows.value = page.rows
    total.value = page.total
  } catch (error) {
    ElMessage.error(fileErrorMessage(error, '操作日志加载失败'))
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleOpen(): void {
  query.fileId = props.fileId ?? ''
  query.operationType = ''
  query.operatorId = ''
  query.beginTime = undefined
  query.endTime = undefined
  dateRange.value = null
  query.pageNum = 1
  void loadRows()
}

function handleSearch(): void {
  query.pageNum = 1
  void loadRows()
}

function handleReset(): void {
  query.fileId = props.fileId ?? ''
  query.operationType = ''
  query.operatorId = ''
  query.beginTime = undefined
  query.endTime = undefined
  dateRange.value = null
  query.pageNum = 1
  void loadRows()
}

function handleSizeChange(): void {
  query.pageNum = 1
  void loadRows()
}
</script>

<style scoped>
.file-audit__pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 10px;
}
</style>
