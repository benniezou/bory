<script setup name="GadAffairSealApplication" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import GadRefInput from '@/components/gad/common/GadRefInput.vue'
import GadRefLabel from '@/components/gad/common/GadRefLabel.vue'
import SealHistoryTable from '@/components/gad/affair/seal/SealHistoryTable.vue'
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'

import {
  cancelSealApplication,
  completeSealApplicationUse,
  getSealApplicationHistory,
  listSealApplications,
  registerSealApplication,
  startSealApplicationUse
} from '@/api/gad/affair/seal-application'
import { listSeals } from '@/api/gad/affair/seal'
import {
  SEAL_APPLICATION_CANCELLABLE_STATUSES,
  SEAL_APPLICATION_STATUS_OPTIONS,
  sealApplicationStatusLabel,
  sealApplicationStatusTagType,
  type SealApplicationActionPayload,
  type SealApplicationVO
} from '@/types/gad/affair/seal-application'
import type { SealHistoryVO, SealVO } from '@/types/gad/affair/seal'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { formatDateTime } from '@/utils/gad/common/display'
import { checkPermi } from '@/utils/permission'

import SealApplicationDrawer from './components/SealApplicationDrawer.vue'
import SealUsagePanel from './components/SealUsagePanel.vue'

/** GAD-09 行政事务 - 用印申请与实际用印记录页面（V2.1，无审批工作流）。 */
const PERM = {
  list: 'gad:affair:sealapp:list',
  query: 'gad:affair:sealapp:query',
  add: 'gad:affair:sealapp:add',
  edit: 'gad:affair:sealapp:edit',
  register: 'gad:affair:sealapp:register',
  start: 'gad:affair:sealapp:start',
  complete: 'gad:affair:sealapp:complete',
  cancel: 'gad:affair:sealapp:cancel',
  usage: 'gad:affair:sealapp:usage',
  sealList: 'gad:affair:seal:list'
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

const activeTab = ref<'applications' | 'usages'>('applications')

// ---------------------------------------------------------------- 印章下拉

const sealOptions = ref<SealVO[]>([])

async function loadSealOptions(): Promise<void> {
  if (!hasPermission(PERM.sealList)) {
    sealOptions.value = []
    return
  }
  try {
    const result = await listSeals({ pageNum: 1, pageSize: 200 })
    sealOptions.value = result.rows
  } catch {
    sealOptions.value = []
  }
}

function sealOptionLabel(item: SealVO): string {
  return `${item.sealName || item.sealCode || item.id}（${item.sealCode || '—'}）`
}

// ---------------------------------------------------------------- 申请列表

const loading = ref(false)
const rows = ref<SealApplicationVO[]>([])
const total = ref(0)
const useTimeRange = ref<string[] | null>([])

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  applicationStatus: '',
  sealId: '',
  applicantEmployeeId: '',
  departmentId: '',
  keyword: ''
})

let listSeq = 0

async function getList(): Promise<void> {
  if (!hasPermission(PERM.list)) {
    rows.value = []
    total.value = 0
    return
  }
  const seq = ++listSeq
  loading.value = true
  try {
    const range = useTimeRange.value ?? []
    const result = await listSealApplications({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      applicationStatus: query.applicationStatus || undefined,
      sealId: query.sealId || undefined,
      applicantEmployeeId: query.applicantEmployeeId || undefined,
      departmentId: query.departmentId || undefined,
      keyword: query.keyword.trim() || undefined,
      useTimeFrom: range[0] || undefined,
      useTimeTo: range[1] || undefined
    })
    if (seq !== listSeq) return
    rows.value = result.rows
    total.value = result.total
  } catch (error) {
    if (seq !== listSeq) return
    rows.value = []
    total.value = 0
    ElMessage.error(errorMessage(error))
  } finally {
    if (seq === listSeq) loading.value = false
  }
}

function handleQuery(): void {
  query.pageNum = 1
  void getList()
}

function resetQuery(): void {
  query.applicationStatus = ''
  query.sealId = ''
  query.applicantEmployeeId = ''
  query.departmentId = ''
  query.keyword = ''
  useTimeRange.value = []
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

// ---------------------------------------------------------------- 申请动作

type ApplyAction = 'register' | 'start' | 'complete' | 'cancel'

const actionLoadingKey = ref('')

const applyActionLabels: Record<ApplyAction, string> = {
  register: '登记申请',
  start: '开始用印',
  complete: '完成用印',
  cancel: '取消申请'
}

async function runApplyAction(action: ApplyAction, row: SealApplicationVO): Promise<void> {
  if (!hasPermission(PERM[action])) {
    ElMessage.warning(`当前用户没有${applyActionLabels[action]}的权限`)
    return
  }
  if (actionLoadingKey.value) return
  let reason = ''
  const label = applyActionLabels[action]
  try {
    const result = await ElMessageBox.prompt(`请输入${label}说明`, label, {
      confirmButtonText: '确认' + label,
      cancelButtonText: '取消',
      inputType: 'textarea',
      inputPlaceholder: action === 'cancel' ? '请填写取消原因' : '可选，最多 500 字',
      inputValidator: (value: string) => {
        if (action === 'cancel' && (!value || !value.trim())) return '请填写取消原因'
        if (value && value.length > 500) return '说明不能超过 500 字'
        return true
      }
    })
    reason = (result.value || '').trim()
  } catch {
    return
  }
  actionLoadingKey.value = `${action}-${row.id}`
  try {
    const payload: SealApplicationActionPayload = { reason: reason || null }
    if (action === 'register') {
      await registerSealApplication(row.id, payload)
    } else if (action === 'start') {
      await startSealApplicationUse(row.id, payload)
    } else if (action === 'complete') {
      await completeSealApplicationUse(row.id, payload)
    } else {
      await cancelSealApplication(row.id, payload)
    }
    ElMessage.success(`${label}成功`)
    await getList()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    actionLoadingKey.value = ''
  }
}

// ---------------------------------------------------------------- 申请状态历史

const historyVisible = ref(false)
const historyLoading = ref(false)
const historyRows = ref<SealHistoryVO[]>([])
const historyTitle = ref('用印申请状态历史')

async function openHistory(row: SealApplicationVO): Promise<void> {
  if (!hasPermission(PERM.query)) {
    ElMessage.warning('当前用户没有查看用印申请状态的权限')
    return
  }
  historyTitle.value = row.applicationNo
    ? `用印申请状态历史 - ${row.applicationNo}`
    : '用印申请状态历史'
  historyRows.value = []
  historyVisible.value = true
  historyLoading.value = true
  try {
    historyRows.value = await getSealApplicationHistory(row.id)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    historyLoading.value = false
  }
}

// ---------------------------------------------------------------- 申请详情 / 新增 / 编辑抽屉

const drawerVisible = ref(false)
const drawerId = ref<string | null>(null)
const drawerMode = ref<'create' | 'edit' | 'view'>('view')

function openCreateDrawer(): void {
  if (!hasPermission(PERM.add)) {
    ElMessage.warning('当前用户没有新增用印申请的权限')
    return
  }
  drawerId.value = null
  drawerMode.value = 'create'
  drawerVisible.value = true
}

function openDrawer(row: SealApplicationVO, mode: 'view' | 'edit'): void {
  if (mode === 'view' && !hasPermission(PERM.query)) {
    ElMessage.warning('当前用户没有查看用印申请详情的权限')
    return
  }
  if (mode === 'edit' && (!hasPermission(PERM.edit) || row.applicationStatus !== 'DRAFT')) {
    ElMessage.warning('仅草稿状态的用印申请可编辑')
    return
  }
  drawerId.value = row.id
  drawerMode.value = mode
  drawerVisible.value = true
}

async function handleDrawerUpdated(): Promise<void> {
  await getList()
}

onMounted(() => {
  void loadSealOptions()
  void getList()
})
</script>

<template>
  <div class="seal-app-page">
    <el-tabs v-model="activeTab" class="seal-app-page__tabs">
      <el-tab-pane label="用印申请" name="applications">
        <el-alert
          class="seal-app-page__alert"
          type="info"
          :closable="false"
          show-icon
          title="用印申请仅做业务状态管理（草稿 → 待用印 → 用印中 → 已完成，可取消），无审批流程；印章编号与申请编号均由系统自动生成，一申请仅对应一枚印章并支持多行文件明细。"
        />

        <el-form :inline="true" :model="query" class="seal-app-page__filter" @submit.prevent>
          <el-form-item label="状态">
            <el-select v-model="query.applicationStatus" placeholder="全部状态" clearable style="width: 120px">
              <el-option
                v-for="item in SEAL_APPLICATION_STATUS_OPTIONS"
                :key="item.value"
                :label="item.label"
                :value="item.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="印章">
            <el-select v-model="query.sealId" placeholder="全部印章" clearable filterable style="width: 190px">
              <el-option
                v-for="item in sealOptions"
                :key="item.id"
                :label="sealOptionLabel(item)"
                :value="item.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="申请人">
            <div style="width: 180px">
              <GadRefInput v-model="query.applicantEmployeeId" kind="employee" clearable placeholder="请选择申请人" />
            </div>
          </el-form-item>
          <el-form-item label="申请部门">
            <div style="width: 180px">
              <GadRefInput v-model="query.departmentId" kind="department" clearable placeholder="请选择申请部门" />
            </div>
          </el-form-item>
          <el-form-item label="用印时间">
            <el-date-picker
              v-model="useTimeRange"
              type="datetimerange"
              value-format="YYYY-MM-DD HH:mm:ss"
              format="YYYY-MM-DD HH:mm:ss"
              start-placeholder="开始时间"
              end-placeholder="结束时间"
              style="width: 340px"
            />
          </el-form-item>
          <el-form-item label="关键字">
            <el-input
              v-model="query.keyword"
              placeholder="申请编号/事由"
              clearable
              style="width: 160px"
              @keyup.enter="handleQuery"
            />
          </el-form-item>
          <el-form-item>
            <BzButton variant="primary" :loading="loading" @click="handleQuery">查询</BzButton>
            <BzButton @click="resetQuery">重置</BzButton>
            <el-button v-if="hasPermission(PERM.add)" type="success" @click="openCreateDrawer">
              新增申请
            </el-button>
          </el-form-item>
        </el-form>

        <el-table v-loading="loading" :data="rows" border stripe size="small">
          <el-table-column label="申请编号" prop="applicationNo" width="150" />
          <el-table-column label="印章" min-width="170" show-overflow-tooltip>
            <template #default="{ row }">
              <div>{{ row.sealName || '—' }}</div>
              <div class="seal-app-page__sub">{{ row.sealCode || '' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="申请人" width="120">
            <template #default="{ row }">
              <GadRefLabel kind="employee" :value="row.applicantEmployeeId" />
            </template>
          </el-table-column>
          <el-table-column label="申请部门" width="140">
            <template #default="{ row }">
              <GadRefLabel kind="department" :value="row.departmentId" />
            </template>
          </el-table-column>
          <el-table-column label="用印时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.useTime) }}</template>
          </el-table-column>
          <el-table-column label="用印事由" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ row.reason || '—' }}</template>
          </el-table-column>
          <el-table-column label="明细数" width="80" align="center">
            <template #default="{ row }">{{ row.detailCount ?? 0 }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="sealApplicationStatusTagType(row.applicationStatus)" size="small">
                {{ sealApplicationStatusLabel(row.applicationStatus) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="更新时间" width="160">
            <template #default="{ row }">{{ formatDateTime(row.updatedAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="360" fixed="right">
            <template #default="{ row }">
              <el-button
                v-if="hasPermission(PERM.query)"
                link
                type="primary"
                size="small"
                @click="openDrawer(row, 'view')"
              >
                查看
              </el-button>
              <el-button
                v-if="hasPermission(PERM.edit) && row.applicationStatus === 'DRAFT'"
                link
                type="primary"
                size="small"
                @click="openDrawer(row, 'edit')"
              >
                编辑
              </el-button>
              <el-button
                v-if="hasPermission(PERM.register) && row.applicationStatus === 'DRAFT'"
                link
                type="warning"
                size="small"
                :loading="actionLoadingKey === 'register-' + row.id"
                @click="runApplyAction('register', row)"
              >
                登记申请
              </el-button>
              <el-button
                v-if="hasPermission(PERM.start) && row.applicationStatus === 'PENDING_USE'"
                link
                type="warning"
                size="small"
                :loading="actionLoadingKey === 'start-' + row.id"
                @click="runApplyAction('start', row)"
              >
                开始用印
              </el-button>
              <el-button
                v-if="hasPermission(PERM.complete) && row.applicationStatus === 'IN_USE'"
                link
                type="success"
                size="small"
                :loading="actionLoadingKey === 'complete-' + row.id"
                @click="runApplyAction('complete', row)"
              >
                完成用印
              </el-button>
              <el-button
                v-if="
                  hasPermission(PERM.cancel) &&
                  SEAL_APPLICATION_CANCELLABLE_STATUSES.includes(row.applicationStatus || '')
                "
                link
                type="danger"
                size="small"
                :loading="actionLoadingKey === 'cancel-' + row.id"
                @click="runApplyAction('cancel', row)"
              >
                取消
              </el-button>
              <el-button
                v-if="hasPermission(PERM.query)"
                link
                type="primary"
                size="small"
                @click="openHistory(row)"
              >
                历史
              </el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="seal-app-page__pagination">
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
      </el-tab-pane>

      <el-tab-pane label="实际用印记录" name="usages" lazy>
        <SealUsagePanel />
      </el-tab-pane>
    </el-tabs>

    <SealApplicationDrawer
      v-model="drawerVisible"
      :application-id="drawerId"
      :mode="drawerMode"
      @updated="handleDrawerUpdated"
    />

    <el-dialog v-model="historyVisible" :title="historyTitle" width="880px" append-to-body>
      <SealHistoryTable :rows="historyRows" :loading="historyLoading" />
    </el-dialog>
  </div>
</template>

<style scoped>
.seal-app-page__tabs {
  margin-top: 4px;
}

.seal-app-page__alert {
  margin-bottom: 12px;
}

.seal-app-page__filter {
  margin-bottom: 12px;
}

.seal-app-page__filter :deep(.el-form-item) {
  margin-bottom: 8px;
}

.seal-app-page__sub {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.seal-app-page__pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
</style>
