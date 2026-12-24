<script setup lang="ts" name="ScmSupplierSource">
/**
 * SCM G03 生产来源主体列表页
 *
 * - 来源编码由后端生成，页面只读展示
 * - 注册编号只展示是否已登记，不回显明文
 * - 不提供删除：通过验证状态/合作状态受控流转维护
 */
import { listScmSupplierSource } from '@/api/scm/supplier/source'
import type { ScmSupplierSource, ScmSupplierSourceQuery } from '@/types/api/scm/supplier/source'
import {
  cooperationStatusLabel,
  cooperationStatusOptions,
  cooperationStatusTagType,
  sourceTypeLabel,
  sourceTypeOptions,
  verificationStatusLabel,
  verificationStatusOptions,
  verificationStatusTagType,
} from './shared'
import SourceFormDialog from './SourceFormDialog.vue'
import SourceDetailDrawer from './SourceDetailDrawer.vue'

const { proxy } = getCurrentInstance()

const list = ref<ScmSupplierSource[]>([])
const loading = ref(false)
const showSearch = ref(true)
const total = ref(0)
let requestSeq = 0

const query = reactive<ScmSupplierSourceQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: undefined,
  sourceType: undefined,
  verificationStatus: undefined,
  cooperationStatus: undefined,
})

const formDialogRef = ref<InstanceType<typeof SourceFormDialog>>()
const detailDrawerRef = ref<InstanceType<typeof SourceDetailDrawer>>()

function getList() {
  const seq = ++requestSeq
  loading.value = true
  listScmSupplierSource({ ...query })
    .then((res) => {
      if (seq !== requestSeq) return
      list.value = res.rows || []
      total.value = res.total || 0
    })
    .catch(() => {})
    .finally(() => {
      if (seq === requestSeq) {
        loading.value = false
      }
    })
}

function handleQuery() {
  query.pageNum = 1
  getList()
}

function resetQuery() {
  proxy.resetForm('queryRef')
  query.pageNum = 1
  getList()
}

function handleAdd() {
  formDialogRef.value?.open()
}

function handleUpdate(row: ScmSupplierSource) {
  formDialogRef.value?.open(row)
}

function handleDetail(row: ScmSupplierSource) {
  if (!row.id) return
  detailDrawerRef.value?.open(row.id)
}

function handleSuccess() {
  getList()
}

getList()
</script>

<template>
  <div class="app-container">
    <el-form :model="query" ref="queryRef" :inline="true" v-show="showSearch" label-width="82px">
      <el-form-item label="关键字" prop="keyword">
        <el-input
          v-model="query.keyword"
          placeholder="来源编码/名称"
          clearable
          style="width: 190px"
          @keyup.enter="handleQuery"
        />
      </el-form-item>
      <el-form-item label="来源类型" prop="sourceType">
        <el-select v-model="query.sourceType" placeholder="来源类型" clearable style="width: 160px">
          <el-option v-for="item in sourceTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="验证状态" prop="verificationStatus">
        <el-select v-model="query.verificationStatus" placeholder="验证状态" clearable style="width: 130px">
          <el-option
            v-for="item in verificationStatusOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="合作状态" prop="cooperationStatus">
        <el-select v-model="query.cooperationStatus" placeholder="合作状态" clearable style="width: 130px">
          <el-option
            v-for="item in cooperationStatusOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button
          type="primary"
          plain
          icon="Plus"
          v-hasPermi="['supplier:source:add']"
          @click="handleAdd"
        >
          新增
        </el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table v-loading="loading" :data="list" @row-dblclick="handleDetail">
      <el-table-column label="来源编码" align="center" prop="sourceCode" width="170" />
      <el-table-column label="来源名称" align="left" prop="sourceName" min-width="200" :show-overflow-tooltip="true" />
      <el-table-column label="来源类型" align="center" width="130">
        <template #default="scope">{{ sourceTypeLabel(scope.row.sourceType) }}</template>
      </el-table-column>
      <el-table-column label="注册国家/地区" align="center" prop="registrationCountryCode" width="130">
        <template #default="scope">{{ scope.row.registrationCountryCode || '-' }}</template>
      </el-table-column>
      <el-table-column label="注册编号" align="center" width="100">
        <template #default="scope">
          <el-tag :type="scope.row.hasRegistrationNo ? 'success' : 'info'" effect="plain" size="small">
            {{ scope.row.hasRegistrationNo ? '已登记' : '未登记' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="法定代表人" align="left" prop="legalRepresentative" width="130" :show-overflow-tooltip="true">
        <template #default="scope">{{ scope.row.legalRepresentative || '-' }}</template>
      </el-table-column>
      <el-table-column label="验证状态" align="center" width="100">
        <template #default="scope">
          <el-tag
            v-if="scope.row.verificationStatus"
            :type="verificationStatusTagType(scope.row.verificationStatus)"
            effect="plain"
          >
            {{ verificationStatusLabel(scope.row.verificationStatus) }}
          </el-tag>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="合作状态" align="center" width="100">
        <template #default="scope">
          <el-tag
            v-if="scope.row.cooperationStatus"
            :type="cooperationStatusTagType(scope.row.cooperationStatus)"
            effect="plain"
          >
            {{ cooperationStatusLabel(scope.row.cooperationStatus) }}
          </el-tag>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="版本" align="center" prop="version" width="70" />
      <el-table-column label="创建时间" align="center" prop="createdAt" width="170" />
      <el-table-column label="操作" align="center" width="170" fixed="right" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button
            link
            type="primary"
            icon="View"
            v-hasPermi="['supplier:source:query']"
            @click="handleDetail(scope.row)"
          >
            详情
          </el-button>
          <el-button
            link
            type="primary"
            icon="Edit"
            :disabled="scope.row.cooperationStatus === 'TERMINATED'"
            v-hasPermi="['supplier:source:edit']"
            @click="handleUpdate(scope.row)"
          >
            修改
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination
      v-show="total > 0"
      :total="total"
      v-model:page="query.pageNum"
      v-model:limit="query.pageSize"
      @pagination="getList"
    />

    <SourceFormDialog ref="formDialogRef" @success="handleSuccess" />
    <SourceDetailDrawer ref="detailDrawerRef" />
  </div>
</template>
