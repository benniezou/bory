<script setup lang="ts" name="RelDetailDrawer">
/**
 * 供应商-生产来源关系详情抽屉
 *
 * - 详情 + 同一供应商/来源/关系类型下全部版本历史
 */
import { getScmSupplierSourceRelation, listScmSupplierSourceRelationHistory } from '@/api/scm/supplier/source'
import type { ScmSupplierSourceRelation } from '@/types/api/scm/supplier/source'
import {
  relationshipStatusLabel,
  relationshipStatusTagType,
  relationshipTypeLabel,
  verificationStatusLabel,
  verificationStatusTagType,
} from '../shared'

const visible = ref(false)
const loading = ref(false)
const detail = ref<ScmSupplierSourceRelation>({})
const history = ref<ScmSupplierSourceRelation[]>([])

function open(relId: string) {
  detail.value = {}
  history.value = []
  visible.value = true
  loading.value = true
  Promise.all([getScmSupplierSourceRelation(relId), listScmSupplierSourceRelationHistory(relId)])
    .then(([detailRes, historyRes]) => {
      detail.value = detailRes.data || {}
      history.value = historyRes.data || []
    })
    .catch(() => {})
    .finally(() => {
      loading.value = false
    })
}

defineExpose({ open })
</script>

<template>
  <el-drawer v-model="visible" title="生产来源关系详情" size="70%" append-to-body destroy-on-close>
    <div v-loading="loading">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="供应商ID">{{ detail.supplierId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="来源主体ID">{{ detail.sourceId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="合作关系类型">{{ relationshipTypeLabel(detail.relationshipType) }}</el-descriptions-item>
        <el-descriptions-item label="关系状态">
          <el-tag v-if="detail.relationshipStatus" :type="relationshipStatusTagType(detail.relationshipStatus)" effect="plain">
            {{ relationshipStatusLabel(detail.relationshipStatus) }}
          </el-tag>
          <span v-else>-</span>
        </el-descriptions-item>
        <el-descriptions-item label="验证状态">
          <el-tag
            v-if="detail.verificationStatus"
            :type="verificationStatusTagType(detail.verificationStatus)"
            effect="plain"
          >
            {{ verificationStatusLabel(detail.verificationStatus) }}
          </el-tag>
          <span v-else>-</span>
        </el-descriptions-item>
        <el-descriptions-item label="是否当前">{{ detail.isCurrent === 1 ? '是' : '否' }}</el-descriptions-item>
        <el-descriptions-item label="授权编号">{{ detail.authorizationNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="授权文件ID">{{ detail.authorizationFileId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="生效时间">{{ detail.effectiveAt || '-' }}</el-descriptions-item>
        <el-descriptions-item label="失效时间">{{ detail.expireAt || '-' }}</el-descriptions-item>
        <el-descriptions-item label="版本号">{{ detail.versionNo ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ detail.createdAt || '-' }}</el-descriptions-item>
      </el-descriptions>

      <el-divider content-position="left">版本历史</el-divider>
      <el-table :data="history" border>
        <el-table-column label="版本号" align="center" prop="versionNo" width="80" />
        <el-table-column label="关系状态" align="center" width="100">
          <template #default="scope">
            <el-tag :type="relationshipStatusTagType(scope.row.relationshipStatus)" effect="plain" size="small">
              {{ relationshipStatusLabel(scope.row.relationshipStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="验证状态" align="center" width="100">
          <template #default="scope">
            <el-tag :type="verificationStatusTagType(scope.row.verificationStatus)" effect="plain" size="small">
              {{ verificationStatusLabel(scope.row.verificationStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="授权编号" align="left" prop="authorizationNo" min-width="130" :show-overflow-tooltip="true">
          <template #default="scope">{{ scope.row.authorizationNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="授权文件ID" align="left" prop="authorizationFileId" width="160" :show-overflow-tooltip="true">
          <template #default="scope">{{ scope.row.authorizationFileId || '-' }}</template>
        </el-table-column>
        <el-table-column label="生效时间" align="center" prop="effectiveAt" width="165" />
        <el-table-column label="失效时间" align="center" prop="expireAt" width="165">
          <template #default="scope">{{ scope.row.expireAt || '-' }}</template>
        </el-table-column>
        <el-table-column label="是否当前" align="center" width="90">
          <template #default="scope">
            <el-tag :type="scope.row.isCurrent === 1 ? 'success' : 'info'" effect="plain" size="small">
              {{ scope.row.isCurrent === 1 ? '是' : '否' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" align="center" prop="createdAt" width="165" />
      </el-table>
    </div>
  </el-drawer>
</template>
