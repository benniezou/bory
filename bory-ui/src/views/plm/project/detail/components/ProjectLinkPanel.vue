<script setup lang="ts" name="ProjectLinkChangePanel">
/**
 * 工作台-关联变更（A04：MES 生产工单 / QMS 检验任务 / EAM 设备维修 与项目的关联留痕）
 *
 * - 只读时间线：GET /pm/project/{projectId}/link-changes，权限 pm:project:link:query
 * - 关联/改绑/解绑/继承写入口归属源域（MES/QMS/EAM）独立受控动作，PM 侧不提供写操作
 * - 无权限时不发起请求并显式提示；空数据如实展示
 */
import type { ProjectLinkChange } from '@/types/api/plm/deliverable'
import { listProjectLinkChanges } from '@/api/plm/deliverable'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{ projectId: string }>()

const canQuery = checkPermi(['pm:project:link:query'])

const loading = ref(false)
const rows = ref<ProjectLinkChange[]>([])

function load() {
  if (!props.projectId || !canQuery) {
    rows.value = []
    return
  }
  loading.value = true
  listProjectLinkChanges(props.projectId)
    .then((res) => {
      rows.value = res.data || []
    })
    .catch(() => {
      rows.value = []
    })
    .finally(() => {
      loading.value = false
    })
}

watch(() => props.projectId, load, { immediate: true })

const bizTypeLabel = (value?: string) => {
  if (value === 'MES_ORDER') return 'MES 生产工单'
  if (value === 'QMS_TASK') return 'QMS 检验任务'
  if (value === 'EAM_REPAIR') return 'EAM 设备维修'
  return value || '-'
}

const changeTypeLabel = (value?: string) => {
  if (value === 'BIND') return '首次关联'
  if (value === 'REBIND') return '改绑项目'
  if (value === 'UNBIND') return '解除关联'
  return value || '-'
}

const changeTypeTag = (value?: string) => {
  if (value === 'BIND') return 'success'
  if (value === 'REBIND') return 'warning'
  if (value === 'UNBIND') return 'danger'
  return 'info'
}

const sourceLabel = (value?: string) => (value === 'SYSTEM' ? '系统自动（继承/级联）' : value === 'MANUAL' ? '人工操作' : value || '-')

function fmtTime(value?: string): string {
  return value ? String(value).replace('T', ' ').replace(/\.\d+$/, '').slice(0, 19) : '-'
}
</script>

<template>
  <div v-loading="loading">
    <el-alert type="info" :closable="false" show-icon class="mb8">
      <template #title>
        关联变更留痕只读展示：MES 生产工单 / QMS 检验任务 / EAM 设备维修 的关联、改绑、解绑及系统继承/级联均全量留痕；
        写操作在对应业务域受控入口完成，PM 侧不提供直接修改。
      </template>
    </el-alert>
    <el-alert v-if="!canQuery" type="warning" :closable="false" class="mb8">
      <template #title>当前账号缺少项目关联变更查询权限（pm:project:link:query），未发起请求。</template>
    </el-alert>
    <template v-else>
      <div class="panel-toolbar">
        <span class="toolbar-tip">共 {{ rows.length }} 条关联变更（按变更时间倒序，最多展示最近 500 条）</span>
        <div class="toolbar-right">
          <el-button size="small" @click="load">刷新</el-button>
        </div>
      </div>
      <el-table :data="rows" size="small" border empty-text="暂无关联变更记录">
        <el-table-column label="变更时间" width="165">
          <template #default="{ row }">{{ fmtTime(row.changeTime) }}</template>
        </el-table-column>
        <el-table-column label="变更类型" width="105" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="changeTypeTag(row.changeType) as any">{{ changeTypeLabel(row.changeType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="业务域" width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ bizTypeLabel(row.bizType) }}</template>
        </el-table-column>
        <el-table-column label="业务单号 / ID" width="170" show-overflow-tooltip>
          <template #default="{ row }">{{ row.bizNo || ('#' + row.bizId) }}</template>
        </el-table-column>
        <el-table-column label="原项目ID" width="110" align="center">
          <template #default="{ row }">{{ row.oldProjectId || '-' }}</template>
        </el-table-column>
        <el-table-column label="新项目ID" width="110" align="center">
          <template #default="{ row }">{{ row.newProjectId || '-' }}</template>
        </el-table-column>
        <el-table-column label="变更原因" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.changeReason || '-' }}</template>
        </el-table-column>
        <el-table-column label="审批单号" width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.approvalNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作人" width="130" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.operatorName || row.operatorId || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="来源" width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ sourceLabel(row.source) }}</template>
        </el-table-column>
        <el-table-column label="扩展载荷" width="150" show-overflow-tooltip>
          <template #default="{ row }">{{ row.extPayload || '-' }}</template>
        </el-table-column>
      </el-table>
    </template>
  </div>
</template>

<style scoped>
.mb8 {
  margin-bottom: 8px;
}
.panel-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}
.toolbar-tip {
  font-size: 12px;
  color: #909399;
}
.toolbar-right {
  margin-left: auto;
}
</style>
