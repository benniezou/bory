<script setup lang="ts" name="PurchaseRequisition">
/**
 * 采购申请列表页
 *
 * - 状态机：草稿/已驳回可改可删；审批通过（audit=2）后按剩余可转量转草稿订单
 * - 转单不回写订单审批状态，订单仍需单独审批生效
 * - 明细中的物料/单位/供应商展示字段由后端回填，页面不出现裸 ID
 */
import type { PurchaseRequisition, PurchaseRequisitionQueryParams } from '@/types/api/erp/purchase/order/requisition'
import { approveRequisition, delRequisition, listRequisition } from '@/api/erp/purchase/order/requisition'
import RequisitionFormDialog from './RequisitionFormDialog.vue'
import RequisitionDetailDrawer from './RequisitionDetailDrawer.vue'
import ConvertDialog from './ConvertDialog.vue'

const { proxy } = getCurrentInstance()
const { erp_pr_source_type, erp_doc_audit_status, erp_pr_status } = useDict(
  'erp_pr_source_type',
  'erp_doc_audit_status',
  'erp_pr_status',
)

const list = ref<PurchaseRequisition[]>([])
const loading = ref(false)
const showSearch = ref(true)
const total = ref(0)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  prNo: undefined,
  sourceType: undefined,
  auditStatus: undefined,
  prStatus: undefined,
} as PurchaseRequisitionQueryParams)

const formDialogRef = ref()
const detailDrawerRef = ref()
const convertDialogRef = ref()

/** 草稿或已驳回才允许编辑/删除 */
function editable(row: PurchaseRequisition): boolean {
  return row.auditStatus === '0' || row.auditStatus === '3'
}

/** 审批通过且未关闭才允许转单 */
function convertible(row: PurchaseRequisition): boolean {
  return row.auditStatus === '2' && row.prStatus !== '3'
}

function getList() {
  loading.value = true
  listRequisition(query)
    .then((res) => {
      list.value = res.rows
      total.value = res.total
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

function handleAdd() {
  formDialogRef.value.open()
}

function handleUpdate(row: PurchaseRequisition) {
  formDialogRef.value.open(row)
}

function handleDetail(row: PurchaseRequisition) {
  detailDrawerRef.value.open(row.id)
}

function handleConvert(row: PurchaseRequisition) {
  convertDialogRef.value.open(row)
}

function handleApprove(row: PurchaseRequisition) {
  proxy.$modal
    .confirm(`是否确认审批通过采购申请「${row.prNo}」？通过后即可按其剩余量转采购订单。`)
    .then(() => {
      return approveRequisition(row.id!)
    })
    .then(() => {
      proxy.$modal.msgSuccess('审批通过')
      getList()
    })
    .catch(() => {})
}

function handleDelete(row: PurchaseRequisition) {
  proxy.$modal
    .confirm(`是否确认删除采购申请「${row.prNo}」？已发生转单的申请不允许删除。`)
    .then(() => {
      return delRequisition(row.id!)
    })
    .then(() => {
      proxy.$modal.msgSuccess('删除成功')
      getList()
    })
    .catch(() => {})
}

getList()
</script>

<template>
  <div class="app-container">
    <el-form :model="query" ref="queryRef" :inline="true" class="requisition-filter" v-show="showSearch" label-width="80px">
      <el-form-item label="申请单号" prop="prNo">
        <el-input v-model="query.prNo" placeholder="请输入申请单号" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="来源类型" prop="sourceType">
        <el-select v-model="query.sourceType" placeholder="来源类型" clearable style="width: 140px">
          <el-option v-for="item in erp_pr_source_type" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="审批状态" prop="auditStatus">
        <el-select v-model="query.auditStatus" placeholder="审批状态" clearable style="width: 130px">
          <el-option v-for="item in erp_doc_audit_status" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="单据状态" prop="prStatus">
        <el-select v-model="query.prStatus" placeholder="单据状态" clearable style="width: 130px">
          <el-option v-for="item in erp_pr_status" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item class="requisition-filter__actions">
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['purchase:requisition:add']">新增</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table v-loading="loading" :data="list" @row-dblclick="handleDetail">
      <el-table-column label="申请单号" prop="prNo" width="150" class-name="requisition-col-no" />
      <el-table-column label="申请日期" prop="applyDate" width="110" align="center" />
      <el-table-column label="期望到货" prop="requiredDate" width="110" align="center" />
      <el-table-column label="来源类型" width="105" align="center">
        <template #default="scope">
          <dict-tag :options="erp_pr_source_type" :value="scope.row.sourceType" />
        </template>
      </el-table-column>
      <el-table-column label="来源单据号" prop="sourceRefNo" width="150" show-overflow-tooltip>
        <template #default="scope">{{ scope.row.sourceRefNo || '-' }}</template>
      </el-table-column>
      <el-table-column label="审批状态" width="96" align="center">
        <template #default="scope">
          <dict-tag :options="erp_doc_audit_status" :value="scope.row.auditStatus" />
        </template>
      </el-table-column>
      <el-table-column label="单据状态" width="96" align="center">
        <template #default="scope">
          <dict-tag :options="erp_pr_status" :value="scope.row.prStatus" />
        </template>
      </el-table-column>
      <el-table-column label="备注" prop="remark" min-width="180" show-overflow-tooltip>
        <template #default="scope">{{ scope.row.remark || '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" align="center" width="220" fixed="right" class-name="small-padding fixed-width requisition-col-actions">
        <template #default="scope">
          <el-button link type="primary" icon="View" @click="handleDetail(scope.row)" v-hasPermi="['purchase:requisition:query']">详情</el-button>
          <el-button
            v-if="editable(scope.row)"
            link
            type="primary"
            icon="Edit"
            @click="handleUpdate(scope.row)"
            v-hasPermi="['purchase:requisition:edit']"
          >
            修改
          </el-button>
          <el-button
            v-if="editable(scope.row)"
            link
            type="success"
            icon="Select"
            @click="handleApprove(scope.row)"
            v-hasPermi="['purchase:requisition:approve']"
          >
            审批
          </el-button>
          <el-button
            v-if="convertible(scope.row)"
            link
            type="warning"
            icon="ShoppingCart"
            @click="handleConvert(scope.row)"
            v-hasPermi="['purchase:requisition:convert']"
          >
            转订单
          </el-button>
          <el-button
            v-if="editable(scope.row)"
            link
            type="danger"
            icon="Delete"
            @click="handleDelete(scope.row)"
            v-hasPermi="['purchase:requisition:remove']"
          >
            删除
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="query.pageNum" v-model:limit="query.pageSize" @pagination="getList" />

    <RequisitionFormDialog ref="formDialogRef" @success="getList" />
    <RequisitionDetailDrawer ref="detailDrawerRef" />
    <ConvertDialog ref="convertDialogRef" @success="getList" />
  </div>
</template>

<style scoped lang="scss">
@use '@/assets/styles/tokens.scss' as t;

.app-container > .requisition-filter.el-form--inline {
  grid-template-columns: repeat(4, minmax(160px, 1fr)) auto;
  align-items: center;
  gap: 8px 12px;

  > .el-form-item.requisition-filter__actions {
    grid-column: auto;
    justify-content: flex-end;
    justify-self: end;
    flex-shrink: 0;
    margin-top: 0;
    white-space: nowrap;

    :deep(.el-form-item__content) {
      flex: 0 0 auto;
      flex-wrap: nowrap;
      justify-content: flex-end;
      gap: 8px;
    }

    :deep(.el-button) {
      margin-left: 0;
      height: t.$h-compact;
      padding: 0 14px;
      font-size: t.$font-sm;
    }
  }
}

@media (max-width: 1080px) {
  .app-container > .requisition-filter.el-form--inline {
    grid-template-columns: repeat(3, minmax(0, 1fr));

    > .el-form-item.requisition-filter__actions {
      grid-column: 1 / -1;
    }
  }
}

@media (max-width: 760px) {
  .app-container > .requisition-filter.el-form--inline {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.app-container > .el-table {
  :deep(.requisition-col-no .cell) {
    font-variant-numeric: tabular-nums;
  }

  :deep(.requisition-col-actions .cell) {
    white-space: nowrap;
  }

  :deep(.requisition-col-actions .cell .el-button + .el-button) {
    margin-left: 10px;
  }
}
</style>
