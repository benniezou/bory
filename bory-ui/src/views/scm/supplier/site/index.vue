<script setup lang="ts" name="ScmSupplierSite">
/**
 * SCM G02 供应商地点列表页
 *
 * - 列表接口要求 supplierId 必填，未选择供应商时不发请求
 * - 不提供删除：地点状态通过受控状态流转维护（启用/暂停/关闭）
 * - 地点编码由后端生成，页面只读展示
 */
import { listScmSupplierSite } from '@/api/scm/supplier/site'
import type { ScmSupplierSite, ScmSupplierSiteQuery } from '@/types/api/scm/supplier/site'
import ScmSupplierSelect from '@/views/scm/supplier/components/ScmSupplierSelect.vue'
import {
  formatAddress,
  siteStatusLabel,
  siteStatusOptions,
  siteStatusTagType,
  siteUsageLabel,
  siteUsageOptions,
} from './shared'
import SiteFormDialog from './SiteFormDialog.vue'
import SiteDetailDrawer from './SiteDetailDrawer.vue'

const { proxy } = getCurrentInstance()

const list = ref<ScmSupplierSite[]>([])
const loading = ref(false)
const showSearch = ref(true)
const total = ref(0)
let requestSeq = 0

const query = reactive<ScmSupplierSiteQuery>({
  pageNum: 1,
  pageSize: 10,
  supplierId: undefined,
  keyword: undefined,
  status: undefined,
  usageCode: undefined,
})

const formDialogRef = ref<InstanceType<typeof SiteFormDialog>>()
const detailDrawerRef = ref<InstanceType<typeof SiteDetailDrawer>>()

function getList() {
  if (!query.supplierId) {
    requestSeq++
    list.value = []
    total.value = 0
    loading.value = false
    return
  }
  const seq = ++requestSeq
  loading.value = true
  listScmSupplierSite({ ...query })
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
  if (!query.supplierId) {
    proxy.$modal.msgWarning('请先选择供应商')
    return
  }
  query.pageNum = 1
  getList()
}

function resetQuery() {
  proxy.resetForm('queryRef')
  requestSeq++
  query.pageNum = 1
  list.value = []
  total.value = 0
}

watch(
  () => query.supplierId,
  () => {
    query.pageNum = 1
    getList()
  },
)

function handleAdd() {
  if (!query.supplierId) {
    proxy.$modal.msgWarning('请先选择供应商')
    return
  }
  formDialogRef.value?.open(undefined, query.supplierId)
}

function handleUpdate(row: ScmSupplierSite) {
  formDialogRef.value?.open(row)
}

function handleDetail(row: ScmSupplierSite) {
  if (!row.id) return
  detailDrawerRef.value?.open(row.id)
}

function handleSuccess() {
  getList()
}
</script>

<template>
  <div class="app-container">
    <el-alert
      v-if="!query.supplierId"
      type="info"
      :closable="false"
      show-icon
      title="请先在查询条件中选择供应商，再查看或维护该供应商的地点档案。"
      class="mb8"
    />

    <el-form :model="query" ref="queryRef" :inline="true" v-show="showSearch" label-width="86px">
      <el-form-item label="供应商" prop="supplierId">
        <div style="width: 250px">
          <ScmSupplierSelect v-model="query.supplierId" placeholder="请选择供应商（必选）" />
        </div>
      </el-form-item>
      <el-form-item label="关键字" prop="keyword">
        <el-input
          v-model="query.keyword"
          placeholder="地点编码/名称"
          clearable
          style="width: 180px"
          @keyup.enter="handleQuery"
        />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="query.status" placeholder="地点状态" clearable style="width: 130px">
          <el-option v-for="item in siteStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="用途" prop="usageCode">
        <el-select v-model="query.usageCode" placeholder="地点用途" clearable style="width: 120px">
          <el-option v-for="item in siteUsageOptions" :key="item.value" :label="item.label" :value="item.value" />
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
          :disabled="!query.supplierId"
          v-hasPermi="['supplier:site:add']"
          @click="handleAdd"
        >
          新增
        </el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table
      v-loading="loading"
      :data="list"
      :empty-text="query.supplierId ? '暂无地点数据' : '请先选择供应商'"
      @row-dblclick="handleDetail"
    >
      <el-table-column label="地点编码" align="center" prop="siteCode" width="170" />
      <el-table-column label="地点名称" align="left" prop="siteName" min-width="180" :show-overflow-tooltip="true" />
      <el-table-column label="地址" align="left" min-width="220" :show-overflow-tooltip="true">
        <template #default="scope">{{ formatAddress(scope.row) }}</template>
      </el-table-column>
      <el-table-column label="当前用途" align="left" min-width="170">
        <template #default="scope">
          <template v-if="scope.row.usages && scope.row.usages.length">
            <el-tag
              v-for="usage in scope.row.usages"
              :key="usage.id || usage.usageCode"
              :type="usage.isPrimary === 1 ? 'success' : 'info'"
              effect="plain"
              size="small"
              style="margin-right: 4px"
            >
              {{ siteUsageLabel(usage.usageCode) }}<span v-if="usage.isPrimary === 1">（主）</span>
            </el-tag>
          </template>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="联系人" align="left" min-width="130" :show-overflow-tooltip="true">
        <template #default="scope">
          {{ [scope.row.contactName, scope.row.contactPhone].filter(Boolean).join(' / ') || '-' }}
        </template>
      </el-table-column>
      <el-table-column label="状态" align="center" width="100">
        <template #default="scope">
          <el-tag v-if="scope.row.status" :type="siteStatusTagType(scope.row.status)" effect="plain">
            {{ siteStatusLabel(scope.row.status) }}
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
            v-hasPermi="['supplier:site:query']"
            @click="handleDetail(scope.row)"
          >
            详情
          </el-button>
          <el-button
            link
            type="primary"
            icon="Edit"
            :disabled="scope.row.status === 'CLOSED'"
            v-hasPermi="['supplier:site:edit']"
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

    <SiteFormDialog ref="formDialogRef" @success="handleSuccess" />
    <SiteDetailDrawer ref="detailDrawerRef" />
  </div>
</template>
