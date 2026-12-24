<script setup lang="ts" name="SiteDetailDrawer">
/**
 * 供应商地点详情抽屉
 *
 * - 基本信息：详情接口返回的地点档案与当前用途
 * - 用途记录：可切换是否包含历史用途
 * - 版本历史：展示后端生成的快照 JSON 与摘要
 */
import {
  getScmSupplierSite,
  listScmSupplierSiteUsages,
  listScmSupplierSiteVersions,
} from '@/api/scm/supplier/site'
import type {
  ScmSupplierSite,
  ScmSupplierSiteUsage,
  ScmSupplierSiteVersion,
} from '@/types/api/scm/supplier/site'
import {
  formatAddress,
  prettySnapshot,
  siteStatusLabel,
  siteStatusTagType,
  siteUsageLabel,
} from './shared'

const visible = ref(false)
const loading = ref(false)
const usageLoading = ref(false)
const siteId = ref('')
const activeTab = ref('basic')
const includeUsageHistory = ref(false)
const detail = ref<ScmSupplierSite>({})
const usages = ref<ScmSupplierSiteUsage[]>([])
const versions = ref<ScmSupplierSiteVersion[]>([])

function open(id: string) {
  siteId.value = id
  activeTab.value = 'basic'
  includeUsageHistory.value = false
  detail.value = {}
  usages.value = []
  versions.value = []
  visible.value = true
  loading.value = true
  Promise.all([
    getScmSupplierSite(id),
    listScmSupplierSiteUsages(id, false),
    listScmSupplierSiteVersions(id),
  ])
    .then(([detailRes, usageRes, versionRes]) => {
      detail.value = detailRes.data || {}
      usages.value = usageRes.data || []
      versions.value = versionRes.data || []
    })
    .catch(() => {})
    .finally(() => {
      loading.value = false
    })
}

function reloadUsages() {
  if (!siteId.value) return
  usageLoading.value = true
  listScmSupplierSiteUsages(siteId.value, includeUsageHistory.value)
    .then((res) => {
      usages.value = res.data || []
    })
    .catch(() => {})
    .finally(() => {
      usageLoading.value = false
    })
}

defineExpose({ open })
</script>

<template>
  <el-drawer
    v-model="visible"
    :title="detail.siteName ? `供应商地点 - ${detail.siteName}` : '供应商地点详情'"
    size="70%"
    append-to-body
    destroy-on-close
  >
    <div v-loading="loading">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="地点编码">{{ detail.siteCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="地点状态">
          <el-tag v-if="detail.status" :type="siteStatusTagType(detail.status)" effect="plain">
            {{ siteStatusLabel(detail.status) }}
          </el-tag>
          <span v-else>-</span>
        </el-descriptions-item>
        <el-descriptions-item label="地点名称">{{ detail.siteName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="所属供应商ID">{{ detail.supplierId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="详细地址" :span="2">{{ formatAddress(detail) }}</el-descriptions-item>
        <el-descriptions-item label="国家/地区">{{ detail.countryCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="省/州">{{ detail.province || '-' }}</el-descriptions-item>
        <el-descriptions-item label="城市">{{ detail.city || '-' }}</el-descriptions-item>
        <el-descriptions-item label="区/县">{{ detail.district || '-' }}</el-descriptions-item>
        <el-descriptions-item label="经度">{{ detail.longitude ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="纬度">{{ detail.latitude ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="联系人">{{ detail.contactName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ detail.contactPhone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="版本号">{{ detail.version ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="当前版本ID">{{ detail.currentVersionId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ detail.createdAt || '-' }}</el-descriptions-item>
        <el-descriptions-item label="更新时间">{{ detail.updatedAt || '-' }}</el-descriptions-item>
        <el-descriptions-item label="当前用途" :span="2">
          <template v-if="detail.usages && detail.usages.length">
            <el-tag
              v-for="usage in detail.usages"
              :key="usage.id || usage.usageCode"
              :type="usage.isPrimary === 1 ? 'success' : 'info'"
              effect="plain"
              size="small"
              style="margin-right: 6px"
            >
              {{ siteUsageLabel(usage.usageCode) }}<span v-if="usage.isPrimary === 1">（主）</span>
            </el-tag>
          </template>
          <span v-else>-</span>
        </el-descriptions-item>
      </el-descriptions>

      <el-tabs v-model="activeTab" style="margin-top: 16px">
        <el-tab-pane label="用途记录" name="usages">
          <div class="tab-toolbar">
            <el-switch
              v-model="includeUsageHistory"
              active-text="包含历史用途"
              @change="reloadUsages"
            />
          </div>
          <el-table v-loading="usageLoading" :data="usages" border>
            <el-table-column label="用途" align="center" width="120">
              <template #default="scope">{{ siteUsageLabel(scope.row.usageCode) }}</template>
            </el-table-column>
            <el-table-column label="主用途" align="center" width="100">
              <template #default="scope">
                <el-tag v-if="scope.row.isPrimary === 1" type="success" effect="plain" size="small">主用途</el-tag>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column label="当前有效" align="center" width="100">
              <template #default="scope">
                <el-tag :type="scope.row.isCurrent === 1 ? 'success' : 'info'" effect="plain" size="small">
                  {{ scope.row.isCurrent === 1 ? '是' : '否' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="生效时间" align="center" prop="effectiveAt" width="170" />
            <el-table-column label="失效时间" align="center" prop="expireAt" width="170">
              <template #default="scope">{{ scope.row.expireAt || '-' }}</template>
            </el-table-column>
            <el-table-column label="创建时间" align="center" prop="createdAt" width="170" />
          </el-table>
        </el-tab-pane>
        <el-tab-pane label="版本历史" name="versions">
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
        </el-tab-pane>
      </el-tabs>
    </div>
  </el-drawer>
</template>

<style scoped>
.tab-toolbar {
  margin-bottom: 8px;
}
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
