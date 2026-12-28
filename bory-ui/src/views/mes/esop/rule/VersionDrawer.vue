<script setup lang="ts" name="EsopRuleVersionDrawer">
/**
 * 规则行链版本抽屉（FE-02-05）
 *
 * - 版本 = 同 applicability_code 多行 + 生效区间渲染（Y10，非独立版本表）。
 * - 历史行只读；区间左闭右开 [effective, expire)（Y11）。
 * - 每行可反查历史命中（match_item_rule 追加引用；解释不重查当前规则状态，M12）——
 *   列表展示快照哈希/快照时间，快照原文弹层只读。
 */
import { listRuleHits, listRuleVersions, type EsopRule, type EsopRuleHitRef } from '@/api/mes/esop/rule'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{ modelValue: boolean; applicabilityCode?: string }>()
const emit = defineEmits<{ (e: 'update:modelValue', v: boolean): void }>()

const visible = computed({
  get: () => props.modelValue,
  set: (v: boolean) => emit('update:modelValue', v),
})

const { mes_esop_rule_status } = useDict('mes_esop_rule_status')

const loading = ref(false)
const versions = ref<EsopRule[]>([])
const hitsMap = reactive<Record<string, EsopRuleHitRef[]>>({})
const hitsLoading = reactive<Record<string, boolean>>({})
const canQueryHits = computed(() => checkPermi(['mes:esop:rule:query']))

function getList() {
  if (!props.applicabilityCode) return
  loading.value = true
  listRuleVersions(props.applicabilityCode)
    .then((res) => {
      versions.value = res.data || []
    })
    .finally(() => (loading.value = false))
}

watch(visible, (open: boolean) => {
  if (open) {
    Object.keys(hitsMap).forEach((k) => delete hitsMap[k])
    getList()
  }
})

/** 展开行时懒加载该规则行的历史命中引用 */
function onExpand(row: EsopRule, expandedRows: EsopRule[]) {
  if (!canQueryHits.value) return
  if (!expandedRows.includes(row) || !row.id || hitsMap[row.id]) return
  hitsLoading[row.id] = true
  listRuleHits(row.id)
    .then((res) => {
      hitsMap[row.id!] = res.data || []
    })
    .finally(() => (hitsLoading[row.id!] = false))
}

function rangeText(row: EsopRule): string {
  const left = row.effectiveTime || '-'
  const right = row.expireTime || '不设结束'
  return `[${left}, ${right})`
}
</script>

<template>
  <el-drawer v-model="visible" :title="`行链版本历史：${applicabilityCode || ''}`" size="72%" append-to-body>
    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="规则不可变（Y10）：调整=关旧区间+新草稿+发布，同编码多行即版本时间线；历史行只读、不回溯改写既有匹配结果。"
      style="margin-bottom: 12px"
    />
    <el-alert
      v-if="!canQueryHits"
      type="warning"
      :closable="false"
      show-icon
      title="当前账号缺少 mes:esop:rule:query（规则查询/历史命中）权限，历史命中子表不发起查询、展开列已隐藏；版本时间线仍可查看。"
      style="margin-bottom: 12px"
    />
    <el-table v-loading="loading" :data="versions" border row-key="id" @expand-change="onExpand">
      <el-table-column v-if="canQueryHits" type="expand">
        <template #default="scope">
          <div style="padding: 8px 24px">
            <div style="margin-bottom: 6px; font-weight: 600">历史命中（match_item_rule 追加引用，只读反查）</div>
            <el-table
              v-loading="hitsLoading[scope.row.id]"
              :data="hitsMap[scope.row.id] || []"
              border
              size="small"
              max-height="260"
            >
              <el-table-column label="匹配明细ID" prop="matchItemId" width="170" show-overflow-tooltip />
              <el-table-column label="规则编号" prop="applicabilityCode" width="150" show-overflow-tooltip />
              <el-table-column label="主命中" width="80" align="center">
                <template #default="s">
                  <el-tag v-if="s.row.isPrimary === 1" type="success" size="small">主规则</el-tag>
                  <span v-else>-</span>
                </template>
              </el-table-column>
              <el-table-column label="当时优先级" prop="rulePriority" width="100" align="center" />
              <el-table-column label="精确度分" prop="specificityScore" width="90" align="center" />
              <el-table-column label="快照哈希" prop="snapshotHash" min-width="160" show-overflow-tooltip />
              <el-table-column label="快照时间" prop="snapshotTime" width="160" align="center" />
              <el-table-column label="规则快照" width="90" align="center">
                <template #default="s">
                  <el-popover placement="left" width="420" trigger="click">
                    <template #reference><el-button link type="primary">查看</el-button></template>
                    <div style="max-height: 300px; overflow: auto; word-break: break-all; font-size: 12px">
                      {{ s.row.ruleSnapshot || '（快照为空）' }}
                    </div>
                  </el-popover>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="链内序号" prop="versionSeq" width="80" align="center">
        <template #default="scope">v{{ scope.row.versionSeq }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="scope">
          <dict-tag :options="mes_esop_rule_status" :value="scope.row.ruleStatus" />
        </template>
      </el-table-column>
      <el-table-column label="规则名称" prop="ruleName" min-width="150" show-overflow-tooltip />
      <el-table-column label="生效区间（左闭右开）" width="320">
        <template #default="scope">{{ rangeText(scope.row) }}</template>
      </el-table-column>
      <el-table-column label="优先级" prop="priority" width="80" align="center" />
      <el-table-column label="换版原因" prop="changeReason" min-width="160" show-overflow-tooltip>
        <template #default="scope">{{ scope.row.changeReason || '-' }}</template>
      </el-table-column>
      <el-table-column label="操作人/时间" width="200" show-overflow-tooltip>
        <template #default="scope">{{ scope.row.updateBy || scope.row.createBy }} {{ scope.row.gmtModified || '' }}</template>
      </el-table-column>
    </el-table>
  </el-drawer>
</template>
