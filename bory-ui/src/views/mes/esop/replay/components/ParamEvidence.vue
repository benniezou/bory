<script setup lang="ts" name="EsopReplayParamEvidence">
/**
 * FE-07-06 参数与证据追溯
 *
 * 参数九字段：标准上下限【取当时版本快照】（K08，禁止用现标准重判历史结果）；
 *   实际值/校验结果取执行步骤最终裁决行；多次测量明细无端点 → 缺口标注。
 * 证据可用性（K06 正常业务态四分支）：
 *   BOUND+未作废 → 关联可用（在线预览依赖 DMS 端点，本列表给 fileId/fileVersionId 与哈希）
 *   bindStatus=FAILED → 显式「证据不可用：绑定失败」+ fileHash 仍可举证（K07）
 *   voidedFlag=1 → 显式「已作废」+ 作废人/时间/原因（H05 留痕不物理删）
 *   fileId 缺失 → 「无文件引用」；一律不伪造原始文件
 */
import type { EsopEvidenceRow, EsopStepRow } from '@/api/mes/esop/replay'
import { replayGetExecution, replayGetSopVersionContent, replayListEvidence, replayListSteps } from '@/api/mes/esop/replay'
import type { HistoricalParamStd } from './types'
import GapCard from './GapCard.vue'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{ executionId: string; focusStepId?: string }>()

const canTrace = computed(() => checkPermi(['mes:esop:execution:list', 'mes:esop:replay:query']))
const canReadContent = computed(() => checkPermi(['sop:standard:version', 'mes:esop:replay:query']))

const loading = ref(false)
const steps = ref<EsopStepRow[]>([])
const evidence = ref<EsopEvidenceRow[]>([])
const stdMap = ref<Record<string, HistoricalParamStd>>({})

async function load() {
  if (!props.executionId) return
  if (!canTrace.value) {
    steps.value = []
    evidence.value = []
    stdMap.value = {}
    return
  }
  loading.value = true
  try {
    const [p, s, e] = await Promise.all([replayGetExecution(props.executionId), replayListSteps(props.executionId), replayListEvidence(props.executionId)])
    steps.value = (s.data || []).filter((x) => x.paramCode)
    evidence.value = e.data || []
    const versionId = p.data?.sopVersionId
    if (versionId && canReadContent.value) {
      const c = await replayGetSopVersionContent(String(versionId))
      const data: any = c.data || {}
      const m: Record<string, HistoricalParamStd> = {}
      for (const st of data.steps || []) {
        if (st.paramCode)
          m[String(st.paramCode)] = { paramCode: st.paramCode, paramName: st.paramName, lowerLimit: st.lowerLimit, upperLimit: st.upperLimit, unit: st.unit }
      }
      stdMap.value = m
    } else {
      stdMap.value = {}
    }
  } finally {
    loading.value = false
  }
}

const paramRows = computed(() =>
  steps.value.map((st: EsopStepRow) => {
    const std = stdMap.value[String(st.paramCode)] || ({} as HistoricalParamStd)
    return {
      stepNo: st.stepNo,
      paramCode: st.paramCode,
      paramName: std.paramName || '（快照未含参数名）',
      lower: std.lowerLimit ?? '-',
      upper: std.upperLimit ?? '-',
      measured: st.measuredValue ?? '-',
      unit: st.unit ?? std.unit ?? '-',
      check: st.paramCheckResult || '-',
      operator: st.operatorId || '-',
      measuredAt: st.finishTime || '-',
      gapMulti: true,
      stepId: String(st.id),
    }
  }),
)

/** 可用性四态（FE-G65 原因分类未冻结，先按现有列显式归类） */
function avail(row: EsopEvidenceRow): { label: string; tone: 'success' | 'warning' | 'danger' | 'info'; reason: string } {
  if (Number(row.voidedFlag)) return { label: '已作废（留痕保留）', tone: 'danger', reason: row.voidReason || '未记录原因' }
  if (row.bindStatus === 'FAILED') return { label: '证据不可用', tone: 'warning', reason: 'DMS 绑定失败（A03-30）；file_hash 仍可举证当时内容' }
  if (!row.fileId && !row.fileVersionId) return { label: '无文件引用', tone: 'info', reason: '仅存关联记录，文件本体缺失 → 不伪造' }
  return { label: '关联可用', tone: 'success', reason: '在线预览以 DMS 实际能力为准（僵尸/竞态风险 A03-23/A03-28 已登记）' }
}

function fmtTime(t?: string) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : '-'
}

/** 从步骤追溯页签跳转时高亮锚点行 */
function rowClass({ row }: { row: { stepId: string } }): string {
  return props.focusStepId && row.stepId === props.focusStepId ? 'row-focus' : ''
}

watch(() => props.executionId, load, { immediate: true })
</script>

<template>
  <div v-loading="loading">
    <el-alert type="info" :closable="false" class="mb8">
      <template #title>标准上下限来自<b>当时使用的 SOP 版本快照</b>（K08）；本页不对历史参数做重判，校验结果列为当时判定原样。</template>
    </el-alert>
    <el-alert v-if="!canTrace" type="warning" :closable="false" class="mb8">
      <template #title>当前账号缺少参数与证据追溯权限（mes:esop:execution:list / mes:esop:replay:query），未发起执行、步骤与证据请求。</template>
    </el-alert>
    <el-alert v-else-if="!canReadContent" type="warning" :closable="false" class="mb8">
      <template #title>
        当前账号缺少 SOP 版本内容快照权限（sop:standard:version / mes:esop:replay:query），当时标准上下限无法取数（不以现行标准代替）；未发起内容快照请求。
      </template>
    </el-alert>

    <template v-if="canTrace">
      <div class="sec-title">历史参数（九字段）</div>
      <el-table :data="paramRows" border size="small" :row-class-name="rowClass">
      <el-table-column label="步骤" prop="stepNo" width="60" />
      <el-table-column label="参数编号" prop="paramCode" width="130" show-overflow-tooltip />
      <el-table-column label="参数名称" prop="paramName" min-width="140" show-overflow-tooltip />
      <el-table-column label="标准下限（当时）" prop="lower" width="120" />
      <el-table-column label="标准上限（当时）" prop="upper" width="120" />
      <el-table-column label="实际值" prop="measured" width="100" />
      <el-table-column label="单位（原始）" prop="unit" width="90" />
      <el-table-column label="校验结果" width="100">
        <template #default="scope">
          <el-tag size="small" :type="scope.row.check === 'PASS' ? 'success' : scope.row.check === 'FAIL' ? 'danger' : 'info'">{{ scope.row.check }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="测量人员" prop="operator" width="120" show-overflow-tooltip />
      <el-table-column label="测量时间（原始）" width="150">
        <template #default="scope">{{ fmtTime(scope.row.measuredAt) }}</template>
      </el-table-column>
    </el-table>

    <GapCard
      class="mb8"
      title="参数多次测量明细（H04：重测不覆盖原值）"
      gap-no="FE-G38 / FE-G62"
      detail="「实际值/校验结果/测量时间」当前仅能取最终裁决行（一步一值）；每次提交的原始值序列依赖提交明细端点。本表已注明为最终裁决口径，不冒充完整测量史。"
      pending="同 FE-07-05 提交明细端点（合并设计，避免两套明细）"
    />

    <div class="sec-title">证据可用性（不可用是正常业务态，显式呈现不伪造）</div>
    <el-table :data="evidence" border size="small">
      <el-table-column label="证据编号" prop="id" width="110" />
      <el-table-column label="文件名称/描述" min-width="150" show-overflow-tooltip>
        <template #default="scope">{{ scope.row.description || '（DMS 文件名需文件端点，此处为描述）' }}</template>
      </el-table-column>
      <el-table-column label="类型" prop="evidenceSource" width="120" />
      <el-table-column label="上传人员" prop="uploadedBy" width="110" />
      <el-table-column label="上传/拍摄时间" width="230">
        <template #default="scope">{{ fmtTime(scope.row.uploadedAt) }} / {{ fmtTime(scope.row.takenAt) }}</template>
      </el-table-column>
      <el-table-column label="ESOP 关联" width="180">
        <template #default="scope">步骤 {{ scope.row.executionStepId || '-' }} · 版本 {{ scope.row.sopVersionId || '-' }}</template>
      </el-table-column>
      <el-table-column label="当时文件标识（file_hash 举证 K07）" min-width="180" show-overflow-tooltip>
        <template #default="scope">
          <span class="mono">{{ scope.row.fileHash ? scope.row.fileHash.slice(0, 18) + '…' : '无哈希' }}</span>
          <div class="sub">fileId={{ scope.row.fileId || '-' }} / v={{ scope.row.fileVersionId || '-' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="可用性" width="150">
        <template #default="scope">
          <el-tooltip :content="avail(scope.row).reason" placement="top">
            <el-tag size="small" :type="avail(scope.row).tone">{{ avail(scope.row).label }}</el-tag>
          </el-tooltip>
        </template>
      </el-table-column>
    </el-table>

    <GapCard
      class="mt8"
      title="证据文件在线预览 / 不可用原因四分类展示"
      gap-no="FE-G65（原因分类待冻结）/ DMS 端点"
      detail="文件已删 / 无权限 / 物理对象缺失 / 版本不可解析四类原因，后端证据表当前只能给出 bindStatus、voidedFlag、fileId 三元组，细分原因未落。预览依赖 DMS 文件访问端点，不在本阶段引用清单内。"
      pending="FE-G65 冻结 + DMS 预览端点引用"
    />
    </template>
    <el-empty v-else description="当前账号缺少参数与证据追溯权限（未发起请求）" :image-size="60" />
  </div>
</template>

<style scoped>
.mb8 {
  margin-bottom: 8px;
}
.mt8 {
  margin-top: 8px;
}
.sec-title {
  font-weight: 600;
  margin: 12px 0 8px;
}
.mono {
  font-family: monospace;
  font-size: 12px;
}
.sub {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}
:deep(.row-focus) {
  background: var(--el-color-warning-light-9);
}
</style>
