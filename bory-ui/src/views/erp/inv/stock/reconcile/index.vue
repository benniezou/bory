<script setup lang="ts" name="InvReconcile">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * 库存台账对账只读复核
 *
 * - 只读展示 erp_reconcile_audit 最新/指定日期的审计主档与报告快照
 * - 报告快照缺失（RUNNING 或损坏 JSON）时提示不可复核，不推断差异
 * - ReconcileReport 的 items（差异明细）与 errors（失败仓库）分表展示
 * - 按有效 warehouseId 触发「单仓重算」，沿用审计记录窗口，不写审计、不触发告警
 */
import type {
  ReconcileAuditDetail,
  ReconcileDiffItem,
  ReconcileReport,
  WarehouseReconcileError,
  WarehouseRecheckResult
} from '@/types/api/erp/inv/stock/reconcile'
import {
  getLatestReconcileAudit,
  getReconcileAuditByDate,
  recheckReconcileWarehouse
} from '@/api/erp/inv/stock/reconcile'
import useTagsViewStore, { makeListKey } from '@/store/modules/tagsView'
import { createRequestGuard, isRequestAborted } from '@/utils/requestGuard'
import {
  resolveRequestGuidance,
  type RequestErrorGuidance,
  type RequestGuidanceAction
} from '@/utils/requestGuidance'
import RequestErrorGuidanceView from '@/components/RequestErrorGuidance.vue'

type TagType = 'success' | 'warning' | 'danger' | 'info'

const { proxy } = getCurrentInstance()
const tagsViewStore = useTagsViewStore()
const INV_RECONCILE_VIEW_KEY = makeListKey('INV_RECONCILE')

const audit = ref<ReconcileAuditDetail | null>(null)
const loading = ref(false)
const loadError = ref<RequestErrorGuidance | null>(null)
const selectedDate = ref('')
const activeMode = ref<'latest' | 'date'>('latest')
const loadGuard = createRequestGuard()

const recheckDialogVisible = ref(false)
const recheckLoading = ref(false)
const recheckError = ref<RequestErrorGuidance | null>(null)
const recheckResult = ref<WarehouseRecheckResult | null>(null)
const recheckRequest = ref<{ reconcileDate: string; warehouseId: string | number } | null>(null)
const recheckingWarehouseId = ref('')
const recheckGuard = createRequestGuard()

const report = computed<ReconcileReport | null>(() => audit.value?.report ?? null)
const diffItems = computed<ReconcileDiffItem[]>(() => report.value?.items ?? [])
const failedWarehouses = computed<WarehouseReconcileError[]>(() => report.value?.errors ?? [])

function statusMeta(status?: string | null): { label: string; type: TagType } {
  switch (status) {
    case 'SUCCESS':
      return { label: '成功', type: 'success' }
    case 'PARTIAL_FAILED':
      return { label: '部分失败', type: 'warning' }
    case 'FAILED':
      return { label: '失败', type: 'danger' }
    case 'RUNNING':
      return { label: '执行中', type: 'info' }
    default:
      return { label: status || '未知', type: 'info' }
  }
}

function diffTypeMeta(diffType?: string | null): { label: string; type: TagType } {
  switch (diffType) {
    case 'BALANCE_MISMATCH':
      return { label: '余额与流水不一致', type: 'danger' }
    case 'REVERSAL_UNBALANCED':
      return { label: '红冲配对异常', type: 'warning' }
    case 'DUPLICATE_LEDGER':
      return { label: '重复流水', type: 'danger' }
    case 'WAREHOUSE_ANOMALY':
      return { label: '仓库维度异常', type: 'warning' }
    default:
      return { label: diffType || '未知差异', type: 'info' }
  }
}

function windowTypeLabel(windowType?: string | null): string {
  if (!windowType) return '-'
  return windowType === 'DAILY' ? '日对账' : windowType
}

/** 数量保留四位小数（覆盖 0.0001 的差异阈值） */
function fmtQty(value?: string | number | null): string {
  if (value === null || value === undefined || value === '') return '-'
  const num = Number(value)
  if (!Number.isFinite(num)) return String(value)
  return num.toFixed(4)
}

function formatTime(value?: string | null): string {
  if (!value) return '-'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

/** 仅接受正整数仓库ID（Long 以字符串传输，避免 Number 精度丢失） */
function warehouseIdValid(id?: string | number | null): boolean {
  if (id === null || id === undefined || id === '') return false
  const text = String(id).trim()
  if (!/^\d+$/.test(text)) return false
  return /[1-9]/.test(text)
}

function warehouseIdText(id?: string | number | null): string {
  if (id === null || id === undefined || id === '') return '-'
  return String(id)
}

function toGuidance(error: unknown, docLabel: string): RequestErrorGuidance {
  const guidance = resolveRequestGuidance(error, { docLabel })
  return { ...guidance, traceId: guidance.traceId }
}

function loadLatest() {
  const token = loadGuard.begin()
  activeMode.value = 'latest'
  loading.value = true
  loadError.value = null
  getLatestReconcileAudit(token.signal)
    .then((res) => {
      if (!loadGuard.isCurrent(token)) return
      const detail = res.data ?? null
      audit.value = detail
      if (detail?.reconcileDate) selectedDate.value = detail.reconcileDate
    })
    .catch((error) => {
      if (!loadGuard.isCurrent(token) || isRequestAborted(error, token.signal)) return
      audit.value = null
      loadError.value = toGuidance(error, '最新对账审计')
    })
    .finally(() => {
      if (loadGuard.isCurrent(token)) loading.value = false
    })
}

function loadByDate() {
  if (!selectedDate.value) {
    proxy.$modal.msgWarning('请选择对账日期')
    return
  }
  const token = loadGuard.begin()
  activeMode.value = 'date'
  loading.value = true
  loadError.value = null
  getReconcileAuditByDate(selectedDate.value, token.signal)
    .then((res) => {
      if (!loadGuard.isCurrent(token)) return
      audit.value = res.data ?? null
    })
    .catch((error) => {
      if (!loadGuard.isCurrent(token) || isRequestAborted(error, token.signal)) return
      audit.value = null
      loadError.value = toGuidance(error, '指定日期对账审计')
    })
    .finally(() => {
      if (loadGuard.isCurrent(token)) loading.value = false
    })
}

function refresh() {
  if (activeMode.value === 'date' && selectedDate.value) {
    loadByDate()
  } else {
    loadLatest()
  }
}

function handleLoadGuidanceAction(action: RequestGuidanceAction) {
  if (action.key === 'refresh') refresh()
}

function handleRecheckGuidanceAction(action: RequestGuidanceAction) {
  if (action.key === 'refresh') retryRecheck()
}

function executeRecheck(request: { reconcileDate: string; warehouseId: string | number }) {
  const token = recheckGuard.begin()
  recheckRequest.value = request
  recheckLoading.value = true
  recheckError.value = null
  recheckResult.value = null
  recheckingWarehouseId.value = String(request.warehouseId)
  recheckReconcileWarehouse(request.reconcileDate, request.warehouseId, token.signal)
    .then((res) => {
      if (!recheckGuard.isCurrent(token)) return
      recheckResult.value = res.data ?? null
    })
    .catch((error) => {
      if (!recheckGuard.isCurrent(token) || isRequestAborted(error, token.signal)) return
      recheckResult.value = null
      recheckError.value = toGuidance(error, '单仓重算')
    })
    .finally(() => {
      if (!recheckGuard.isCurrent(token)) return
      recheckLoading.value = false
      recheckingWarehouseId.value = ''
    })
}

function handleRecheck(warehouseId?: string | number | null) {
  if (!warehouseIdValid(warehouseId)) {
    proxy.$modal.msgWarning('该行缺少有效仓库ID，无法单仓重算')
    return
  }
  const reconcileDate = audit.value?.reconcileDate
  if (!reconcileDate) {
    proxy.$modal.msgWarning('缺少对账日期，无法单仓重算')
    return
  }
  recheckDialogVisible.value = true
  executeRecheck({ reconcileDate, warehouseId: warehouseId as string | number })
}

function retryRecheck() {
  if (recheckRequest.value) executeRecheck(recheckRequest.value)
}

function isRechecking(warehouseId?: string | number | null): boolean {
  if (!recheckingWarehouseId.value || warehouseId === null || warehouseId === undefined) return false
  return recheckingWarehouseId.value === String(warehouseId)
}

function handleRecheckClosed() {
  recheckGuard.cancel()
  recheckLoading.value = false
  recheckingWarehouseId.value = ''
  recheckResult.value = null
  recheckError.value = null
  recheckRequest.value = null
}

loadLatest()

let skipFirstActivate = true
onActivated(() => {
  const invalidated = tagsViewStore.consumeInvalidated(INV_RECONCILE_VIEW_KEY)
  if (skipFirstActivate) {
    skipFirstActivate = false
    if (!invalidated) return
  }
  if (invalidated) refresh()
})

onBeforeUnmount(() => {
  loadGuard.cancel()
  recheckGuard.cancel()
})
</script>

<template>
  <div class="app-container inv-reconcile-page">
    <el-form :inline="true" class="reconcile-query" @submit.prevent>
      <el-form-item label="对账日期">
        <el-date-picker
          v-model="selectedDate"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="选择对账日期"
          clearable
          style="width: 160px"
        />
      </el-form-item>
      <el-form-item>
        <el-button
          type="primary"
          icon="Search"
          :loading="loading"
          @click="loadByDate"
          v-hasPermi="['inventory:reconcile:view']"
        >
          按日查询
        </el-button>
        <el-button
          icon="Calendar"
          :loading="loading"
          @click="loadLatest"
          v-hasPermi="['inventory:reconcile:view']"
        >
          最新一期
        </el-button>
        <el-button
          icon="Refresh"
          :loading="loading"
          @click="refresh"
          v-hasPermi="['inventory:reconcile:view']"
        >
          刷新
        </el-button>
      </el-form-item>
      <el-form-item class="reconcile-readonly-tip">
        <el-tag type="info" effect="plain">只读</el-tag>
        <span class="tip-text">仅展示审计快照与差异复核，不修改台账、不写入审计</span>
      </el-form-item>
    </el-form>

    <RequestErrorGuidanceView
      :guidance="loadError"
      class="reconcile-alert"
      @action="handleLoadGuidanceAction"
    />

    <div v-loading="loading" class="reconcile-content">
      <template v-if="audit">
        <el-descriptions title="对账审计" :column="4" border size="small">
          <el-descriptions-item label="对账日期">{{ audit.reconcileDate || '-' }}</el-descriptions-item>
          <el-descriptions-item label="窗口类型">{{ windowTypeLabel(audit.windowType) }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="statusMeta(audit.status).type" effect="plain">{{ statusMeta(audit.status).label }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="批次号">{{ audit.batchId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="对账窗口" :span="2">
            {{ formatTime(audit.windowStart) }} ~ {{ formatTime(audit.windowEnd) }}
          </el-descriptions-item>
          <el-descriptions-item label="开始时间">{{ formatTime(audit.startedAt) }}</el-descriptions-item>
          <el-descriptions-item label="完成时间">{{ formatTime(audit.finishedAt) }}</el-descriptions-item>
          <template v-if="report">
            <el-descriptions-item label="仓库数">
              {{ report.succeededWarehouses }} / {{ report.totalWarehouses }}
            </el-descriptions-item>
            <el-descriptions-item label="差异条数">{{ report.totalDiffCount }}</el-descriptions-item>
            <el-descriptions-item label="失败仓库数">{{ report.errors.length }}</el-descriptions-item>
            <el-descriptions-item label="对账结论">
              <el-tag :type="report.matched ? 'success' : 'danger'" effect="plain">
                {{ report.matched ? '未发现差异' : '存在差异或失败' }}
              </el-tag>
            </el-descriptions-item>
          </template>
          <template v-else>
            <el-descriptions-item label="差异条数">{{ audit.diffCount ?? '-' }}</el-descriptions-item>
            <el-descriptions-item label="是否一致">
              {{ audit.matched === null || audit.matched === undefined ? '-' : audit.matched ? '是' : '否' }}
            </el-descriptions-item>
          </template>
        </el-descriptions>

        <el-alert
          v-if="audit.errorMessage"
          :title="`审计异常信息：${audit.errorMessage}`"
          type="error"
          :closable="false"
          show-icon
          class="reconcile-alert"
        />

        <div v-if="!report" class="report-missing">
          <el-alert
            v-if="audit.status === 'RUNNING'"
            title="对账任务执行中，报告快照尚未生成，完成后再复核差异"
            type="info"
            :closable="false"
            show-icon
          />
          <el-alert
            v-else
            title="审计记录缺少报告快照（快照损坏或尚未写入），无法展示差异 items 与失败 errors"
            type="warning"
            :closable="false"
            show-icon
          />
        </div>

        <template v-else>
          <div v-if="failedWarehouses.length" class="section">
            <div class="section-title">
              <span>对账失败仓库（errors）</span>
              <span class="section-count">共 {{ failedWarehouses.length }} 个仓库</span>
            </div>
            <el-table :data="failedWarehouses" size="small" border max-height="260">
              <el-table-column label="仓库ID" width="160" show-overflow-tooltip>
                <template #default="scope">{{ warehouseIdText(scope.row.warehouseId) }}</template>
              </el-table-column>
              <el-table-column label="失败原因" prop="errorMessage" min-width="360" show-overflow-tooltip />
              <el-table-column label="操作" width="130" fixed="right" align="center" class-name="small-padding fixed-width">
                <template #default="scope">
                  <el-button
                    link
                    type="primary"
                    icon="RefreshRight"
                    :disabled="!warehouseIdValid(scope.row.warehouseId)"
                    :loading="isRechecking(scope.row.warehouseId)"
                    @click="handleRecheck(scope.row.warehouseId)"
                    v-hasPermi="['inventory:reconcile:view']"
                  >
                    单仓重算
                  </el-button>
                </template>
              </el-table-column>
            </el-table>
          </div>

          <div class="section">
            <div class="section-title">
              <span>差异明细（items）</span>
              <span class="section-count">共 {{ diffItems.length }} 条</span>
            </div>
            <el-table :data="diffItems" size="small" border max-height="520">
              <el-table-column label="差异类型" width="150" align="center">
                <template #default="scope">
                  <el-tag :type="diffTypeMeta(scope.row.diffType).type" effect="plain" size="small">
                    {{ diffTypeMeta(scope.row.diffType).label }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="来源单据类型" prop="sourceDocType" width="120" show-overflow-tooltip>
                <template #default="scope">{{ scope.row.sourceDocType || '-' }}</template>
              </el-table-column>
              <el-table-column label="来源单据ID" width="150" show-overflow-tooltip>
                <template #default="scope">{{ warehouseIdText(scope.row.sourceDocId) }}</template>
              </el-table-column>
              <el-table-column label="物料ID" width="150" show-overflow-tooltip>
                <template #default="scope">{{ warehouseIdText(scope.row.materialId) }}</template>
              </el-table-column>
              <el-table-column label="仓库ID" width="150" show-overflow-tooltip>
                <template #default="scope">{{ warehouseIdText(scope.row.warehouseId) }}</template>
              </el-table-column>
              <el-table-column label="期望数量" width="120" align="right">
                <template #default="scope">{{ fmtQty(scope.row.expectedQty) }}</template>
              </el-table-column>
              <el-table-column label="实际数量" width="120" align="right">
                <template #default="scope">{{ fmtQty(scope.row.actualQty) }}</template>
              </el-table-column>
              <el-table-column label="差异数量" width="120" align="right">
                <template #default="scope">{{ fmtQty(scope.row.diffQty) }}</template>
              </el-table-column>
              <el-table-column label="详情" prop="detail" min-width="300" show-overflow-tooltip>
                <template #default="scope">{{ scope.row.detail || '-' }}</template>
              </el-table-column>
              <el-table-column label="操作" width="130" fixed="right" align="center" class-name="small-padding fixed-width">
                <template #default="scope">
                  <el-tooltip
                    :disabled="warehouseIdValid(scope.row.warehouseId)"
                    content="仓库ID无效，无法单仓重算"
                    placement="top"
                  >
                    <span>
                      <el-button
                        link
                        type="primary"
                        icon="RefreshRight"
                        :disabled="!warehouseIdValid(scope.row.warehouseId)"
                        :loading="isRechecking(scope.row.warehouseId)"
                        @click="handleRecheck(scope.row.warehouseId)"
                        v-hasPermi="['inventory:reconcile:view']"
                      >
                        单仓重算
                      </el-button>
                    </span>
                  </el-tooltip>
                </template>
              </el-table-column>
            </el-table>
            <el-empty
              v-if="!diffItems.length"
              description="当前报告未发现差异明细"
              :image-size="60"
            />
          </div>
        </template>
      </template>

      <el-empty v-else-if="!loading && !loadError" description="暂无对账审计记录" />
    </div>

    <el-dialog
      v-model="recheckDialogVisible"
      title="单仓重算结果"
      width="980px"
      append-to-body
      destroy-on-close
      modal-class="aerps-modal-mask"
      @closed="handleRecheckClosed"
    >
      <div v-loading="recheckLoading" class="recheck-body">
        <RequestErrorGuidanceView
          v-if="recheckError"
          :guidance="recheckError"
          @action="handleRecheckGuidanceAction"
        />
        <template v-else-if="recheckResult">
          <el-descriptions :column="3" border size="small">
            <el-descriptions-item label="对账日期">{{ recheckResult.reconcileDate }}</el-descriptions-item>
            <el-descriptions-item label="仓库ID">{{ warehouseIdText(recheckResult.warehouseId) }}</el-descriptions-item>
            <el-descriptions-item label="重算结论">
              <el-tag :type="recheckResult.matched ? 'success' : 'danger'" effect="plain">
                {{ recheckResult.matched ? '未发现差异' : `发现 ${recheckResult.itemCount} 条差异` }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="窗口开始">{{ formatTime(recheckResult.windowStart) }}</el-descriptions-item>
            <el-descriptions-item label="窗口结束">{{ formatTime(recheckResult.windowEnd) }}</el-descriptions-item>
            <el-descriptions-item label="差异条数">{{ recheckResult.itemCount }}</el-descriptions-item>
          </el-descriptions>
          <el-table
            v-if="recheckResult.items.length"
            :data="recheckResult.items"
            size="small"
            border
            max-height="360"
            class="recheck-table"
          >
            <el-table-column label="差异类型" width="150" align="center">
              <template #default="scope">
                <el-tag :type="diffTypeMeta(scope.row.diffType).type" effect="plain" size="small">
                  {{ diffTypeMeta(scope.row.diffType).label }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="来源单据类型" prop="sourceDocType" width="120" show-overflow-tooltip>
              <template #default="scope">{{ scope.row.sourceDocType || '-' }}</template>
            </el-table-column>
            <el-table-column label="来源单据ID" width="150" show-overflow-tooltip>
              <template #default="scope">{{ warehouseIdText(scope.row.sourceDocId) }}</template>
            </el-table-column>
            <el-table-column label="物料ID" width="150" show-overflow-tooltip>
              <template #default="scope">{{ warehouseIdText(scope.row.materialId) }}</template>
            </el-table-column>
            <el-table-column label="仓库ID" width="150" show-overflow-tooltip>
              <template #default="scope">{{ warehouseIdText(scope.row.warehouseId) }}</template>
            </el-table-column>
            <el-table-column label="期望数量" width="120" align="right">
              <template #default="scope">{{ fmtQty(scope.row.expectedQty) }}</template>
            </el-table-column>
            <el-table-column label="实际数量" width="120" align="right">
              <template #default="scope">{{ fmtQty(scope.row.actualQty) }}</template>
            </el-table-column>
            <el-table-column label="差异数量" width="120" align="right">
              <template #default="scope">{{ fmtQty(scope.row.diffQty) }}</template>
            </el-table-column>
            <el-table-column label="详情" prop="detail" min-width="280" show-overflow-tooltip>
              <template #default="scope">{{ scope.row.detail || '-' }}</template>
            </el-table-column>
          </el-table>
          <el-empty v-else description="该仓库在当前对账窗口内未发现差异" :image-size="60" />
        </template>
        <el-empty
          v-else-if="!recheckLoading && !recheckError"
          description="暂无重算结果"
          :image-size="60"
        />
      </div>
      <template #footer>
        <BzButton @click="recheckDialogVisible = false">关闭</BzButton>
        <BzButton
          v-if="recheckError && recheckRequest"
          variant="primary"
          :loading="recheckLoading"
          @click="retryRecheck"
        >
          重试重算
        </BzButton>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.inv-reconcile-page {
  .reconcile-query {
    margin-bottom: 4px;
  }

  .reconcile-readonly-tip {
    margin-left: auto;
  }

  .tip-text {
    margin-left: 8px;
    font-size: 12px;
    color: var(--el-text-color-secondary);
  }

  .reconcile-alert {
    margin-top: 12px;
  }

  .reconcile-content {
    min-height: 200px;
  }

  .report-missing {
    margin-top: 12px;
  }

  .section {
    margin-top: 16px;
  }

  .section-title {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 8px;
    font-size: 14px;
    font-weight: 600;
    color: var(--el-text-color-primary);
  }

  .section-count {
    font-size: 12px;
    font-weight: 400;
    color: var(--el-text-color-secondary);
  }

  .recheck-body {
    min-height: 140px;
  }

  .recheck-table {
    margin-top: 12px;
  }
}
</style>
