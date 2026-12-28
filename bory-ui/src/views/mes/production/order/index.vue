<script setup lang="ts" name="ProductionOrder">
/**
 * 生产工单列表页
 *
 * - 单据动线：建单(BOM展开)→下达锁料→领料→报工→完工入库，任一未领料节点可作废
 * - 工单号由编码中心发号，状态/齐套/完工数量均由服务端回写，页面不提供「改状态」入口
 * - 按钮显隐严格对齐后端状态守卫：修改/删除仅草稿，作废仅草稿/已下达
 */
import type { AjaxResult } from '@/types/api/common'
import type { MoReleaseResult, ProductionOrder, ProductionOrderQueryParams } from '@/types/api/mes/production/order/order'
import { cancelMo, delMo, linkMoProject, listMo, releaseMo, unlinkMoProject } from '@/api/mes/production/order/order'
import ProjectSelect from '@/views/plm/shared/ProjectSelect.vue'
import ProjectLinkDialog from '@/views/plm/shared/ProjectLinkDialog.vue'
import { checkPermi } from '@/utils/permission'
import MoFormDialog from './MoFormDialog.vue'
import MoDetailDrawer from './MoDetailDrawer.vue'
import MoPickDialog from './MoPickDialog.vue'
import MoCompleteDialog from './MoCompleteDialog.vue'

const { proxy } = getCurrentInstance()
const { erp_mo_status, erp_mo_reserve_status, erp_mo_type } = useDict('erp_mo_status', 'erp_mo_reserve_status', 'erp_mo_type')

const list = ref<ProductionOrder[]>([])
const loading = ref(false)
const showSearch = ref(true)
const total = ref(0)
const ids = ref<string[]>([])
const single = ref(true)
const multiple = ref(true)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  moNo: undefined,
  productCode: undefined,
  moType: undefined,
  moStatus: undefined,
  materialReserveStatus: undefined,
  workshopSiteId: undefined,
  projectId: undefined,
} as ProductionOrderQueryParams)

const formDialogRef = ref()
const detailDrawerRef = ref()
const pickDialogRef = ref()
const completeDialogRef = ref()

/* ---------- 项目关联（A04：与建单/改单入口分离，受控动作 + 留痕） ---------- */
const hasBindPermi = checkPermi(['production:order:project:bind'])
const hasRebindPermi = checkPermi(['production:order:project:rebind'])
const hasUnbindPermi = checkPermi(['production:order:project:unbind'])
const linkDialogVisible = ref(false)
const linkDialogMode = ref<'link' | 'unbind'>('link')
const linkDialogSubmitting = ref(false)
const linkTarget = ref<ProductionOrder>({})

function canLinkProject(row: ProductionOrder): boolean {
  return !row.projectId && hasBindPermi
}
function canRebindProject(row: ProductionOrder): boolean {
  return !!row.projectId && hasRebindPermi
}
function canUnbindProject(row: ProductionOrder): boolean {
  return !!row.projectId && hasUnbindPermi
}
function hasProjectOps(row: ProductionOrder): boolean {
  return canLinkProject(row) || canRebindProject(row) || canUnbindProject(row)
}

function openLinkDialog(row: ProductionOrder, mode: 'link' | 'unbind') {
  linkTarget.value = row
  linkDialogMode.value = mode
  linkDialogVisible.value = true
}

function submitProjectLink(payload: { projectId?: string; changeReason: string; approvalNo?: string }) {
  if (!linkTarget.value.id) return
  const row = linkTarget.value
  const doRequest = () => {
    linkDialogSubmitting.value = true
    const req =
      linkDialogMode.value === 'link'
        ? linkMoProject(row.id!, {
            projectId: payload.projectId!,
            changeReason: payload.changeReason,
            approvalNo: payload.approvalNo,
          })
        : unlinkMoProject(row.id!, payload.changeReason)
    req
      .then((res) => {
        proxy.$modal.msgSuccess(res.msg || (linkDialogMode.value === 'link' ? '关联变更完成' : '已解除项目关联'))
        linkDialogVisible.value = false
        getList()
      })
      .finally(() => {
        linkDialogSubmitting.value = false
      })
  }
  if (linkDialogMode.value === 'link' && row.projectId) {
    proxy.$modal
      .confirm(`改绑工单「${row.moNo}」的项目归属将级联更新其子工单树（最多 500 个节点），并逐单留痕，是否继续？`)
      .then(doRequest)
      .catch(() => {})
  } else {
    doRequest()
  }
}

/** 是否生产中及以后的可操作状态（领料/报工/完工入口） */
function inProduction(row: ProductionOrder): boolean {
  return row.moStatus === 'RELEASED' || row.moStatus === 'IN_PROGRESS' || row.moStatus === 'PARTIAL_COMPLETED'
}

function editable(row: ProductionOrder): boolean {
  return row.moStatus === 'DRAFT'
}

/** 作废仅草稿/已下达允许（后端守卫） */
function cancellable(row: ProductionOrder): boolean {
  return row.moStatus === 'DRAFT' || row.moStatus === 'RELEASED'
}

function getList() {
  loading.value = true
  listMo(query)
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

function handleSelectionChange(selection: ProductionOrder[]) {
  ids.value = selection.map((item: ProductionOrder) => item.id!)
  single.value = selection.length !== 1
  multiple.value = !selection.length
}

function handleAdd() {
  formDialogRef.value.open()
}

function handleUpdate(row: ProductionOrder) {
  formDialogRef.value.open(row.id)
}

function handleDetail(row: ProductionOrder) {
  detailDrawerRef.value.open(row.id)
}

function handleRelease(row: ProductionOrder) {
  proxy.$modal
    .confirm(`是否确认下达工单「${row.moNo}」？将按发料仓库先进先出锁料，缺口同步生成采购建议。`)
    .then(() => releaseMo(row.id!))
    .then((res: AjaxResult<MoReleaseResult>) => {
      const data = res.data || {}
      if (data.kitted) {
        proxy.$modal.msgSuccess(`下达成功，物料已齐套（锁定 ${data.totalReservedQty ?? 0}）`)
      } else {
        proxy.$modal.msgWarning(`下达完成：${data.shortageLineCount ?? 0} 行存在缺口，已生成采购建议`)
      }
      getList()
    })
    .catch(() => {})
}

function handlePick(row: ProductionOrder) {
  pickDialogRef.value.open(row.id)
}

function handleComplete(row: ProductionOrder) {
  completeDialogRef.value.open(row.id)
}

function handleCancel(row: ProductionOrder) {
  proxy.$modal
    .confirm(`是否确认作废工单「${row.moNo}」？将释放有效预占并忽略本单采购建议。`)
    .then(() => cancelMo(row.id!))
    .then(() => {
      proxy.$modal.msgSuccess('已作废')
      getList()
    })
    .catch(() => {})
}

function handleDelete(row: ProductionOrder) {
  const delIds = row.id ? [row.id] : ids.value
  proxy.$modal
    .confirm(`是否确认删除选中的 ${delIds.length} 张草稿工单？已下达的工单不允许删除。`)
    .then(() => delMo(delIds))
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
    <el-form :model="query" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px">
      <el-form-item label="工单号" prop="moNo">
        <el-input v-model="query.moNo" placeholder="请输入工单号" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="产品编码" prop="productCode">
        <el-input v-model="query.productCode" placeholder="请输入产品编码" clearable style="width: 160px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="工单类型" prop="moType">
        <el-select v-model="query.moType" placeholder="全部类型" clearable style="width: 130px">
          <el-option v-for="item in erp_mo_type" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="工单状态" prop="moStatus">
        <el-select v-model="query.moStatus" placeholder="全部状态" clearable style="width: 130px">
          <el-option v-for="item in erp_mo_status" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="齐套状态" prop="materialReserveStatus">
        <el-select v-model="query.materialReserveStatus" placeholder="全部齐套态" clearable style="width: 140px">
          <el-option v-for="item in erp_mo_reserve_status" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="生产车间" prop="workshopSiteId">
        <site-selector v-model="query.workshopSiteId" domain-code="PROD" usage-code="PRODUCTION" placeholder="全部车间" style="width: 180px" />
      </el-form-item>
      <el-form-item label="项目" prop="projectId">
        <div style="width: 180px">
          <ProjectSelect v-model="query.projectId" placeholder="全部项目" />
        </div>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['production:order:add']">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete({} as ProductionOrder)" v-hasPermi="['production:order:remove']">删除</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table v-loading="loading" :data="list" @row-dblclick="handleDetail" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="50" align="center" />
      <el-table-column label="工单号" prop="moNo" width="170" />
      <el-table-column label="产品" min-width="200" show-overflow-tooltip>
        <template #default="scope">
          <span>{{ scope.row.productCode }}</span>
          <span class="mo-product-name">{{ scope.row.productName }}</span>
        </template>
      </el-table-column>
      <el-table-column label="类型" width="90" align="center">
        <template #default="scope">
          <dict-tag :options="erp_mo_type" :value="scope.row.moType" />
        </template>
      </el-table-column>
      <el-table-column label="计划数量" prop="planQty" width="100" align="right" />
      <el-table-column label="完工数量" prop="completedQty" width="100" align="right" />
      <el-table-column label="车间" prop="workshopSiteName" width="120" show-overflow-tooltip />
      <el-table-column label="项目" width="120" align="center">
        <template #default="scope">{{ scope.row.projectId || '-' }}</template>
      </el-table-column>
      <el-table-column label="工单状态" width="110" align="center">
        <template #default="scope">
          <dict-tag :options="erp_mo_status" :value="scope.row.moStatus" />
        </template>
      </el-table-column>
      <el-table-column label="齐套状态" width="110" align="center">
        <template #default="scope">
          <dict-tag :options="erp_mo_reserve_status" :value="scope.row.materialReserveStatus" />
        </template>
      </el-table-column>
      <el-table-column label="计划开工" prop="planStartDate" width="110" align="center" />
      <el-table-column label="计划完工" prop="planEndDate" width="110" align="center" />
      <el-table-column label="操作" align="center" width="360" fixed="right" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="View" @click="handleDetail(scope.row)" v-hasPermi="['production:order:query']">详情</el-button>
          <el-dropdown v-if="hasProjectOps(scope.row)" trigger="click" class="mo-more">
            <el-button link type="primary" icon="Link">项目</el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-if="canLinkProject(scope.row)" icon="Link" @click="openLinkDialog(scope.row, 'link')">
                  关联项目
                </el-dropdown-item>
                <el-dropdown-item v-if="canRebindProject(scope.row)" icon="Connection" @click="openLinkDialog(scope.row, 'link')">
                  改绑项目
                </el-dropdown-item>
                <el-dropdown-item v-if="canUnbindProject(scope.row)" icon="Unlock" @click="openLinkDialog(scope.row, 'unbind')">
                  解绑项目
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <el-button
            v-if="editable(scope.row)"
            link
            type="primary"
            icon="Edit"
            @click="handleUpdate(scope.row)"
            v-hasPermi="['production:order:edit']"
          >
            修改
          </el-button>
          <el-button
            v-if="scope.row.moStatus === 'DRAFT' || inProduction(scope.row)"
            link
            type="success"
            icon="Promotion"
            @click="handleRelease(scope.row)"
            v-hasPermi="['production:order:release']"
          >
            下达
          </el-button>
          <el-button
            v-if="inProduction(scope.row)"
            link
            type="warning"
            icon="Box"
            @click="handlePick(scope.row)"
            v-hasPermi="['production:order:pick']"
          >
            领料
          </el-button>
          <el-button
            v-if="inProduction(scope.row)"
            link
            type="primary"
            icon="Finished"
            @click="handleComplete(scope.row)"
            v-hasPermi="['production:order:complete']"
          >
            完工
          </el-button>
          <el-button
            v-if="cancellable(scope.row)"
            link
            type="danger"
            icon="CircleClose"
            @click="handleCancel(scope.row)"
            v-hasPermi="['production:order:cancel']"
          >
            作废
          </el-button>
          <el-button
            v-if="editable(scope.row)"
            link
            type="danger"
            icon="Delete"
            @click="handleDelete(scope.row)"
            v-hasPermi="['production:order:remove']"
          >
            删除
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="query.pageNum" v-model:limit="query.pageSize" @pagination="getList" />

    <MoFormDialog ref="formDialogRef" @success="getList" />
    <MoDetailDrawer ref="detailDrawerRef" @success="getList" />
    <MoPickDialog ref="pickDialogRef" @success="getList" />
    <MoCompleteDialog ref="completeDialogRef" @success="getList" />

    <ProjectLinkDialog
      v-model="linkDialogVisible"
      :mode="linkDialogMode"
      biz-name="生产工单"
      :biz-no="linkTarget.moNo || ''"
      :current-project-id="linkTarget.projectId"
      :submitting="linkDialogSubmitting"
      @confirm="submitProjectLink"
    />
  </div>
</template>

<style scoped>
.mo-product-name {
  margin-left: 8px;
  color: var(--el-text-color-secondary);
}
.mo-more {
  margin-left: 8px;
  vertical-align: middle;
}
</style>
