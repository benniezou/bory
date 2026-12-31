<script setup name="GadBaseSupplier" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

import { changeSupplierStatus, deleteSupplier, listSuppliers } from '@/api/gad/supplier'
import {
  SUPPLIER_LEVEL_OPTIONS,
  SUPPLIER_STATUS_OPTIONS,
  SUPPLIER_TYPE_OPTIONS,
  formatMoney,
  supplierStatusLabel,
  supplierStatusTagType,
  supplierTypeLabel,
  type SupplierQuery,
  type SupplierVO
} from '@/types/gad/supplier'
import { formatDateTime } from '@/utils/gad/common/display'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { checkPermi } from '@/utils/permission'

import SupplierFormDrawer from './components/SupplierFormDrawer.vue'

/** GAD 行政管理 - 独立供应商主档列表（菜单组件 gad/supplier/index，不复用 ERP 供应商）。 */
const PERM = {
  list: 'gad:base:supplier:list',
  query: 'gad:base:supplier:query',
  add: 'gad:base:supplier:add',
  edit: 'gad:base:supplier:edit',
  remove: 'gad:base:supplier:remove',
  status: 'gad:base:supplier:status'
} as const

function hasPermission(code: string): boolean {
  return checkPermi([code])
}

function errorMessage(error: unknown): string {
  const normalized = normalizeError(error)
  return normalized.traceId === undefined
    ? normalized.message
    : `${normalized.message}（追踪号 ${normalized.traceId}）`
}

// ---------------------------------------------------------------- 列表

const loading = ref(false)
const rows = ref<SupplierVO[]>([])
const total = ref(0)

const query = reactive<SupplierQuery>({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  status: '',
  supplierType: '',
  supplierLevel: ''
})

let listRequestSeq = 0

async function getList(): Promise<void> {
  if (!hasPermission(PERM.list)) {
    rows.value = []
    total.value = 0
    return
  }
  const seq = listRequestSeq + 1
  listRequestSeq = seq
  loading.value = true
  try {
    const result = await listSuppliers({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword?.trim() || undefined,
      status: query.status || undefined,
      supplierType: query.supplierType || undefined,
      supplierLevel: query.supplierLevel || undefined
    })
    if (seq !== listRequestSeq) return
    rows.value = result.rows
    total.value = result.total
  } catch (error) {
    if (seq !== listRequestSeq) return
    rows.value = []
    total.value = 0
    ElMessage.error(errorMessage(error))
  } finally {
    if (seq === listRequestSeq) loading.value = false
  }
}

function handleQuery(): void {
  query.pageNum = 1
  void getList()
}

function resetQuery(): void {
  query.keyword = ''
  query.status = ''
  query.supplierType = ''
  query.supplierLevel = ''
  query.pageNum = 1
  void getList()
}

function handlePageChange(page: number): void {
  query.pageNum = page
  void getList()
}

function handleSizeChange(size: number): void {
  query.pageSize = size
  query.pageNum = 1
  void getList()
}

// ---------------------------------------------------------------- 表单抽屉

const drawerVisible = ref(false)
const drawerMode = ref<'create' | 'edit' | 'view'>('create')
const drawerSupplierId = ref('')

function openCreate(): void {
  if (!hasPermission(PERM.add)) {
    ElMessage.warning('当前用户没有新增供应商的权限')
    return
  }
  drawerSupplierId.value = ''
  drawerMode.value = 'create'
  drawerVisible.value = true
}

function openView(row: SupplierVO): void {
  if (!hasPermission(PERM.query)) {
    ElMessage.warning('当前用户没有查看供应商详情的权限')
    return
  }
  drawerSupplierId.value = row.id
  drawerMode.value = 'view'
  drawerVisible.value = true
}

function openEdit(row: SupplierVO): void {
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning('当前用户没有修改供应商的权限')
    return
  }
  drawerSupplierId.value = row.id
  drawerMode.value = 'edit'
  drawerVisible.value = true
}

// ---------------------------------------------------------------- 状态变更

const statusVisible = ref(false)
const statusSubmitting = ref(false)
const statusRow = ref<SupplierVO | null>(null)
const statusTarget = ref<'ACTIVE' | 'DISABLED'>('DISABLED')
const statusReason = ref('')

function openStatus(row: SupplierVO): void {
  if (!hasPermission(PERM.status)) {
    ElMessage.warning('当前用户没有变更供应商状态的权限')
    return
  }
  statusRow.value = row
  statusTarget.value = row.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  statusReason.value = ''
  statusVisible.value = true
}

async function submitStatus(): Promise<void> {
  if (statusSubmitting.value || !statusRow.value) return
  const row = statusRow.value
  if (statusReason.value.trim().length > 500) {
    ElMessage.warning('变更原因最多 500 个字符')
    return
  }
  statusSubmitting.value = true
  try {
    await changeSupplierStatus(row.id, {
      targetStatus: statusTarget.value,
      reason: statusReason.value.trim() || null
    })
    ElMessage.success(statusTarget.value === 'DISABLED' ? '供应商已停用' : '供应商已启用')
    statusVisible.value = false
    await getList()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    statusSubmitting.value = false
  }
}

// ---------------------------------------------------------------- 删除

async function handleDelete(row: SupplierVO): Promise<void> {
  if (!hasPermission(PERM.remove)) {
    ElMessage.warning('当前用户没有删除供应商的权限')
    return
  }
  const ok = await ElMessageBox.confirm(
    `确认删除供应商「${row.supplierName || row.supplierCode || row.id}」？删除后将同时逻辑删除其联系人与银行账户；若存在业务引用将被阻断。`,
    '删除供应商',
    { type: 'warning' }
  ).catch(() => false)
  if (!ok) return
  try {
    await deleteSupplier(row.id)
    ElMessage.success('供应商已删除')
    await getList()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  }
}

onMounted(() => {
  void getList()
})
</script>

<template>
  <div class="supplier-page">
    <el-alert
      class="supplier-page__alert"
      type="info"
      :closable="false"
      show-icon
      title="GAD 独立供应商主档（不复用 ERP 供应商）：供应商编码由系统自动生成（ADM-SUP-000001）；联系人手机/邮箱默认脱敏，明文查看需独立权限并记录审计；银行账号加密存储、仅展示末四位；删除受业务引用保护并级联逻辑删除联系人与银行账户。"
    />

    <el-alert
      v-if="!hasPermission(PERM.list)"
      type="warning"
      :closable="false"
      show-icon
      title="当前用户没有查看供应商主档的权限（gad:base:supplier:list）。"
    />

    <template v-else>
      <el-form :inline="true" :model="query" class="supplier-page__filter" @submit.prevent>
        <el-form-item label="关键字">
          <el-input
            v-model="query.keyword"
            placeholder="编码 / 名称 / 简称 / 信用代码"
            clearable
            style="width: 220px"
            @keyup.enter="handleQuery"
          />
        </el-form-item>
        <el-form-item label="供应商类型">
          <el-select v-model="query.supplierType" placeholder="全部类型" clearable style="width: 130px">
            <el-option v-for="item in SUPPLIER_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="等级">
          <el-select v-model="query.supplierLevel" placeholder="全部等级" clearable style="width: 110px">
            <el-option v-for="item in SUPPLIER_LEVEL_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 110px">
            <el-option v-for="item in SUPPLIER_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <BzButton variant="primary" @click="handleQuery">查询</BzButton>
          <BzButton @click="resetQuery">重置</BzButton>
          <el-button v-if="hasPermission(PERM.add)" type="success" @click="openCreate">新增供应商</el-button>
          <BzButton @click="getList">刷新</BzButton>
        </el-form-item>
      </el-form>

      <el-table v-loading="loading" :data="rows" border stripe size="small" row-key="id">
        <el-table-column label="供应商编码" width="150">
          <template #default="{ row }">{{ row.supplierCode || '—' }}</template>
        </el-table-column>
        <el-table-column label="供应商名称" min-width="190" show-overflow-tooltip>
          <template #default="{ row }">
            <div>{{ row.supplierName || '—' }}</div>
            <div v-if="row.shortName" class="supplier-page__sub">{{ row.shortName }}</div>
          </template>
        </el-table-column>
        <el-table-column label="类型" width="100">
          <template #default="{ row }">{{ supplierTypeLabel(row.supplierType) }}</template>
        </el-table-column>
        <el-table-column label="等级" width="70" align="center">
          <template #default="{ row }">{{ row.supplierLevel || '—' }}</template>
        </el-table-column>
        <el-table-column label="统一社会信用代码" width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.creditCode || '—' }}</template>
        </el-table-column>
        <el-table-column label="注册资本" width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ formatMoney(row.registeredCapital, row.registeredCapitalCurrency) }}</template>
        </el-table-column>
        <el-table-column label="结算币种" width="85" align="center">
          <template #default="{ row }">{{ row.settlementCurrency || '—' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="85" align="center">
          <template #default="{ row }">
            <el-tag :type="supplierStatusTagType(row.status)" size="small">
              {{ supplierStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="165">
          <template #default="{ row }">{{ formatDateTime(row.updatedAt || row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button v-if="hasPermission(PERM.query)" link type="primary" size="small" @click="openView(row)">
              详情
            </el-button>
            <el-button v-if="hasPermission(PERM.edit)" link type="primary" size="small" @click="openEdit(row)">
              编辑
            </el-button>
            <el-button v-if="hasPermission(PERM.status)" link type="warning" size="small" @click="openStatus(row)">
              {{ row.status === 'ACTIVE' ? '停用' : '启用' }}
            </el-button>
            <el-button v-if="hasPermission(PERM.remove)" link type="danger" size="small" @click="handleDelete(row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="supplier-page__pagination">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </template>

    <el-dialog v-model="statusVisible" title="变更供应商状态" width="460px" append-to-body>
      <el-alert
        v-if="statusRow"
        class="supplier-page__status-alert"
        :type="statusTarget === 'DISABLED' ? 'warning' : 'success'"
        :closable="false"
        show-icon
        :title="`供应商：${statusRow.supplierName || '—'}（${statusRow.supplierCode || '—'}）`"
      />
      <el-form label-width="90px" @submit.prevent>
        <el-form-item label="目标状态">
          <el-select v-model="statusTarget" style="width: 100%">
            <el-option v-for="item in SUPPLIER_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="变更原因">
          <el-input
            v-model="statusReason"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="请输入状态变更原因（可选）"
          />
        </el-form-item>
      </el-form>
      <p v-if="statusTarget === 'DISABLED'" class="supplier-page__status-tip">
        停用后该供应商将不可用于 GAD 业务选择（如采购供应商关联、服务商等）。
      </p>
      <template #footer>
        <BzButton @click="statusVisible = false">取 消</BzButton>
        <BzButton variant="primary" :loading="statusSubmitting" @click="submitStatus">确认变更</BzButton>
      </template>
    </el-dialog>

    <SupplierFormDrawer
      v-model="drawerVisible"
      :mode="drawerMode"
      :supplier-id="drawerSupplierId"
      @saved="getList"
    />
  </div>
</template>

<style scoped>
.supplier-page__alert {
  margin-bottom: 12px;
}

.supplier-page__filter {
  margin-bottom: 12px;
}

.supplier-page__filter :deep(.el-form-item) {
  margin-bottom: 8px;
}

.supplier-page__sub {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.supplier-page__pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.supplier-page__status-alert {
  margin-bottom: 12px;
}

.supplier-page__status-tip {
  margin: 0;
  font-size: 12px;
  color: var(--el-color-warning);
}
</style>
