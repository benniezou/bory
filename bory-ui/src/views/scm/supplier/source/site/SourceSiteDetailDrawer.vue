<script setup lang="ts" name="SourceSiteDetailDrawer">
/**
 * 生产地点详情抽屉
 *
 * - 基本信息 + 版本历史（快照 JSON 与摘要）
 */
import { getScmSupplierSourceSite, listScmSupplierSourceSiteVersions } from '@/api/scm/supplier/source'
import type { ScmSupplierSourceSite, ScmSupplierSourceSiteVersion } from '@/types/api/scm/supplier/source'
import { formatAddress, prettySnapshot } from '../../site/shared'
import {
  sourceSiteStatusLabel,
  sourceSiteStatusTagType,
  verificationStatusLabel,
  verificationStatusTagType,
} from '../shared'

const visible = ref(false)
const loading = ref(false)
const detail = ref<ScmSupplierSourceSite>({})
const versions = ref<ScmSupplierSourceSiteVersion[]>([])

function open(siteId: string) {
  detail.value = {}
  versions.value = []
  visible.value = true
  loading.value = true
  Promise.all([getScmSupplierSourceSite(siteId), listScmSupplierSourceSiteVersions(siteId)])
    .then(([detailRes, versionRes]) => {
      detail.value = detailRes.data || {}
      versions.value = versionRes.data || []
    })
    .catch(() => {})
    .finally(() => {
      loading.value = false
    })
}

defineExpose({ open })
</script>

<template>
  <el-drawer
    v-model="visible"
    :title="detail.sourceSiteName ? `生产地点 - ${detail.sourceSiteName}` : '生产地点详情'"
    size="70%"
    append-to-body
    destroy-on-close
  >
    <div v-loading="loading">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="地点编码">{{ detail.sourceSiteCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="地点名称">{{ detail.sourceSiteName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="所属来源主体ID">{{ detail.sourceId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="地点状态">
          <el-tag v-if="detail.siteStatus" :type="sourceSiteStatusTagType(detail.siteStatus)" effect="plain">
            {{ sourceSiteStatusLabel(detail.siteStatus) }}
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
        <el-descriptions-item label="版本号">{{ detail.version ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="详细地址" :span="2">{{ formatAddress(detail) }}</el-descriptions-item>
        <el-descriptions-item label="生产范围" :span="2">{{ detail.productionScope || '-' }}</el-descriptions-item>
        <el-descriptions-item label="当前版本ID">{{ detail.currentVersionId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ detail.createdAt || '-' }}</el-descriptions-item>
      </el-descriptions>

      <el-divider content-position="left">版本历史</el-divider>
      <el-table :data="versions" border>
        <el-table-column type="expand">
          <template #default="scope">
            <pre class="snapshot-json">{{ prettySnapshot(scope.row.siteSnapshot) }}</pre>
          </template>
        </el-table-column>
        <el-table-column label="版本号" align="center" prop="versionNo" width="90" />
        <el-table-column label="变更原因" align="left" prop="changeReason" min-width="180" :show-overflow-tooltip="true">
          <template #default="scope">{{ scope.row.changeReason || '-' }}</template>
        </el-table-column>
        <el-table-column label="快照摘要" align="left" prop="snapshotDigest" min-width="180" :show-overflow-tooltip="true" />
        <el-table-column label="生效时间" align="center" prop="effectiveAt" width="170" />
        <el-table-column label="创建时间" align="center" prop="createdAt" width="170" />
      </el-table>
    </div>
  </el-drawer>
</template>

<style scoped>
.snapshot-json {
  margin: 0;
  padding: 8px 12px;
  max-height: 320px;
  overflow: auto;
  font-size: 12px;
  line-height: 1.5;
  background: #f5f7fa;
  border-radius: 4px;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
