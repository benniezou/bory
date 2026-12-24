<script setup lang="ts" name="ScmSupplierSourceSite">
/**
 * SCM G03 生产地点列表页
 *
 * - 列表接口要求 sourceId 必填，未选择生产来源主体时不发请求
 * - 生产地点编码由后端生成，页面只读展示
 * - 不提供删除：地点状态通过受控状态流转维护（启用/暂停/关闭）
 */
import { listScmSupplierSourceSite } from '@/api/scm/supplier/source'
import type { ScmSupplierSourceSite, ScmSupplierSourceSiteQuery } from '@/types/api/scm/supplier/source'
import { formatAddress } from '../../site/shared'
import SourceSelect from '../SourceSelect.vue'
import {
  sourceSiteStatusLabel,
  sourceSiteStatusOptions,
  sourceSiteStatusTagType,
  verificationStatusLabel,
  verificationStatusOptions,
  verificationStatusTagType,
} from '../shared'
import SourceSiteFormDialog from './SourceSiteFormDialog.vue'
import SourceSiteDetailDrawer from './SourceSiteDetailDrawer.vue'

const { proxy } = getCurrentInstance()

const list = ref<ScmSupplierSourceSite[]>([])
const loading = ref(false)
const showSearch = ref(true)
const total = ref(0)
let requestSeq = 0

const query = reactive<ScmSupplierSourceSiteQuery>({
  pageNum: 1,
  pageSize: 10,
  sourceId: undefined,
  keyword: undefined,
  siteStatus: undefined,
  verificationStatus: undefined,
})

const formDialogRef = ref<InstanceType<typeof SourceSiteFormDialog>>()
const detailDrawerRef = ref<InstanceType<typeof SourceSiteDetailDrawer>>()

function getList() {
  if (!query.sourceId) {
    requestSeq++
    list.value = []
    total.value = 0
    loading.value = false
    return
  }
  const seq = ++requestSeq
  loading.value = true
  listScmSupplierSourceSite({ ...query })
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
  if (!query.sourceId) {
    proxy.$modal.msgWarning('请先选择生产来源主体')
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
  () => query.sourceId,
  () => {
    query.pageNum = 1
    getList()
  },
)

function handleAdd() {
  if (!query.sourceId) {
    proxy.$modal.msgWarning('请先选择生产来源主体')
    return
  }
  formDialogRef.value?.open(undefined, query.sourceId)
}

function handleUpdate(row: ScmSupplierSourceSite) {
  formDialogRef.value?.open(row)
}

function handleDetail(row: ScmSupplierSourceSite) {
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
      v-if="!query.sourceId"
      type="info"
      :closable="false"
      show-icon
      title="请先在查询条件中选择生产来源主体，再查看或维护其生产地点。"
      class="mb8"
    />

    <el-form :model="query" ref="queryRef" :inline="true" v-show="showSearch" label-width="96px">
      <el-form-item label="生产来源主体" prop="sourceId">
        <div style="width: 250px">
          <SourceSelect v-model="query.sourceId" placeholder="请选择生产来源主体（必选）" />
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
      <el-form-item label="地点状态" prop="siteStatus">
        <el-select v-model="query.siteStatus" placeholder="地点状态" clearable style="width: 130px">
          <el-option v-for="item in sourceSiteStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="验证状态" prop="verificationStatus">
        <el-select v-model="query.verificationStatus" placeholder="验证状态" clearable style="width: 120px">
          <el-option
            v-for="item in verificationStatusOptions"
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
          :disabled="!query.sourceId"
          v-hasPermi="['supplier:source:site:add']"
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
      :empty-text="query.sourceId ? '暂无生产地点数据' : '请先选择生产来源主体'"
      @row-dblclick="handleDetail"
    >
      <el-table-column label="地点编码" align="center" prop="sourceSiteCode" width="170" />
      <el-table-column label="生产地点名称" align="left" prop="sourceSiteName" min-width="180" :show-overflow-tooltip="true" />
      <el-table-column label="地址" align="left" min-width="220" :show-overflow-tooltip="true">
        <template #default="scope">{{ formatAddress(scope.row) }}</template>
      </el-table-column>
      <el-table-column label="生产范围" align="left" prop="productionScope" min-width="200" :show-overflow-tooltip="true">
        <template #default="scope">{{ scope.row.productionScope || '-' }}</template>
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
      <el-table-column label="地点状态" align="center" width="100">
        <template #default="scope">
          <el-tag v-if="scope.row.siteStatus" :type="sourceSiteStatusTagType(scope.row.siteStatus)" effect="plain">
            {{ sourceSiteStatusLabel(scope.row.siteStatus) }}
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
            v-hasPermi="['supplier:source:site:query']"
            @click="handleDetail(scope.row)"
          >
            详情
          </el-button>
          <el-button
            link
            type="primary"
            icon="Edit"
            :disabled="scope.row.siteStatus === 'CLOSED'"
            v-hasPermi="['supplier:source:site:edit']"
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

    <SourceSiteFormDialog ref="formDialogRef" @success="handleSuccess" />
    <SourceSiteDetailDrawer ref="detailDrawerRef" />
  </div>
</template>
