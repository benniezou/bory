<script setup lang="ts" name="SopStandard">
/**
 * SOP 标准中心（FE-01）——路由由后端 sys_menu 动态下发（component: sop/standard/index），本页不注册路由。
 *
 * 页内结构（分类/策略/培训后端已实现接口但未注册菜单，按任务口径做成页内 tab，见交付报告）：
 * - 标准档案：列表（12 字段口径 + 主档状态/版本状态分列 X09）+ §2.2 按钮矩阵（展示级）
 * - 分类目录 / 审核策略 / 培训记录：管理 tab
 *
 * 硬规则：按钮显隐只是体验，后端接口逐项校验权限 + 状态前置；前端不实现状态机判定（X01）。
 */
import type { SopCategory, SopMaster, SopStandardRow } from '@/api/sop/types'
import { changeStandardStatus, getStandard, listStandard } from '@/api/sop/standard'
import { listCategory } from '@/api/sop/category'
import { listUserOptions } from '@/api/system/access/user'
import { listDeptOptions } from '@/api/system/dept'
import { listRoleOptions } from '@/api/system/role'
import { rowActions } from '../shared'
import MasterFormDialog from './components/MasterFormDialog.vue'
import ContentEditorDrawer from './components/ContentEditorDrawer.vue'
import VersionPanelDrawer from './components/VersionPanelDrawer.vue'
import CategoryPanel from './components/CategoryPanel.vue'
import PolicyPanel from './components/PolicyPanel.vue'
import TrainingPanel from './components/TrainingPanel.vue'

const { proxy } = getCurrentInstance() as any
const { sop_master_status, sop_version_status, sop_risk_level } = useDict('sop_master_status', 'sop_version_status', 'sop_risk_level')

const activeTab = ref('standard')
const loading = ref(false)
const showSearch = ref(true)
const list = ref<SopStandardRow[]>([])
const total = ref(0)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  sopCode: undefined as string | undefined,
  sopName: undefined as string | undefined,
  categoryId: undefined as string | undefined,
  status: undefined as string | undefined,
  riskLevel: undefined as string | undefined,
  ownerUserId: undefined as string | undefined,
  versionStatus: undefined as string | undefined,
  effectiveFrom: undefined as string | undefined,
  effectiveTo: undefined as string | undefined,
})

/** 分类（树/映射两用） */
const categories = ref<SopCategory[]>([])
const userOptions = ref<Array<Record<string, any>>>([])
const deptOptions = ref<Array<Record<string, any>>>([])
const roleOptions = ref<Array<Record<string, any>>>([])
const deptMap = computed(() => {
  const map: Record<string, string> = {}
  deptOptions.value.forEach((d: Record<string, any>) => (map[String(d.deptId)] = d.deptName))
  return map
})
const userMap = computed(() => {
  const map: Record<string, string> = {}
  userOptions.value.forEach((u: Record<string, any>) => (map[String(u.userId)] = u.cnName || u.userName))
  return map
})

function loadRefs() {
  listCategory().then((res) => (categories.value = res.data || []))
  listUserOptions({ pageNum: 1, pageSize: 300 }).then((res) => (userOptions.value = (res as any).rows || []))
  listDeptOptions().then((res) => (deptOptions.value = res.data || []))
  listRoleOptions({ pageNum: 1, pageSize: 200 }).then((res) => (roleOptions.value = (res as any).rows || []))
}
loadRefs()

function getList() {
  loading.value = true
  listStandard({ ...query })
    .then((res) => {
      list.value = res.rows || []
      total.value = res.total || 0
    })
    .finally(() => (loading.value = false))
}
getList()

function handleQuery() {
  query.pageNum = 1
  getList()
}
function resetQuery() {
  proxy?.resetForm('queryRef')
  handleQuery()
}

// ===== 主档表单 =====
const masterVisible = ref(false)
const masterModel = ref<SopMaster>({})
function handleAdd() {
  masterModel.value = {}
  masterVisible.value = true
}
async function handleEditMaster(row: SopStandardRow) {
  const res = await getStandard(row.id!)
  masterModel.value = res.data || {}
  masterVisible.value = true
}

// ===== 内容编辑器 / 版本面板 =====
const contentVisible = ref(false)
const contentVersionId = ref<string>()
const versionVisible = ref(false)
const versionRow = ref<SopStandardRow>()
function openContent(versionId: string) {
  contentVersionId.value = versionId
  contentVisible.value = true
}
function openVersions(row: SopStandardRow) {
  versionRow.value = row
  versionVisible.value = true
}
/** 列表「提交审核」：先取草稿版本进入版本面板动作（策略预览/校验统一在面板） */
function handleSubmit(row: SopStandardRow) {
  openVersions(row)
}

// ===== 主档启停/归档（X09：不表达版本状态） =====
function handleMasterStatus(row: SopStandardRow, status: string) {
  const label = { DISABLED: '停用', ARCHIVED: '归档', ACTIVE: '启用' }[status]
  proxy?.$modal
    .confirm(`确认将主档「${row.sopCode}」${label}？主档状态与版本状态互不表达（X09）。`)
    .then(() => changeStandardStatus(row.id!, status))
    .then(() => {
      proxy?.$modal.msgSuccess('状态已更新')
      getList()
    })
    .catch(() => {})
}
</script>

<template>
  <div class="app-container">
    <el-tabs v-model="activeTab">
      <el-tab-pane label="标准档案" name="standard">
        <!-- 筛选区：主档状态与版本状态分列（X09）；版本状态/生效区间（相交语义）后端已支持（SopMaster 查询扩展字段） -->
        <el-form ref="queryRef" v-show="showSearch" :model="query" inline>
          <el-form-item label="编号" prop="sopCode">
            <el-input v-model="query.sopCode" placeholder="SOP 编号关键字" clearable style="width: 150px" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="名称" prop="sopName">
            <el-input v-model="query.sopName" placeholder="名称关键字" clearable style="width: 160px" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item label="分类" prop="categoryId">
            <span style="width: 200px; display: inline-block">
              <el-select v-model="query.categoryId" clearable filterable placeholder="全部" style="width: 100%">
                <el-option v-for="c in categories" :key="c.id" :label="c.categoryName" :value="c.id!" />
              </el-select>
            </span>
          </el-form-item>
          <el-form-item label="主档状态" prop="status">
            <el-select v-model="query.status" clearable placeholder="全部" style="width: 120px">
              <el-option v-for="d in sop_master_status" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="风险等级" prop="riskLevel">
            <el-select v-model="query.riskLevel" clearable placeholder="全部" style="width: 110px">
              <el-option v-for="d in sop_risk_level" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="责任人" prop="ownerUserId">
            <el-select v-model="query.ownerUserId" clearable filterable placeholder="全部" style="width: 150px">
              <el-option v-for="u in userOptions" :key="String(u.userId)" :label="u.cnName || u.userName" :value="String(u.userId)" />
            </el-select>
          </el-form-item>
          <el-form-item label="版本状态" prop="versionStatus">
            <el-select v-model="query.versionStatus" clearable placeholder="全部（X10 与主档状态分列）" style="width: 160px">
              <el-option v-for="d in sop_version_status" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="生效区间" prop="effectiveFrom">
            <el-date-picker
              v-model="query.effectiveFrom"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="起（含）"
              clearable
              style="width: 140px"
            />
            <span style="margin: 0 4px">—</span>
            <el-form-item prop="effectiveTo" style="margin-bottom: 0">
              <el-date-picker
                v-model="query.effectiveTo"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="止（不含）"
                clearable
                style="width: 140px"
              />
            </el-form-item>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>
        <el-alert type="info" :closable="false" show-icon style="margin-bottom: 8px" title="筛选口径：版本状态=当前最新版本（DRAFT…RETIRED，与主档状态分列 X10）；生效区间为「相交」语义——存在版本的 [effective_time, expire_time) 与所选 [from, to) 相交即命中（I2 左闭右开）。适用产品/工序摘要属跨域只读聚合（摘要口径待 FE-G10 冻结），列表暂不展示；主档编辑页按 sopId 只读展示适用关系。" />

        <el-row :gutter="10" class="mb8">
          <el-col :span="1.5">
            <el-button v-hasPermi="['sop:standard:add']" type="primary" plain icon="Plus" @click="handleAdd">新建 SOP</el-button>
          </el-col>
          <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
        </el-row>

        <el-table v-loading="loading" :data="list" border>
          <el-table-column label="SOP 编号" prop="sopCode" width="130" show-overflow-tooltip>
            <template #default="scope">
              <el-text type="primary">{{ scope.row.sopCode }}</el-text>
            </template>
          </el-table-column>
          <el-table-column label="SOP 名称" prop="sopName" min-width="150" show-overflow-tooltip />
          <el-table-column label="分类" prop="categoryName" width="110" show-overflow-tooltip>
            <template #default="scope">{{ scope.row.categoryName || '-' }}</template>
          </el-table-column>
          <el-table-column label="主档状态" width="95" align="center">
            <template #default="scope"><dict-tag :options="sop_master_status" :value="scope.row.status" /></template>
          </el-table-column>
          <el-table-column label="当前有效版本" width="105" align="center">
            <template #default="scope">{{ scope.row.currentVersionNo || '—' }}</template>
          </el-table-column>
          <el-table-column label="版本状态" width="100" align="center">
            <template #default="scope">
              <dict-tag v-if="scope.row.currentVersionStatus" :options="sop_version_status" :value="scope.row.currentVersionStatus" />
              <span v-else>—</span>
            </template>
          </el-table-column>
          <el-table-column label="风险" width="80" align="center">
            <template #default="scope"><dict-tag :options="sop_risk_level" :value="scope.row.riskLevel" /></template>
          </el-table-column>
          <el-table-column label="责任人" width="100" align="center">
            <template #default="scope">{{ userMap[String(scope.row.ownerUserId)] || scope.row.ownerUserId || '-' }}</template>
          </el-table-column>
          <el-table-column label="归口部门" width="120" show-overflow-tooltip>
            <template #default="scope">{{ deptMap[String(scope.row.ownerDeptId)] || scope.row.ownerDeptId || '-' }}</template>
          </el-table-column>
          <el-table-column label="关键作业" width="80" align="center">
            <template #default="scope">
              <el-tag v-if="scope.row.keyProcessFlag === 1" size="small" type="danger">关键</el-tag>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="更新人/更新时间" width="170" align="center">
            <template #default="scope">
              <!-- SopStandardVO 审计列 update_by/update_time；旧数据缺列时回落创建信息 -->
              <div class="cell-line">{{ scope.row.updateBy || scope.row.createBy || '-' }}</div>
              <div class="cell-line">{{ scope.row.updateTime || scope.row.gmtCreate || '-' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="300" align="center" fixed="right">
            <template #default="scope">
              <el-button v-hasPermi="['sop:standard:query']" link type="primary" @click="openVersions(scope.row)">版本管理</el-button>
              <el-button
                v-hasPermi="['sop:standard:edit']"
                link
                type="primary"
                :disabled="!rowActions(scope.row).canEditMaster"
                :title="!rowActions(scope.row).canEditMaster ? '仅草稿阶段可编辑主档（内容冻结后不可，X 矩阵）' : ''"
                @click="handleEditMaster(scope.row)"
              >编辑主档</el-button>
              <el-button
                v-hasPermi="['sop:standard:edit']"
                link
                type="primary"
                :disabled="!rowActions(scope.row).canEditContent"
                @click="openContent(scope.row.draftVersionId!)"
              >内容维护</el-button>
              <el-button
                v-hasPermi="['sop:standard:submit']"
                link
                type="success"
                :disabled="!rowActions(scope.row).canSubmit"
                @click="handleSubmit(scope.row)"
              >提交审核</el-button>
              <el-dropdown v-if="scope.row.status !== 'ARCHIVED'" v-hasPermi="['sop:standard:edit']" trigger="click" @command="(cmd: string) => handleMasterStatus(scope.row, cmd)">
                <el-button link type="warning" style="margin-left: 10px">启停<el-icon><arrow-down /></el-icon></el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item v-if="scope.row.status === 'ACTIVE'" command="DISABLED">停用</el-dropdown-item>
                    <el-dropdown-item v-if="scope.row.status === 'DISABLED'" command="ACTIVE">启用</el-dropdown-item>
                    <el-dropdown-item command="ARCHIVED">归档</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </template>
          </el-table-column>
        </el-table>

        <pagination v-show="total > 0" v-model:page="query.pageNum" v-model:limit="query.pageSize" :total="total" @pagination="getList" />
      </el-tab-pane>

      <el-tab-pane label="分类目录" name="category" lazy>
        <CategoryPanel />
      </el-tab-pane>
      <el-tab-pane label="审核策略" name="policy" lazy>
        <PolicyPanel :categories="categories" :user-options="userOptions" :role-options="roleOptions" />
      </el-tab-pane>
      <el-tab-pane label="培训记录" name="training" lazy>
        <TrainingPanel :user-options="userOptions" />
      </el-tab-pane>
    </el-tabs>

    <MasterFormDialog
      v-model="masterVisible"
      :master="masterModel"
      :categories="categories"
      :user-options="userOptions"
      :dept-options="deptOptions"
      @saved="getList"
    />
    <VersionPanelDrawer v-model="versionVisible" :row="versionRow" @edit-content="openContent" @changed="getList" />
    <ContentEditorDrawer v-model="contentVisible" :version-id="contentVersionId" />
  </div>
</template>

<style scoped>
.cell-line {
  font-size: 12px;
  line-height: 18px;
  white-space: nowrap;
}
</style>
