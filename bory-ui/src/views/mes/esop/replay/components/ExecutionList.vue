<script setup lang="ts" name="EsopReplayExecutionList">
/**
 * FE-07-01 历史执行记录列表
 *
 * 13 查询条件如实分两类（不臆造过滤）：
 * - 服务端生效：生产订单/报工 ID（reportId）、工序序号（operationSeq，走匹配历史段）、产品 ID（productId，走匹配历史段）、
 *   SOP（select→sopId）、执行员工（employeeId）、执行状态（execStatus）、匹配项 ID
 * - 无端点生效字段（置灰 + 数据缺口标注）：订单号文本、产品编号/名称文本搜索、生产日期范围、
 *   设备编号、模具编号、工位编号、SOP 版本号文本、是否发生异常
 * 10 列表字段中「异常数量」无聚合端点置为 -；「完整性标记」判定口径待 FE-G60，先显示待校验。
 */
import { ElMessage, ElMessageBox } from 'element-plus'
import type { EsopExecutionRow, EsopMatchRow, ReplayExecutionQuery } from '@/api/mes/esop/replay'
import { replayListExecutions, replayListMatchHistory } from '@/api/mes/esop/replay'
import GapCard from './GapCard.vue'
import { checkPermi } from '@/utils/permission'

const emit = defineEmits<{
  (e: 'pick', row: { id: string; matchItemId?: string; sopVersionId?: string; reportId?: string }): void
  (e: 'pickIssue', reportId?: string): void
}>()

const { mes_esop_exec_status, mes_esop_match_status } = useDict('mes_esop_exec_status', 'mes_esop_match_status')

const canQueryExecutions = computed(() =>
  checkPermi(['mes:esop:execution:list', 'mes:esop:replay:query', 'mes:esop:dashboard:query']),
)
const canQueryMatchHistory = computed(() =>
  checkPermi(['mes:esop:match:history', 'mes:esop:replay:query', 'mes:esop:dashboard:query']),
)
const canOpenExecutionDetail = computed(() => checkPermi(['mes:esop:execution:list', 'mes:esop:replay:query']))
const canQueryIssues = computed(() =>
  checkPermi(['mes:esop:exception:list', 'mes:esop:replay:query', 'mes:esop:dashboard:query']),
)

// 服务端生效条件
const query = reactive({
  reportId: '',
  employeeId: '',
  sopId: '',
  execStatus: '',
  matchItemId: '',
  // 匹配历史段条件
  operationSeq: undefined as number | undefined,
  productId: '',
  matchStatus: '',
})
const gapConditions = [
  '生产订单号（单据号文本）',
  '产品编号 / 产品名称（文本搜索）',
  '生产日期范围',
  '设备编号',
  '模具编号',
  '工位编号',
  'SOP 版本号（文本）',
  '是否发生异常',
]

const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)
const rows = ref<EsopExecutionRow[]>([])
const total = ref(0)

const matchLoading = ref(false)
const matchRows = ref<EsopMatchRow[]>([])
const matchTotal = ref(0)
const matchPageNum = ref(1)

async function getList() {
  if (!canQueryExecutions.value) {
    rows.value = []
    total.value = 0
    return
  }
  loading.value = true
  try {
    const params: ReplayExecutionQuery = {
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      reportId: query.reportId || undefined,
      employeeId: query.employeeId || undefined,
      sopId: query.sopId || undefined,
      execStatus: query.execStatus || undefined,
      matchItemId: query.matchItemId || undefined,
    }
    const res = await replayListExecutions(params)
    rows.value = res.rows || []
    total.value = Number(res.total) || 0
  } finally {
    loading.value = false
  }
}

/** 匹配历史段：按产品/工序维度补订单侧入口（mes:esop:match:history） */
async function getMatchList() {
  if (!canQueryMatchHistory.value) {
    matchRows.value = []
    matchTotal.value = 0
    return
  }
  matchLoading.value = true
  try {
    const res = await replayListMatchHistory({
      pageNum: matchPageNum.value,
      pageSize: 10,
      reportId: query.reportId || undefined,
      operationSeq: query.operationSeq,
      productId: query.productId || undefined,
      matchStatus: query.matchStatus || undefined,
      matchMode: 'FORMAL',
    })
    matchRows.value = res.rows || []
    matchTotal.value = Number(res.total) || 0
  } finally {
    matchLoading.value = false
  }
}

function onSearch() {
  pageNum.value = 1
  matchPageNum.value = 1
  getList()
  getMatchList()
}

function onReset() {
  Object.assign(query, { reportId: '', employeeId: '', sopId: '', execStatus: '', matchItemId: '', operationSeq: undefined, productId: '', matchStatus: '' })
  onSearch()
}

/** 只读导出占位：导出必须留痕 + 水印（H08/FE-G66），后端无导出端点 → 不伪造文件 */
function onExport() {
  ElMessageBox.alert(
    '回放导出仅允许生成【只读快照件】：含回放人、时间、查询条件水印与审计留痕（FE-G66 待冻结）。当前后端未提供导出端点，为避免伪造举证件，此处不生成文件。',
    '只读导出（数据缺口占位）',
    { confirmButtonText: '知道了' },
  )
}

function statusTagType(s?: string) {
  if (s === 'COMPLETED') return 'success'
  if (s === 'IN_PROGRESS') return 'info'
  if (s === 'SUSPENDED') return 'warning'
  if (s === 'ABORTED') return 'danger'
  return 'info'
}

function fmtTime(t?: string) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : '-'
}

onMounted(() => {
  if (canQueryExecutions.value) getList()
  if (canQueryMatchHistory.value) getMatchList()
})
</script>

<template>
  <div>
    <el-alert v-if="!canQueryExecutions || !canQueryMatchHistory" type="warning" :closable="false" class="mb8">
      <template #title>
        当前账号缺少部分追溯查询权限：
        <template v-if="!canQueryExecutions">执行记录列表需 mes:esop:execution:list / mes:esop:replay:query / mes:esop:dashboard:query；</template>
        <template v-if="!canQueryMatchHistory">匹配历史需 mes:esop:match:history / mes:esop:replay:query / mes:esop:dashboard:query；</template>
        未授权区块不发起请求。
      </template>
    </el-alert>

    <!-- 查询条件：生效项 -->
    <el-form :inline="true" class="cond-form">
      <el-form-item label="报工 ID（生产订单侧）">
        <el-input v-model="query.reportId" placeholder="mes 报工记录 ID" clearable style="width: 150px" />
      </el-form-item>
      <el-form-item label="工序序号">
        <el-input-number v-model="query.operationSeq" :min="1" controls-position="right" placeholder="operationSeq" style="width: 130px" />
      </el-form-item>
      <el-form-item label="产品 ID">
        <el-input v-model="query.productId" placeholder="productId（匹配历史段）" clearable style="width: 150px" />
      </el-form-item>
      <el-form-item label="SOP">
        <el-input v-model="query.sopId" placeholder="sopId（列表段生效）" clearable style="width: 140px" />
      </el-form-item>
      <el-form-item label="执行员工">
        <el-input v-model="query.employeeId" placeholder="employeeId" clearable style="width: 130px" />
      </el-form-item>
      <el-form-item label="执行状态">
        <el-select v-model="query.execStatus" clearable placeholder="四值" style="width: 130px">
          <el-option v-for="d in mes_esop_exec_status" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="匹配状态">
        <el-select v-model="query.matchStatus" clearable placeholder="五态" style="width: 150px">
          <el-option v-for="d in mes_esop_match_status" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" v-hasPermi="['mes:esop:replay:query', 'mes:esop:execution:list', 'mes:esop:match:history', 'mes:esop:dashboard:query']" @click="onSearch">查询</el-button>
        <el-button icon="Refresh" @click="onReset">重置</el-button>
        <el-button icon="Download" v-hasPermi="['mes:esop:replay:export']" @click="onExport">只读导出（占位）</el-button>
      </el-form-item>
    </el-form>

    <!-- 查询条件：无端点支撑项（置灰，不臆造） -->
    <el-form :inline="true" class="cond-form cond-form--gap">
      <el-form-item v-for="c in gapConditions" :key="c">
        <el-tooltip content="既有查询端点无该字段服务端过滤，不做前端假过滤（数据缺口）" placement="top">
          <el-input :placeholder="c" disabled style="width: 170px" />
        </el-tooltip>
      </el-form-item>
    </el-form>

    <!-- K04 双轴说明 -->
    <el-alert type="warning" :closable="false" class="axis-note">
      <template #title>
        执行状态为四值（完成/未完成/异常中止/被阻断）；「历史记录缺失或不完整」是<b>正交完整性标记</b>而非状态值。
        判定口径（哈希校验失败/缺必需步骤/缺必需证据/快照缺字段）待 FE-G60，当前统一显示「待校验」。
      </template>
    </el-alert>

    <!-- 列表：10 字段 -->
    <el-table v-if="canQueryExecutions" v-loading="loading" :data="rows" border size="small" class="mt8">
      <el-table-column label="执行记录编号" prop="id" width="150" show-overflow-tooltip />
      <el-table-column label="生产订单（报工）" prop="reportId" width="130" show-overflow-tooltip />
      <el-table-column label="产品" width="90">
        <template #default>
          <el-text type="info">-（行内无产品字段，需匹配详情）</el-text>
        </template>
      </el-table-column>
      <el-table-column label="工序" prop="operationSeq" width="70" />
      <el-table-column label="SOP 编号与版本" min-width="160">
        <template #default="scope">sopId={{ scope.row.sopId }} / vId={{ scope.row.sopVersionId }}</template>
      </el-table-column>
      <el-table-column label="执行人员" prop="employeeId" width="120" show-overflow-tooltip />
      <el-table-column label="执行时间（起止）" min-width="190">
        <template #default="scope">{{ fmtTime(scope.row.startTime) }} ~ {{ fmtTime(scope.row.completeTime) }}</template>
      </el-table-column>
      <el-table-column label="完成率" width="90">
        <template #default="scope">{{ scope.row.completionRate != null ? scope.row.completionRate + '%' : '-' }}</template>
      </el-table-column>
      <el-table-column label="执行状态" width="110">
        <template #default="scope">
          <dict-tag :options="mes_esop_exec_status" :value="scope.row.execStatus" />
        </template>
      </el-table-column>
      <el-table-column label="异常数量" width="90">
        <template #default>
          <el-tooltip content="按执行聚合异常数无端点（数据缺口），请至异常处理追溯页签按报工查询" placement="top">
            <el-text type="info">-</el-text>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column label="完整性标记" width="110">
        <template #default>
          <el-tag type="info" effect="plain" size="small">待校验 FE-G60</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="canOpenExecutionDetail || canQueryIssues" label="操作" width="140" fixed="right">
        <template #default="scope">
          <el-button v-if="canOpenExecutionDetail" link type="primary" @click="emit('pick', scope.row)">回放详情</el-button>
          <el-button v-if="canQueryIssues" link type="warning" @click="emit('pickIssue', scope.row.reportId)">异常</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-else description="当前账号缺少执行记录查询权限（未发起请求）" :image-size="60" />
    <pagination
      v-if="canQueryExecutions"
      v-show="total > 0"
      :total="total"
      v-model:page="pageNum"
      v-model:limit="pageSize"
      @pagination="getList"
    />

    <!-- 匹配历史入口（产品/工序维度） -->
    <div class="match-block">
      <div class="match-block__title">按产品 / 工序维度的匹配历史入口（matchMode=FORMAL，模拟与回放零进入）</div>
      <el-table v-if="canQueryMatchHistory" v-loading="matchLoading" :data="matchRows" border size="small">
        <el-table-column label="匹配记录" prop="id" width="140" />
        <el-table-column label="报工" prop="reportId" width="120" />
        <el-table-column label="工序" prop="operationSeq" width="70" />
        <el-table-column label="订单号" prop="moNo" width="140" show-overflow-tooltip />
        <el-table-column label="产品" prop="productCode" width="120" show-overflow-tooltip />
        <el-table-column label="匹配状态" width="140">
          <template #default="scope">
            <dict-tag :options="mes_esop_match_status" :value="scope.row.matchStatus" />
          </template>
        </el-table-column>
        <el-table-column label="候选/命中/冲突" width="130">
          <template #default="scope">{{ scope.row.candidateCount }}/{{ scope.row.selectedCount }}/{{ scope.row.conflictCount }}</template>
        </el-table-column>
        <el-table-column label="规则版本" prop="matchRuleVersion" width="110" />
        <el-table-column label="快照哈希" min-width="150" show-overflow-tooltip>
          <template #default="scope">{{ scope.row.snapshotHash ? scope.row.snapshotHash.slice(0, 16) + '…' : '-' }}</template>
        </el-table-column>
        <el-table-column label="快照时间" width="160">
          <template #default="scope">{{ fmtTime(scope.row.snapshotTime) }}</template>
        </el-table-column>
      </el-table>
      <el-empty v-else description="当前账号缺少匹配历史查询权限（未发起请求）" :image-size="60" />
      <pagination v-if="canQueryMatchHistory" v-show="matchTotal > 0" :total="matchTotal" v-model:page="matchPageNum" :page-sizes="[10]" :limit="10" @pagination="getMatchList" />
    </div>

    <GapCard
      class="mt8"
      title="列表维度聚合（异常数量列 / 完整性标记列 / 订单号-设备-模具-工位文本过滤）"
      gap-no="FE-G60 / 查询端点缺口"
      detail="execution/list 服务端生效过滤仅 matchItemId / reportId / employeeId / sopId / execStatus；其余条件如需上屏需后端补字段过滤与聚合。"
      pending="后端查询端点扩展 + 完整性判定口径 FE-G60 冻结"
    />
  </div>
</template>

<style scoped>
.cond-form :deep(.el-form-item) {
  margin-bottom: 8px;
}
.mb8 {
  margin-bottom: 8px;
}
.cond-form--gap :deep(.el-input__wrapper) {
  background: var(--el-fill-color-light);
}
.axis-note {
  margin: 4px 0 8px;
}
.mt8 {
  margin-top: 8px;
}
.match-block {
  margin-top: 20px;
}
.match-block__title {
  font-weight: 600;
  margin-bottom: 8px;
}
</style>
