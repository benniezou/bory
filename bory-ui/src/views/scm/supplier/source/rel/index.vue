<script setup lang="ts" name="ScmSupplierSourceRel">
/**
 * SCM G03 供应商-生产来源关系列表页
 *
 * - 列表接口要求 supplierId 或 sourceId 至少一项，未选择时不发请求
 * - 列表不分页；可切换是否包含历史版本
 * - 不提供删除：终态通过状态流转维护，历史当前行为只读
 */
import { listScmSupplierSourceRelation } from '@/api/scm/supplier/source'
import type { ScmSupplierSourceRelation, ScmSupplierSourceRelationQuery } from '@/types/api/scm/supplier/source'
import ScmSupplierSelect from '@/views/scm/supplier/components/ScmSupplierSelect.vue'
import SourceSelect from '../SourceSelect.vue'
import {
  relationshipStatusLabel,
  relationshipStatusOptions,
  relationshipStatusTagType,
  relationshipTerminalStatuses,
  relationshipTypeLabel,
  relationshipTypeOptions,
  verificationStatusLabel,
  verificationStatusOptions,
  verificationStatusTagType,
} from '../shared'
import RelFormDialog from './RelFormDialog.vue'
import RelDetailDrawer from './RelDetailDrawer.vue'

const { proxy } = getCurrentInstance()

const list = ref<ScmSupplierSourceRelation[]>([])
const loading = ref(false)
const showSearch = ref(true)
let requestSeq = 0

const query = reactive<ScmSupplierSourceRelationQuery>({
  supplierId: undefined,
  sourceId: undefined,
  relationshipType: undefined,
  relationshipStatus: undefined,
  verificationStatus: undefined,
  includeHistory: false,
})

const formDialogRef = ref<InstanceType<typeof RelFormDialog>>()
const detailDrawerRef = ref<InstanceType<typeof RelDetailDrawer>>()

const hasCondition = computed(() => Boolean(query.supplierId || query.sourceId))

function clearList() {
  requestSeq++
  list.value = []
  loading.value = false
}

function getList() {
  if (!hasCondition.value) {
    clearList()
    return
  }
  const seq = ++requestSeq
  loading.value = true
  listScmSupplierSourceRelation({ ...query })
    .then((res) => {
      if (seq !== requestSeq) return
      list.value = res.data || []
    })
    .catch(() => {})
    .finally(() => {
      if (seq === requestSeq) {
        loading.value = false
      }
    })
}

watch(
  [() => query.supplierId, () => query.sourceId],
  () => {
    getList()
  },
)

function handleQuery() {
  if (!hasCondition.value) {
    proxy.$modal.msgWarning('请选择供应商或生产来源主体作为查询条件')
    return
  }
  getList()
}

function resetQuery() {
  proxy.resetForm('queryRef')
  clearList()
}

function reloadIfReady() {
  if (hasCondition.value) {
    getList()
  }
}

function handleAdd() {
  formDialogRef.value?.open(undefined, {
    supplierId: query.supplierId,
    sourceId: query.sourceId,
  })
}

function handleUpdate(row: ScmSupplierSourceRelation) {
  formDialogRef.value?.open(row)
}

function handleDetail(row: ScmSupplierSourceRelation) {
  if (!row.id) return
  detailDrawerRef.value?.open(row.id)
}

function canEdit(row: ScmSupplierSourceRelation): boolean {
  return row.isCurrent === 1 && !relationshipTerminalStatuses.includes(row.relationshipStatus || '')
}

function handleSuccess() {
  getList()
}
</script>

<template>
  <div class="app-container">
    <el-alert
      v-if="!hasCondition"
      type="info"
      :closable="false"
      show-icon
      title="请选择供应商或生产来源主体作为查询条件后查看关系列表。"
      class="mb8"
    />

    <el-form :model="query" ref="queryRef" :inline="true" v-show="showSearch" label-width="86px">
      <el-form-item label="供应商" prop="supplierId">
        <div style="width: 230px">
          <ScmSupplierSelect v-model="query.supplierId" placeholder="请选择供应商" />
        </div>
      </el-form-item>
      <el-form-item label="生产来源" prop="sourceId">
        <div style="width: 230px">
          <SourceSelect v-model="query.sourceId" placeholder="请选择生产来源主体" />
        </div>
      </el-form-item>
      <el-form-item label="关系类型" prop="relationshipType">
        <el-select v-model="query.relationshipType" placeholder="关系类型" clearable style="width: 140px">
          <el-option
            v-for="item in relationshipTypeOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="关系状态" prop="relationshipStatus">
        <el-select v-model="query.relationshipStatus" placeholder="关系状态" clearable style="width: 120px">
          <el-option
            v-for="item in relationshipStatusOptions"
            :key="item.value"
            :label="item.label"
            :value="item.value"
          />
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
      <el-form-item label="包含历史" prop="includeHistory">
        <el-switch v-model="query.includeHistory" @change="reloadIfReady" />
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
          v-hasPermi="['supplier:source:rel:add']"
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
      :empty-text="hasCondition ? '暂无关系数据' : '请先选择供应商或生产来源主体'"
      @row-dblclick="handleDetail"
    >
      <el-table-column label="供应商ID" align="center" prop="supplierId" width="170" :show-overflow-tooltip="true" />
      <el-table-column label="来源主体ID" align="center" prop="sourceId" width="170" :show-overflow-tooltip="true" />
      <el-table-column label="关系类型" align="center" width="120">
        <template #default="scope">{{ relationshipTypeLabel(scope.row.relationshipType) }}</template>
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
      <el-table-column label="关系状态" align="center" width="100">
        <template #default="scope">
          <el-tag
            v-if="scope.row.relationshipStatus"
            :type="relationshipStatusTagType(scope.row.relationshipStatus)"
            effect="plain"
          >
            {{ relationshipStatusLabel(scope.row.relationshipStatus) }}
          </el-tag>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="授权编号" align="left" prop="authorizationNo" min-width="130" :show-overflow-tooltip="true">
        <template #default="scope">{{ scope.row.authorizationNo || '-' }}</template>
      </el-table-column>
      <el-table-column label="生效时间" align="center" prop="effectiveAt" width="165" />
      <el-table-column label="失效时间" align="center" prop="expireAt" width="165">
        <template #default="scope">{{ scope.row.expireAt || '-' }}</template>
      </el-table-column>
      <el-table-column label="是否当前" align="center" width="90">
        <template #default="scope">
          <el-tag :type="scope.row.isCurrent === 1 ? 'success' : 'info'" effect="plain" size="small">
            {{ scope.row.isCurrent === 1 ? '是' : '否' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="版本号" align="center" prop="versionNo" width="80" />
      <el-table-column label="操作" align="center" width="160" fixed="right" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button
            link
            type="primary"
            icon="View"
            v-hasPermi="['supplier:source:rel:query']"
            @click="handleDetail(scope.row)"
          >
            详情
          </el-button>
          <el-button
            link
            type="primary"
            icon="Edit"
            :disabled="!canEdit(scope.row)"
            v-hasPermi="['supplier:source:rel:edit']"
            @click="handleUpdate(scope.row)"
          >
            修改
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <RelFormDialog ref="formDialogRef" @success="handleSuccess" />
    <RelDetailDrawer ref="detailDrawerRef" />
  </div>
</template>
