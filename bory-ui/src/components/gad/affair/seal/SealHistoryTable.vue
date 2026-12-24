<script setup lang="ts">
import { formatDateTime } from '@/utils/gad/common/display'
import {
  sealHistoryActionLabel,
  sealHistoryDimensionLabel,
  sealHistoryStatusLabel,
  type SealHistoryVO
} from '@/types/gad/affair/seal'

/** 印章域状态历史表格：展示状态变化、字段调整与操作人信息（不含审批）。 */
const props = withDefaults(
  defineProps<{
    rows?: SealHistoryVO[]
    loading?: boolean
    statusLabel?: (dimension?: string | null, code?: string | null) => string
  }>(),
  {
    rows: () => [],
    loading: false,
    statusLabel: undefined
  }
)

function formatStatus(row: SealHistoryVO, value?: string | null): string {
  if (props.statusLabel) {
    return props.statusLabel(row.statusDimension, value)
  }
  return sealHistoryStatusLabel(row.statusDimension, value)
}

function operatorText(row: SealHistoryVO): string {
  if (row.operatorName) return row.operatorName
  return row.operatorId || '—'
}
</script>

<template>
  <el-table v-loading="loading" :data="rows" size="small" border max-height="420">
    <el-table-column label="操作时间" width="170">
      <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
    </el-table-column>
    <el-table-column label="维度" width="100">
      <template #default="{ row }">{{ sealHistoryDimensionLabel(row.statusDimension) }}</template>
    </el-table-column>
    <el-table-column label="动作" width="130">
      <template #default="{ row }">{{ sealHistoryActionLabel(row.actionCode) }}</template>
    </el-table-column>
    <el-table-column label="状态变化" min-width="200">
      <template #default="{ row }">
        <span>{{ formatStatus(row, row.fromStatus) }}</span>
        <span class="seal-history__arrow">→</span>
        <span>{{ formatStatus(row, row.toStatus) }}</span>
      </template>
    </el-table-column>
    <el-table-column label="操作人" width="140">
      <template #default="{ row }">{{ operatorText(row) }}</template>
    </el-table-column>
    <el-table-column label="原因/说明" min-width="220" show-overflow-tooltip>
      <template #default="{ row }">{{ row.reason || '—' }}</template>
    </el-table-column>
  </el-table>
</template>

<style scoped>
.seal-history__arrow {
  margin: 0 6px;
  color: var(--el-text-color-secondary);
}
</style>
