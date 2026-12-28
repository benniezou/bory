<script setup lang="ts" name="ProjectDeliverablePanel">
/** 工作台-交付物：项目交付物清单（维护入口跳转交付物页） */
import { useRouter } from 'vue-router'
import type { ProjectDeliverable } from '@/types/api/plm/deliverable'
import { listDeliverable } from '@/api/plm/deliverable'
import { useUserOptions } from '../../../shared/useUserOptions'
import { dictLabel, toDateText } from '../../../shared/utils'
import { checkPermi } from '@/utils/permission'
import DeliverableDetailDrawer from '../../../deliverable/components/DeliverableDetailDrawer.vue'

const props = defineProps<{ projectId: string }>()
const router = useRouter()
const { userName } = useUserOptions()
const canQueryDetail = checkPermi(['pm:deliverable:query'])
const detailVisible = ref(false)
const detailId = ref<string>()

function openDetail(row: ProjectDeliverable) {
  if (!row.id) return
  detailId.value = row.id
  detailVisible.value = true
}

const sourceTypeLabel = (value?: string) => {
  if (value === 'REFERENCE') return 'REFERENCE'
  if (value === 'NATIVE') return 'NATIVE'
  return value || '-'
}
const { erp_pm_deliverable_type, erp_pm_deliverable_review_status, erp_pm_delivery_status } = useDict(
  'erp_pm_deliverable_type',
  'erp_pm_deliverable_review_status',
  'erp_pm_delivery_status',
)

const loading = ref(false)
const rows = ref<ProjectDeliverable[]>([])

function load() {
  loading.value = true
  listDeliverable({ pageNum: 1, pageSize: 100, projectId: props.projectId })
    .then((res) => {
      rows.value = res.rows || []
    })
    .finally(() => {
      loading.value = false
    })
}

function openDeliverablePage() {
  router.push({ path: '/project/quality/deliverable', query: { projectId: props.projectId } })
}

load()
</script>

<template>
  <div v-loading="loading">
    <div class="panel-toolbar">
      <span class="toolbar-tip">共 {{ rows.length }} 个交付物</span>
      <div class="toolbar-right">
        <el-button link type="primary" @click="openDeliverablePage">进入交付物管理</el-button>
      </div>
    </div>

    <el-table :data="rows" size="small" border>
      <el-table-column label="交付物编号" prop="deliverableCode" width="150" show-overflow-tooltip />
      <el-table-column label="交付物名称" prop="deliverableName" min-width="180" show-overflow-tooltip />
      <el-table-column label="类型" width="100" align="center">
        <template #default="{ row }">{{ dictLabel(erp_pm_deliverable_type, row.deliverableType) }}</template>
      </el-table-column>
      <el-table-column label="交付模式" width="105" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="row.sourceType === 'REFERENCE' ? 'warning' : 'info'" effect="plain">
            {{ sourceTypeLabel(row.sourceType) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="必需/验收" width="100" align="center">
        <template #default="{ row }">
          {{ Number(row.requiredFlag) === 1 ? '必需' : '可选' }}/{{ Number(row.acceptRequired) === 1 ? '需验收' : '免验收' }}
        </template>
      </el-table-column>
      <el-table-column label="业务版本" prop="versionNo" width="80" align="center" />
      <el-table-column label="责任人" width="90" align="center">
        <template #default="{ row }">{{ userName(row.ownerUserId) }}</template>
      </el-table-column>
      <el-table-column label="审核状态" width="100" align="center">
        <template #default="{ row }">{{ dictLabel(erp_pm_deliverable_review_status, row.reviewStatus) }}</template>
      </el-table-column>
      <el-table-column label="交付状态" width="100" align="center">
        <template #default="{ row }">{{ dictLabel(erp_pm_delivery_status, row.deliveryStatus) }}</template>
      </el-table-column>
      <el-table-column label="实际交付" width="100" align="center">
        <template #default="{ row }">{{ toDateText(row.deliveredAt) }}</template>
      </el-table-column>
      <el-table-column v-if="canQueryDetail" label="操作" width="80" align="center" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && rows.length === 0" description="暂无交付物" :image-size="60" />

    <DeliverableDetailDrawer
      v-model="detailVisible"
      :deliverable-id="detailId"
      :user-name-fn="userName"
      @changed="load"
    />
  </div>
</template>

<style scoped>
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
