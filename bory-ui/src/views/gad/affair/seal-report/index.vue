<script setup name="GadAffairSealReport" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'

import GadRefInput from '@/components/gad/common/GadRefInput.vue'
import GadRefLabel from '@/components/gad/common/GadRefLabel.vue'
import SealAttachmentList from '@/components/gad/affair/seal/SealAttachmentList.vue'
import { listCurrencyOptions } from '@/api/exchangeRate'
import { listSeals } from '@/api/gad/affair/seal'
import {
  getSealApplicationReport,
  getSealArchiveReport,
  getSealContractReport,
  getSealCounterpartyReport,
  getSealExpiryWarningReport,
  getSealUsageDetailReport,
  getSealUsageReport
} from '@/api/gad/affair/seal-report'
import {
  sealApplicationStatusLabel,
  sealApplicationStatusTagType,
  sealTermUnitLabel,
  sealUsageResultLabel,
  sealUsageResultTagType,
  sealUsageStatusLabel,
  sealUsageStatusTagType,
  type SealUsageRecordVO
} from '@/types/gad/affair/seal-application'
import {
  sealExpiryStateLabel,
  sealExpiryStateTagType,
  type SealApplicationReportVO,
  type SealArchiveReportVO,
  type SealContractReportVO,
  type SealCounterpartyReportVO,
  type SealExpiryWarningVO,
  type SealReportQuery,
  type SealUsageReportVO
} from '@/types/gad/affair/seal-report'
import {
  sealStatusLabel,
  sealStatusTagType,
  sealTypeLabel,
  type SealVO
} from '@/types/gad/affair/seal'
import type { MdCurrency } from '@/types/api/exchangeRate'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { formatDateTime } from '@/utils/gad/common/display'
import { normalizeRows, unwrapResponse } from '@/utils/gad/common/response'
import { checkPermi } from '@/utils/permission'

/** GAD-09 行政事务 - 印章统计报表（SEAL-01..07，无审批记录口径）。 */
const PERM = {
  report: 'gad:affair:seal:report',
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

type ReportTabKey =
  | 'archive'
  | 'usage'
  | 'application'
  | 'contract'
  | 'expiry'
  | 'counterparty'
  | 'usageDetail'

const REPORT_TABS: Array<{
  key: ReportTabKey
  label: string
  code: string
  description: string
}> = [
  {
    key: 'archive',
    label: '印章档案统计',
    code: 'SEAL-01',
    description: '按印章类型、印章状态汇总当前公司印章档案数量。'
  },
  {
    key: 'usage',
    label: '印章使用统计',
    code: 'SEAL-02',
    description: '按印章、月份、部门汇总实际用印记录（统计用印中与已完成记录），日期筛选按用印时间。'
  },
  {
    key: 'application',
    label: '用印申请统计',
    code: 'SEAL-03',
    description: '按申请状态汇总用印申请数量（零补齐全部状态），日期筛选按申请用印时间。'
  },
  {
    key: 'contract',
    label: '合同金额统计',
    code: 'SEAL-04',
    description: '按币种与文件类型隔离汇总未取消且已登记申请的合同数量与金额，不同币种金额不直接相加。'
  },
  {
    key: 'expiry',
    label: '合同到期预警',
    code: 'SEAL-05',
    description: '按基准日与预警天数筛选已到期及即将到期的合同明细（仅未取消且已登记申请），日期筛选按申请用印时间。'
  },
  {
    key: 'counterparty',
    label: '对方公司统计',
    code: 'SEAL-06',
    description: '按对方公司与币种隔离汇总未取消且已登记申请的合同数量与金额，日期筛选按申请用印时间。'
  },
  {
    key: 'usageDetail',
    label: '印章使用明细',
    code: 'SEAL-07',
    description: '按印章展示完整实际用印记录明细，日期筛选按用印时间。'
  }
]

const canViewReport = computed(() => hasPermission(PERM.report))
const activeTab = ref<ReportTabKey>('archive')

// ---------------------------------------------------------------- 筛选项

interface ReportFilterState {
  sealId: string
  departmentId: string
  currencyCode: string
  fromDate: string
  toDate: string
  warningDays: number | undefined
  asOfDate: string
}

const filter = reactive<ReportFilterState>({
  sealId: '',
  departmentId: '',
  currencyCode: '',
  fromDate: '',
  toDate: '',
  warningDays: 30,
  asOfDate: ''
})

const sealOptions = ref<SealVO[]>([])
const currencyOptions = ref<Array<{ code: string; label: string }>>([])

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

async function loadCurrencyOptions(): Promise<void> {
  try {
    const response = await listCurrencyOptions()
    const rows = normalizeRows<MdCurrency>(unwrapResponse<unknown>(response))
    const map = new Map<string, string>()
    map.set('CNY', 'CNY 人民币')
    rows.forEach((item) => {
      const code = (item.currencyCode || '').trim().toUpperCase()
      if (!code) return
      const name = item.currencyNameCn || item.currencyName || ''
      map.set(code, `${code}${name ? ` ${name}` : ''}`)
    })
    currencyOptions.value = Array.from(map, ([code, label]) => ({ code, label }))
  } catch {
    currencyOptions.value = [{ code: 'CNY', label: 'CNY 人民币' }]
  }
}

const showDepartmentFilter = computed(() => activeTab.value !== 'archive')
const showDateFilter = computed(() => activeTab.value !== 'archive')
const showCurrencyFilter = computed(() =>
  ['contract', 'expiry', 'counterparty'].includes(activeTab.value)
)
const isExpiryTab = computed(() => activeTab.value === 'expiry')
const dateFilterLabel = computed(() =>
  activeTab.value === 'usage' || activeTab.value === 'usageDetail' ? '用印时间' : '申请用印时间'
)

// ---------------------------------------------------------------- 数据

const archiveRows = ref<SealArchiveReportVO[]>([])
const usageRows = ref<SealUsageReportVO[]>([])
const applicationRows = ref<SealApplicationReportVO[]>([])
const contractRows = ref<SealContractReportVO[]>([])
const expiryRows = ref<SealExpiryWarningVO[]>([])
const counterpartyRows = ref<SealCounterpartyReportVO[]>([])
const usageDetailRows = ref<SealUsageRecordVO[]>([])

const loadingTab = ref<ReportTabKey | ''>('')
let reportSeq = 0

function clearTabRows(tab: ReportTabKey): void {
  if (tab === 'archive') archiveRows.value = []
  else if (tab === 'usage') usageRows.value = []
  else if (tab === 'application') applicationRows.value = []
  else if (tab === 'contract') contractRows.value = []
  else if (tab === 'expiry') expiryRows.value = []
  else if (tab === 'counterparty') counterpartyRows.value = []
  else usageDetailRows.value = []
}

function validateFilter(tab: ReportTabKey): boolean {
  if (
    tab !== 'archive' &&
    filter.fromDate &&
    filter.toDate &&
    filter.fromDate > filter.toDate
  ) {
    ElMessage.warning('统计起始日期不能晚于结束日期')
    return false
  }
  if (tab === 'expiry') {
    const days = filter.warningDays
    if (days === undefined || days === null || !Number.isInteger(days) || days < 1 || days > 365) {
      ElMessage.warning('到期预警天数需为 1~365 之间的整数')
      return false
    }
  }
  return true
}

function buildReportQuery(tab: ReportTabKey): SealReportQuery {
  const query: SealReportQuery = {
    sealId: filter.sealId || undefined,
    departmentId: tab === 'archive' ? undefined : filter.departmentId || undefined,
    currencyCode: ['contract', 'expiry', 'counterparty'].includes(tab)
      ? filter.currencyCode || undefined
      : undefined,
    fromDate: tab === 'archive' ? undefined : filter.fromDate || undefined,
    toDate: tab === 'archive' ? undefined : filter.toDate || undefined
  }
  if (tab === 'expiry') {
    query.asOfDate = filter.asOfDate || undefined
    query.warningDays = filter.warningDays ?? 30
  }
  return query
}

async function loadActiveReport(): Promise<void> {
  if (!canViewReport.value) return
  const tab = activeTab.value
  if (!validateFilter(tab)) return
  const seq = ++reportSeq
  loadingTab.value = tab
  try {
    const query = buildReportQuery(tab)
    if (tab === 'archive') {
      const data = await getSealArchiveReport(query)
      if (seq === reportSeq) archiveRows.value = data
    } else if (tab === 'usage') {
      const data = await getSealUsageReport(query)
      if (seq === reportSeq) usageRows.value = data
    } else if (tab === 'application') {
      const data = await getSealApplicationReport(query)
      if (seq === reportSeq) applicationRows.value = data
    } else if (tab === 'contract') {
      const data = await getSealContractReport(query)
      if (seq === reportSeq) contractRows.value = data
    } else if (tab === 'expiry') {
      const data = await getSealExpiryWarningReport(query)
      if (seq === reportSeq) expiryRows.value = data
    } else if (tab === 'counterparty') {
      const data = await getSealCounterpartyReport(query)
      if (seq === reportSeq) counterpartyRows.value = data
    } else {
      const data = await getSealUsageDetailReport(query)
      if (seq === reportSeq) usageDetailRows.value = data
    }
  } catch (error) {
    if (seq !== reportSeq) return
    clearTabRows(tab)
    ElMessage.error(errorMessage(error))
  } finally {
    if (seq === reportSeq) loadingTab.value = ''
  }
}

function handleQuery(): void {
  void loadActiveReport()
}

function resetFilter(): void {
  filter.sealId = ''
  filter.departmentId = ''
  filter.currencyCode = ''
  filter.fromDate = ''
  filter.toDate = ''
  filter.warningDays = 30
  filter.asOfDate = ''
  void loadActiveReport()
}

function termText(row: SealExpiryWarningVO): string {
  if (row.contractTerm === null || row.contractTerm === undefined) return '—'
  const unit = row.contractTermUnit ? sealTermUnitLabel(row.contractTermUnit) : ''
  return unit ? `${row.contractTerm} ${unit}` : String(row.contractTerm)
}

function rowUsageFiles(row: SealUsageRecordVO) {
  return row.usageFile ? [row.usageFile] : []
}

watch(activeTab, () => {
  void loadActiveReport()
})

onMounted(() => {
  if (!canViewReport.value) {
    ElMessage.warning('当前用户没有查看印章统计报表的权限')
    return
  }
  void loadSealOptions()
  void loadCurrencyOptions()
  void loadActiveReport()
})
</script>

<template>
  <div class="seal-report-page">
    <el-alert
      class="seal-report-page__alert"
      type="info"
      :closable="false"
      show-icon
      title="印章统计报表（SEAL-01..07）：GAD 单公司口径；合同类统计仅纳入未取消且已登记（待用印/用印中/已完成）的申请；金额按币种隔离汇总，不同币种不直接相加；统计不依赖审批记录。"
    />

    <el-form :inline="true" :model="filter" class="seal-report-page__filter" @submit.prevent>
      <el-form-item label="印章">
        <el-select v-model="filter.sealId" placeholder="全部印章" clearable filterable style="width: 190px">
          <el-option
            v-for="item in sealOptions"
            :key="item.id"
            :label="sealOptionLabel(item)"
            :value="item.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item v-if="showDepartmentFilter" label="部门">
        <div style="width: 180px">
          <GadRefInput v-model="filter.departmentId" kind="department" clearable placeholder="请选择部门" />
        </div>
      </el-form-item>
      <el-form-item v-if="showCurrencyFilter" label="币种">
        <el-select v-model="filter.currencyCode" placeholder="全部币种" clearable filterable style="width: 140px">
          <el-option
            v-for="item in currencyOptions"
            :key="item.code"
            :label="item.label"
            :value="item.code"
          />
        </el-select>
      </el-form-item>
      <el-form-item v-if="showDateFilter" :label="dateFilterLabel">
        <el-date-picker
          v-model="filter.fromDate"
          type="date"
          value-format="YYYY-MM-DD"
          format="YYYY-MM-DD"
          placeholder="开始日期"
          style="width: 140px"
        />
        <span class="seal-report-page__separator">至</span>
        <el-date-picker
          v-model="filter.toDate"
          type="date"
          value-format="YYYY-MM-DD"
          format="YYYY-MM-DD"
          placeholder="结束日期"
          style="width: 140px"
        />
      </el-form-item>
      <template v-if="isExpiryTab">
        <el-form-item label="基准日">
          <el-date-picker
            v-model="filter.asOfDate"
            type="date"
            value-format="YYYY-MM-DD"
            format="YYYY-MM-DD"
            placeholder="默认今天"
            style="width: 140px"
          />
        </el-form-item>
        <el-form-item label="预警天数">
          <el-input-number
            v-model="filter.warningDays"
            :min="1"
            :max="365"
            :precision="0"
            :step="1"
            controls-position="right"
            style="width: 110px"
          />
        </el-form-item>
      </template>
      <el-form-item>
        <BzButton variant="primary" :loading="loadingTab !== ''" @click="handleQuery">查询</BzButton>
        <BzButton @click="resetFilter">重置</BzButton>
      </el-form-item>
    </el-form>

    <el-tabs v-model="activeTab" class="seal-report-page__tabs">
      <el-tab-pane v-for="tab in REPORT_TABS" :key="tab.key" :label="tab.label" :name="tab.key">
        <div class="seal-report-page__note">{{ tab.code }} · {{ tab.description }}</div>

        <template v-if="tab.key === 'archive'">
          <el-table v-loading="loadingTab === 'archive'" :data="archiveRows" border stripe size="small">
            <el-table-column label="公司" prop="companyName" width="160" />
            <el-table-column label="印章类型" width="150">
              <template #default="{ row }">{{ sealTypeLabel(row.sealType) }}</template>
            </el-table-column>
            <el-table-column label="印章状态" width="130" align="center">
              <template #default="{ row }">
                <el-tag :type="sealStatusTagType(row.sealStatus)" size="small">
                  {{ sealStatusLabel(row.sealStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="印章数量" align="right" min-width="120">
              <template #default="{ row }">{{ row.count ?? 0 }}</template>
            </el-table-column>
          </el-table>
        </template>

        <template v-else-if="tab.key === 'usage'">
          <el-table v-loading="loadingTab === 'usage'" :data="usageRows" border stripe size="small">
            <el-table-column label="公司" prop="companyName" width="140" />
            <el-table-column label="印章编号" prop="sealCode" width="160" />
            <el-table-column label="印章名称" prop="sealName" min-width="150" show-overflow-tooltip />
            <el-table-column label="月份" prop="month" width="100" />
            <el-table-column label="部门" width="160">
              <template #default="{ row }">
                <GadRefLabel kind="department" :value="row.departmentId" />
              </template>
            </el-table-column>
            <el-table-column label="使用次数" width="110" align="right">
              <template #default="{ row }">{{ row.usageCount ?? 0 }}</template>
            </el-table-column>
            <el-table-column label="用印份数" width="110" align="right">
              <template #default="{ row }">{{ row.totalDocumentCount ?? 0 }}</template>
            </el-table-column>
          </el-table>
        </template>

        <template v-else-if="tab.key === 'application'">
          <el-table
            v-loading="loadingTab === 'application'"
            :data="applicationRows"
            border
            stripe
            size="small"
          >
            <el-table-column label="公司" prop="companyName" width="160" />
            <el-table-column label="申请状态" width="140" align="center">
              <template #default="{ row }">
                <el-tag :type="sealApplicationStatusTagType(row.applicationStatus)" size="small">
                  {{ sealApplicationStatusLabel(row.applicationStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="申请数量" align="right" min-width="120">
              <template #default="{ row }">{{ row.count ?? 0 }}</template>
            </el-table-column>
          </el-table>
        </template>

        <template v-else-if="tab.key === 'contract'">
          <el-table v-loading="loadingTab === 'contract'" :data="contractRows" border stripe size="small">
            <el-table-column label="公司" prop="companyName" width="140" />
            <el-table-column label="币种" prop="currencyCode" width="100" />
            <el-table-column label="文件类型" prop="documentType" min-width="160" show-overflow-tooltip />
            <el-table-column label="合同数量" width="110" align="right">
              <template #default="{ row }">{{ row.contractCount ?? 0 }}</template>
            </el-table-column>
            <el-table-column label="合同金额合计（按币种）" width="190" align="right">
              <template #default="{ row }">{{ row.totalAmount ?? '—' }}</template>
            </el-table-column>
          </el-table>
        </template>

        <template v-else-if="tab.key === 'expiry'">
          <el-table v-loading="loadingTab === 'expiry'" :data="expiryRows" border stripe size="small">
            <el-table-column label="申请编号" prop="applicationNo" width="150" />
            <el-table-column label="印章" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">
                <div>{{ row.sealName || '—' }}</div>
                <div class="seal-report-page__sub">{{ row.sealCode || '' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="对方公司" min-width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ row.counterpartyName || '—' }}</template>
            </el-table-column>
            <el-table-column label="文件类型" width="120" show-overflow-tooltip>
              <template #default="{ row }">{{ row.documentType || '—' }}</template>
            </el-table-column>
            <el-table-column label="币种" prop="currencyCode" width="80" />
            <el-table-column label="合同金额" width="130" align="right">
              <template #default="{ row }">{{ row.documentAmount ?? '—' }}</template>
            </el-table-column>
            <el-table-column label="到期日" prop="expiryDate" width="110" />
            <el-table-column label="预警状态" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="sealExpiryStateTagType(row.expiryState)" size="small">
                  {{ sealExpiryStateLabel(row.expiryState) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="剩余天数" width="90" align="right">
              <template #default="{ row }">
                <span :class="{ 'seal-report-page__overdue': (row.daysToExpiry ?? 0) < 0 }">
                  {{ row.daysToExpiry ?? '—' }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="合同期限" width="100">
              <template #default="{ row }">{{ termText(row) }}</template>
            </el-table-column>
            <el-table-column label="手工调整到期日" width="120" align="center">
              <template #default="{ row }">
                <el-tag :type="row.expiryManualFlag === 1 ? 'warning' : 'info'" size="small">
                  {{ row.expiryManualFlag === 1 ? '是' : '否' }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
        </template>

        <template v-else-if="tab.key === 'counterparty'">
          <el-table
            v-loading="loadingTab === 'counterparty'"
            :data="counterpartyRows"
            border
            stripe
            size="small"
          >
            <el-table-column label="公司" prop="companyName" width="140" />
            <el-table-column label="对方公司" prop="counterpartyName" min-width="180" show-overflow-tooltip />
            <el-table-column label="币种" prop="currencyCode" width="100" />
            <el-table-column label="合同数量" width="110" align="right">
              <template #default="{ row }">{{ row.contractCount ?? 0 }}</template>
            </el-table-column>
            <el-table-column label="合同金额合计（按币种）" width="190" align="right">
              <template #default="{ row }">{{ row.totalAmount ?? '—' }}</template>
            </el-table-column>
          </el-table>
        </template>

        <template v-else>
          <el-table
            v-loading="loadingTab === 'usageDetail'"
            :data="usageDetailRows"
            border
            stripe
            size="small"
          >
            <el-table-column label="用印单号" prop="usageNo" width="140" />
            <el-table-column label="来源申请" width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ row.applicationNo || '—' }}</template>
            </el-table-column>
            <el-table-column label="印章" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">
                <div>{{ row.sealName || '—' }}</div>
                <div class="seal-report-page__sub">{{ row.sealCode || '' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="用印时间" width="160">
              <template #default="{ row }">{{ formatDateTime(row.usageTime) }}</template>
            </el-table-column>
            <el-table-column label="经办人" width="110">
              <template #default="{ row }">
                <GadRefLabel kind="employee" :value="row.operatorEmployeeId" />
              </template>
            </el-table-column>
            <el-table-column label="见证人" width="110">
              <template #default="{ row }">
                <GadRefLabel kind="employee" :value="row.witnessEmployeeId" />
              </template>
            </el-table-column>
            <el-table-column label="份数" width="70" align="center">
              <template #default="{ row }">{{ row.actualDocumentCount ?? '—' }}</template>
            </el-table-column>
            <el-table-column label="用印结果" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="sealUsageResultTagType(row.usageResult)" size="small">
                  {{ sealUsageResultLabel(row.usageResult) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="sealUsageStatusTagType(row.usageStatus)" size="small">
                  {{ sealUsageStatusLabel(row.usageStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="用印附件" min-width="180">
              <template #default="{ row }">
                <SealAttachmentList
                  v-if="rowUsageFiles(row).length > 0"
                  :files="rowUsageFiles(row)"
                  empty-text="—"
                />
                <span v-else>—</span>
              </template>
            </el-table-column>
            <el-table-column label="备注" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ row.remark || '—' }}</template>
            </el-table-column>
          </el-table>
        </template>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<style scoped>
.seal-report-page__alert {
  margin-bottom: 12px;
}

.seal-report-page__filter {
  margin-bottom: 8px;
}

.seal-report-page__filter :deep(.el-form-item) {
  margin-bottom: 8px;
}

.seal-report-page__separator {
  margin: 0 6px;
  color: var(--el-text-color-secondary);
}

.seal-report-page__note {
  margin-bottom: 10px;
  padding: 6px 10px;
  border-radius: 4px;
  background: var(--el-fill-color-lighter);
  color: var(--el-text-color-secondary);
  font-size: 12px;
  line-height: 1.5;
}

.seal-report-page__sub {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.seal-report-page__overdue {
  color: var(--el-color-danger);
  font-weight: 600;
}
</style>
