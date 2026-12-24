<script setup lang="ts" name="SourceDetailDrawer">
/**
 * 生产来源主体详情抽屉
 *
 * - 基本信息：后端不回显注册编号明文，仅展示是否已登记
 * - 版本历史：展示后端生成的快照 JSON 与摘要
 */
import { getScmSupplierSource, listScmSupplierSourceVersions } from '@/api/scm/supplier/source'
import type { ScmSupplierSource, ScmSupplierSourceVersion } from '@/types/api/scm/supplier/source'
import { prettySnapshot } from '../site/shared'
import {
  cooperationStatusLabel,
  cooperationStatusTagType,
  sourceTypeLabel,
  verificationStatusLabel,
  verificationStatusTagType,
} from './shared'

const visible = ref(false)
const loading = ref(false)
const activeTab = ref('basic')
const detail = ref<ScmSupplierSource>({})
const versions = ref<ScmSupplierSourceVersion[]>([])

function open(id: string) {
  activeTab.value = 'basic'
  detail.value = {}
  versions.value = []
  visible.value = true
  loading.value = true
  Promise.all([getScmSupplierSource(id), listScmSupplierSourceVersions(id)])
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
    :title="detail.sourceName ? `生产来源主体 - ${detail.sourceName}` : '生产来源主体详情'"
    size="70%"
    append-to-body
    destroy-on-close
  >
    <div v-loading="loading">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="来源编码">{{ detail.sourceCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="来源名称">{{ detail.sourceName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="来源类型">{{ sourceTypeLabel(detail.sourceType) }}</el-descriptions-item>
        <el-descriptions-item label="验证状态">
          <el-tag v-if="detail.verificationStatus" :type="verificationStatusTagType(detail.verificationStatus)" effect="plain">
            {{ verificationStatusLabel(detail.verificationStatus) }}
          </el-tag>
          <span v-else>-</span>
        </el-descriptions-item>
        <el-descriptions-item label="合作状态">
          <el-tag v-if="detail.cooperationStatus" :type="cooperationStatusTagType(detail.cooperationStatus)" effect="plain">
            {{ cooperationStatusLabel(detail.cooperationStatus) }}
          </el-tag>
          <span v-else>-</span>
        </el-descriptions-item>
        <el-descriptions-item label="注册国家/地区">{{ detail.registrationCountryCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="注册编号">
          {{ detail.hasRegistrationNo ? '已登记（加密保存，不回显明文）' : '未登记' }}
        </el-descriptions-item>
        <el-descriptions-item label="法定代表人">{{ detail.legalRepresentative || '-' }}</el-descriptions-item>
        <el-descriptions-item label="注册地址" :span="2">{{ detail.registeredAddress || '-' }}</el-descriptions-item>
        <el-descriptions-item label="版本号">{{ detail.version ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="当前版本ID">{{ detail.currentVersionId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ detail.createdAt || '-' }}</el-descriptions-item>
        <el-descriptions-item label="更新时间">{{ detail.updatedAt || '-' }}</el-descriptions-item>
      </el-descriptions>

      <el-tabs v-model="activeTab" style="margin-top: 16px">
        <el-tab-pane label="版本历史" name="basic">
          <el-table :data="versions" border>
            <el-table-column type="expand">
              <template #default="scope">
                <pre class="snapshot-json">{{ prettySnapshot(scope.row.sourceSnapshot) }}</pre>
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
