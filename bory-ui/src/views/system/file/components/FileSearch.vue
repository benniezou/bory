<template>
  <el-form :model="model" :inline="true" class="file-search" @submit.prevent>
    <el-form-item label="文件名">
      <el-input
        v-model="model.originalName"
        placeholder="请输入文件名"
        clearable
        style="width: 180px"
        @keyup.enter="emit('search')"
      />
    </el-form-item>
    <el-form-item label="文件分类">
      <el-select v-model="model.fileCategory" placeholder="全部分类" clearable style="width: 130px">
        <el-option
          v-for="item in FILE_CATEGORY_OPTIONS"
          :key="item.value"
          :label="item.label"
          :value="item.value"
        />
      </el-select>
    </el-form-item>
    <el-form-item label="文件状态">
      <el-select v-model="model.fileStatus" placeholder="全部状态" clearable style="width: 130px">
        <el-option
          v-for="item in FILE_STATUS_OPTIONS"
          :key="item.value"
          :label="item.label"
          :value="item.value"
        />
      </el-select>
    </el-form-item>
    <el-form-item label="范围">
      <el-select v-model="model.scope" placeholder="全部文件" clearable style="width: 180px">
        <el-option
          v-for="item in FILE_ADMIN_SCOPE_OPTIONS"
          :key="item.value"
          :label="item.label"
          :value="item.value"
        />
      </el-select>
    </el-form-item>
    <el-form-item label="上传人员">
      <el-input
        v-model="model.uploadUserId"
        placeholder="用户ID"
        clearable
        style="width: 140px"
        @keyup.enter="emit('search')"
      />
    </el-form-item>
    <el-form-item label="业务类型">
      <el-input
        v-model="model.businessType"
        placeholder="如 ADM_SEAL"
        clearable
        style="width: 160px"
        @keyup.enter="emit('search')"
      />
    </el-form-item>
    <el-form-item label="上传时间">
      <el-date-picker
        v-model="dateRange"
        type="datetimerange"
        value-format="YYYY-MM-DD HH:mm:ss"
        range-separator="至"
        start-placeholder="开始时间"
        end-placeholder="结束时间"
        style="width: 340px"
        @change="handleDateChange"
      />
    </el-form-item>
    <el-form-item>
      <el-button type="primary" icon="Search" @click="emit('search')">搜索</el-button>
      <el-button icon="Refresh" @click="handleReset">重置</el-button>
    </el-form-item>
  </el-form>
</template>

<script setup lang="ts">
import { ref } from 'vue'

import {
  FILE_ADMIN_SCOPE_OPTIONS,
  FILE_CATEGORY_OPTIONS,
  FILE_STATUS_OPTIONS,
  type FileAdminQuery
} from '@/api/common/file'

/** 文件管理后台查询条件表单。 */
const model = defineModel<FileAdminQuery>({ required: true })

const emit = defineEmits<{
  (e: 'search'): void
  (e: 'reset'): void
}>()

const dateRange = ref<string[] | null>(null)

function handleDateChange(value: string[] | null): void {
  if (value && value.length === 2) {
    model.value.beginTime = value[0]
    model.value.endTime = value[1]
  } else {
    model.value.beginTime = undefined
    model.value.endTime = undefined
  }
}

function handleReset(): void {
  model.value.originalName = undefined
  model.value.fileCategory = undefined
  model.value.fileStatus = undefined
  model.value.scope = undefined
  model.value.uploadUserId = undefined
  model.value.businessType = undefined
  model.value.beginTime = undefined
  model.value.endTime = undefined
  dateRange.value = null
  emit('reset')
}
</script>

<style scoped>
.file-search {
  margin-bottom: 4px;
}
</style>
