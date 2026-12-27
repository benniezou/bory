<script setup lang="ts" name="EsopMatchResultPanel">
/**
 * ESOP 匹配结果展示（FE-03-02/03/04/05 共用渲染层）
 *
 * - 裁决四态互斥 + 兜底/归并/安全必需正交标记（Z01）；不出现 SUPERSEDED 结果态（Z02）。
 * - 主状态五态文案映射（Z04）；EMPTY 时安全类缺失单独告警（FE-T16，缺失 ≠ 豁免）。
 * - 冲突分区 OBSERVE 提示（Z03）：冲突候选不入选、其余照常展示、不阻断；本页只读，
 *   不改规则、不手工指定 SOP（FE-03-04），修正走规则配置页。
 * - Z09 算法版本（matchRuleVersion）与规则行链版本分列展示；Z10 幂等键/三计数/快照三件套留痕。
 * - 逐维度 MATCH/NO_MATCH/NOT_REQUIRED：dimensionResults 为结构化对象数组
 *   （EsopMatchResultVO.DimensionResultVO：维度/输入值/规则值/匹配方式/判定/说明），
 *   候选级=主命中规则口径，规则行级=该行 evaluation 段（M12 历史不重查）；
 *   候选无结构化段时回落 matchReason 文本（回放历史行即无该段）。
 */
import type { EsopMatchCandidate, EsopMatchDimensionResult, EsopMatchResult, EsopMatchRuleRef } from '@/api/mes/esop/esopMatch'

const props = defineProps<{
  result: EsopMatchResult | null
  loading?: boolean
  /** 动作口径标注：模拟(重算) / 正式(幂等落库) / 回放(只读快照恒等) —— Z06 三动作语义不可混 */
  actionLabel?: string
  actionTip?: string
}>()

const { mes_esop_match_status, mes_esop_candidate_status } = useDict('mes_esop_match_status', 'mes_esop_candidate_status')

const statusText: Record<string, string> = {
  SUCCESS: '匹配成功',
  EMPTY: '无适用 SOP',
  CONFLICT: '存在版本冲突（不阻断）',
  INCOMPLETE_CONTEXT: '生产上下文不完整',
  ERROR: '匹配异常',
}

const dimLabel: Record<string, string> = {
  product: '产品',
  productSeries: '产品系列',
  productCategory: '产品类别',
  operation: '工序',
  bom: 'BOM 版本',
  routing: '工艺路线',
  routingVersion: '路线版本',
  equipmentType: '设备类型',
  equipment: '指定设备',
  moldType: '模具类型',
  mold: '指定模具',
  workstation: '工位',
}

const verdictTag: Record<string, string> = {
  MATCH: 'success',
  NO_MATCH: 'danger',
  NOT_REQUIRED: 'info',
}

const verdictText: Record<string, string> = {
  MATCH: '符合',
  NO_MATCH: '不符',
  NOT_REQUIRED: '未要求',
}

/** 候选行可用的逐维度判定（结构化对象数组）：候选级优先，其次任一命中规则携带 */
function dimsOf(row: EsopMatchCandidate): EsopMatchDimensionResult[] | null {
  if (row.dimensionResults && row.dimensionResults.length) return row.dimensionResults
  const withDims = (row.hitRules || []).find((r: EsopMatchRuleRef) => r.dimensionResults && r.dimensionResults.length)
  return withDims?.dimensionResults?.length ? withDims.dimensionResults : null
}

/** 维度行：输入值/规则值缺失显式标注（缺失≠通配，不显示为"不限"） */
function dimRowsOf(dims: EsopMatchDimensionResult[] | null): Array<{
  name: string
  dimension?: string
  inputValue: string
  ruleValue: string
  matchMode?: string
  verdict: string
  description?: string
}> {
  if (!dims) return []
  return dims.map((d: EsopMatchDimensionResult) => ({
    name: dimLabel[d.dimension || ''] || d.dimension || '-',
    dimension: d.dimension,
    inputValue: d.inputValue ?? '（缺失）',
    ruleValue: d.ruleValue ?? '（未声明）',
    matchMode: d.matchMode,
    verdict: d.matchState || '',
    description: d.description,
  }))
}

function dimRows(row: EsopMatchCandidate) {
  return dimRowsOf(dimsOf(row))
}

/** 规则行自身的逐维判定（命中规则表展开列） */
function ruleDims(rule: EsopMatchRuleRef) {
  return dimRowsOf(rule.dimensionResults || null)
}

function hasSafetyMissing(): boolean {
  // EMPTY + 候选中存在安全必需标记被拒/缺失时强化告警；缺判定输入时给出通用提醒（C05）
  if (!props.result) return false
  return props.result.matchStatus === 'EMPTY'
}
</script>

<template>
  <div v-loading="props.loading">
    <template v-if="result">
      <!-- 动作口径与状态横幅 -->
      <el-alert
        v-if="actionLabel"
        :type="result.matchStatus === 'ERROR' ? 'error' : result.matchStatus === 'CONFLICT' ? 'warning' : 'info'"
        :closable="false"
        show-icon
        :title="`${actionLabel}${actionTip ? '：' + actionTip : ''}`"
        style="margin-bottom: 10px"
      />
      <el-alert
        v-if="result.matchStatus === 'CONFLICT'"
        type="warning"
        :closable="false"
        show-icon
        title="首期 OBSERVE（Z03/M13）：同一 SOP 不同版本同时命中，两版本都留痕、都不入选；其余无冲突 SOP 照常展示，本次匹配不阻断生产。本页不改规则、不手工指定 SOP——修正请回到「ESOP 适用规则」页修订后重新测试。"
        style="margin-bottom: 10px"
      />
      <el-alert
        v-if="result.matchStatus === 'INCOMPLETE_CONTEXT'"
        type="error"
        :closable="false"
        show-icon
        title="上下文不完整：仅必需维度（产品/工序/时间/来源）缺失触发本态；路线、BOM、设备、模具、工位缺失不判不完整（缺失 ≠ 通配，也不得自动显示为不限）。请补齐必需项后重试。"
        style="margin-bottom: 10px"
      />
      <el-alert
        v-if="hasSafetyMissing()"
        type="warning"
        :closable="false"
        show-icon
        title="无适用 SOP：请核对缺失原因；安全类 SOP 缺失须单独跟进，缺失不等于豁免（FE-T16/C05）。"
        style="margin-bottom: 10px"
      />

      <!-- 结果头：幂等键 / 三计数 / 快照三件套 / 算法版本（Z09/Z10，审计留痕） -->
      <el-descriptions :column="3" border size="small" style="margin-bottom: 12px">
        <el-descriptions-item label="匹配记录 ID">{{ result.matchId || '（模拟未落主表）' }}</el-descriptions-item>
        <el-descriptions-item label="主状态">
          <dict-tag :options="mes_esop_match_status" :value="result.matchStatus" />
          <span style="margin-left: 6px; color: #909399">{{ statusText[result.matchStatus || ''] || '' }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="模式">{{ result.matchMode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="幂等键 requestKey">
          <span style="word-break: break-all">{{ result.requestKey || '-' }}</span>
        </el-descriptions-item>
        <el-descriptions-item label="算法版本 matchRuleVersion（非规则行链版本，Z09）">{{ result.matchRuleVersion || '-' }}</el-descriptions-item>
        <el-descriptions-item label="上下文来源 / 时刻">{{ result.contextSource || '-' }} / {{ result.contextTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="候选数">{{ result.candidateCount ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="选中数">{{ result.selectedCount ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="冲突数">{{ result.conflictCount ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="快照哈希">{{ result.snapshotHash || '-' }}</el-descriptions-item>
        <el-descriptions-item label="快照结构版本">{{ result.snapshotSchemaVersion || '-' }}</el-descriptions-item>
        <el-descriptions-item label="快照时间">{{ result.snapshotTime || '-' }}</el-descriptions-item>
        <el-descriptions-item v-if="result.errorCode || result.errorMessage" label="错误码 / 说明">
          {{ result.errorCode || '-' }} {{ result.errorMessage || '' }}
        </el-descriptions-item>
      </el-descriptions>

      <el-collapse v-if="result.inputSnapshot" style="margin-bottom: 12px">
        <el-collapse-item title="输入上下文快照（九要素，只读；回放/举证消费，不回写订单）">
          <pre style="white-space: pre-wrap; word-break: break-all; font-size: 12px; margin: 0">{{ result.inputSnapshot }}</pre>
        </el-collapse-item>
      </el-collapse>

      <!-- FE-03-02 候选 SOP 列表：全部候选（含未入选者及原因，FE-T13） -->
      <div style="font-weight: 600; margin-bottom: 6px">全部候选（{{ result.candidates?.length || 0 }}）</div>
      <el-table :data="result.candidates || []" border size="small" row-key="matchItemId" style="margin-bottom: 14px">
        <el-table-column type="expand">
          <template #default="scope">
            <div style="padding: 8px 20px">
              <div style="margin-bottom: 8px">
                <b>入选/排除原因：</b>{{ scope.row.matchReason || '-' }}
              </div>
              <!-- 逐维度检查表（FE-03-03）：输入值/规则值/匹配态/说明；NOT_REQUIRED（未配置限制）与 NO_MATCH（配置但不符）必须可区分 -->
              <template v-if="dimRows(scope.row).length">
                <div style="font-weight: 600; margin-bottom: 4px">逐维度判定（候选级=主命中规则口径，快照重渲染不重算）</div>
                <el-table :data="dimRows(scope.row)" border size="small" style="margin-bottom: 8px">
                  <el-table-column label="检查项" prop="name" min-width="110" />
                  <el-table-column label="输入值" prop="inputValue" min-width="120" show-overflow-tooltip />
                  <el-table-column label="规则值" prop="ruleValue" min-width="120" show-overflow-tooltip />
                  <el-table-column label="匹配方式" width="90" align="center">
                    <template #default="s">{{ s.row.matchMode || '-' }}</template>
                  </el-table-column>
                  <el-table-column label="判定" width="100" align="center">
                    <template #default="s">
                      <el-tag :type="(verdictTag[s.row.verdict] as any) || 'info'" size="small">
                        {{ verdictText[s.row.verdict] || s.row.verdict || '-' }}
                      </el-tag>
                    </template>
                  </el-table-column>
                  <el-table-column label="说明" prop="description" min-width="180" show-overflow-tooltip>
                    <template #default="s">{{ s.row.description || '-' }}</template>
                  </el-table-column>
                </el-table>
              </template>
              <el-alert
                v-else
                type="info"
                :closable="false"
                title="该候选行无结构化逐维度段（历史落库行无 evaluation 快照），当前以 matchReason 文本解释。"
                style="margin-bottom: 8px"
              />
              <div style="font-weight: 600; margin-bottom: 4px">命中规则（全部，不止主规则；含逐规则 evaluation 段 M12）</div>
              <el-table :data="scope.row.hitRules || []" border size="small" max-width="960px">
                <el-table-column type="expand">
                  <template #default="rs">
                    <div style="padding: 6px 16px">
                      <template v-if="ruleDims(rs.row).length">
                        <div style="font-weight: 600; margin-bottom: 4px">本规则行逐维度判定</div>
                        <el-table :data="ruleDims(rs.row)" border size="small">
                          <el-table-column label="检查项" prop="name" min-width="110" />
                          <el-table-column label="输入值" prop="inputValue" min-width="120" show-overflow-tooltip />
                          <el-table-column label="规则值" prop="ruleValue" min-width="120" show-overflow-tooltip />
                          <el-table-column label="匹配方式" width="90" align="center">
                            <template #default="s">{{ s.row.matchMode || '-' }}</template>
                          </el-table-column>
                          <el-table-column label="判定" width="100" align="center">
                            <template #default="s">
                              <el-tag :type="(verdictTag[s.row.verdict] as any) || 'info'" size="small">
                                {{ verdictText[s.row.verdict] || s.row.verdict || '-' }}
                              </el-tag>
                            </template>
                          </el-table-column>
                          <el-table-column label="说明" prop="description" min-width="180" show-overflow-tooltip>
                            <template #default="s">{{ s.row.description || '-' }}</template>
                          </el-table-column>
                        </el-table>
                      </template>
                      <div v-else style="font-size: 12px; color: #909399">该规则行快照无 evaluation 结构化段。</div>
                    </div>
                  </template>
                </el-table-column>
                <el-table-column label="规则编号" prop="applicabilityCode" min-width="150" />
                <el-table-column label="规则行 ID" prop="applicabilityId" width="180" show-overflow-tooltip />
                <el-table-column label="主命中" width="90" align="center">
                  <template #default="s">
                    <el-tag v-if="s.row.primary" type="success" size="small">主规则</el-tag>
                    <span v-else>-</span>
                  </template>
                </el-table-column>
                <el-table-column label="当时优先级" prop="rulePriority" width="110" align="center" />
                <el-table-column label="逐维段" width="90" align="center">
                  <template #default="s">{{ ruleDims(s.row).length ? ruleDims(s.row).length + ' 维' : '—' }}</template>
                </el-table-column>
              </el-table>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="SOP 编号" prop="sopCode" width="130" show-overflow-tooltip />
        <el-table-column label="SOP 名称" prop="sopName" min-width="150" show-overflow-tooltip />
        <el-table-column label="版本" prop="versionNo" width="90" align="center">
          <template #default="scope">{{ scope.row.versionNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="裁决态（四态互斥，Z01）" width="140" align="center">
          <template #default="scope">
            <dict-tag :options="mes_esop_candidate_status" :value="scope.row.candidateStatus" />
          </template>
        </el-table-column>
        <el-table-column label="正交标记（可叠加）" min-width="180">
          <template #default="scope">
            <el-tag v-if="scope.row.fallbackFlag" type="warning" size="small" style="margin-right: 4px">兜底命中</el-tag>
            <el-tag v-if="scope.row.duplicateMergedFlag" size="small" style="margin-right: 4px">多规则归并</el-tag>
            <el-tag v-if="scope.row.safetyMandatoryFlag" type="danger" size="small">安全/必需</el-tag>
            <span v-if="!scope.row.fallbackFlag && !scope.row.duplicateMergedFlag && !scope.row.safetyMandatoryFlag">-</span>
          </template>
        </el-table-column>
        <el-table-column label="命中条数" prop="matchedRuleCount" width="90" align="center" />
        <el-table-column label="主命中规则" width="150" show-overflow-tooltip>
          <template #default="scope">{{ scope.row.primaryApplicabilityCode || '-' }}</template>
        </el-table-column>
        <el-table-column width="100" align="center">
          <template #header>
            精确度
            <el-tooltip placement="top" content="specificity_score：归并排序的解释指标（Y01/FE-T14），不是跨 SOP 竞争/淘汰分。">
              <el-icon><question-filled /></el-icon>
            </el-tooltip>
          </template>
          <template #default="scope">{{ scope.row.specificityScore ?? '-' }}</template>
        </el-table-column>
      </el-table>

      <!-- 冲突分区（VERSION_CONFLICT 单独成区，OBSERVE 提示已置顶） -->
      <template v-if="result.conflicts?.length">
        <div style="font-weight: 600; margin-bottom: 6px">冲突分区（同 SOP 不同版本同时命中，两版本都留痕都不入选）</div>
        <el-table :data="result.conflicts" border size="small" style="margin-bottom: 14px">
          <el-table-column label="SOP" min-width="200" show-overflow-tooltip>
            <template #default="scope">{{ [scope.row.sopCode, scope.row.sopName].filter(Boolean).join(' - ') }}</template>
          </el-table-column>
          <el-table-column label="版本" prop="versionNo" width="100" align="center" />
          <el-table-column label="主命中规则" prop="primaryApplicabilityCode" width="160" show-overflow-tooltip />
          <el-table-column label="冲突说明 / 建议" min-width="260" show-overflow-tooltip>
            <template #default="scope">{{ scope.row.matchReason || '-' }}（建议：回规则页核对该 SOP 行链区间与版本绑定后重测）</template>
          </el-table-column>
        </el-table>
      </template>

      <!-- 解释链 -->
      <template v-if="result.explanations?.length">
        <div style="font-weight: 600; margin-bottom: 6px">匹配解释</div>
        <el-timeline style="padding-left: 4px">
          <el-timeline-item v-for="(ex, i) in result.explanations" :key="i" size="small">{{ ex }}</el-timeline-item>
        </el-timeline>
      </template>
    </template>
    <el-empty v-else description="尚无结果：执行模拟 / 正式匹配 / 历史回放后在此展示" />
  </div>
</template>
