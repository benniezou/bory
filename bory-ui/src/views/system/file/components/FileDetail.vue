<template>
  <el-drawer
    :model-value="modelValue"
    title="文件详情"
    size="680px"
    append-to-body
    destroy-on-close
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div v-loading="loading" class="file-detail">
      <el-alert v-if="error" type="error" :closable="false" show-icon :title="error" />
      <template v-else-if="detail">
        <div class="file-detail__actions">
          <el-button type="primary" icon="View" @click="previewVisible = true">预览</el-button>
          <el-button
            icon="Download"
            :loading="isDownloading(detail.fileId)"
            @click="downloadFile"
          >下载</el-button>
          <el-button icon="CopyDocument" :disabled="!detail.fileHash" @click="copyHash">
            复制 SHA-256
          </el-button>
        </div>

        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="文件名" :span="2">{{ detail.originalName }}</el-descriptions-item>
          <el-descriptions-item label="文件ID" :span="2">{{ detail.fileId }}</el-descriptions-item>
          <el-descriptions-item label="所属目录" :span="2">{{ detail.directoryName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="文件状态">
            <el-tag size="small" :type="fileStatusTagType(detail.fileStatus)">
              {{ fileStatusText(detail.fileStatus) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="文件分类">{{ fileCategoryText(detail.fileCategory) }}</el-descriptions-item>
          <el-descriptions-item label="文件大小">{{ formatFileSize(detail.fileSize) }}</el-descriptions-item>
          <el-descriptions-item label="扩展名">{{ fileExtLabel(detail.fileExt || detail.originalName) }}</el-descriptions-item>
          <el-descriptions-item label="内容类型">{{ detail.contentType || '—' }}</el-descriptions-item>
          <el-descriptions-item label="图片尺寸">
            {{ detail.imageWidth && detail.imageHeight ? `${detail.imageWidth} × ${detail.imageHeight}` : '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="上传人员">{{ detail.uploadUserId || '—' }}</el-descriptions-item>
          <el-descriptions-item label="上传时间">{{ formatFileTime(detail.uploadTime) }}</el-descriptions-item>
          <el-descriptions-item label="临时文件过期">{{ formatFileTime(detail.tempExpireTime) }}</el-descriptions-item>
          <el-descriptions-item label="存储类型">{{ detail.storageType || '—' }}</el-descriptions-item>
          <el-descriptions-item label="存储对象状态">{{ detail.blobStatus || '—' }}</el-descriptions-item>
          <el-descriptions-item label="引用数量">{{ detail.referenceCount ?? '—' }}</el-descriptions-item>
          <el-descriptions-item label="存储对象ID">{{ detail.blobId || '—' }}</el-descriptions-item>
          <el-descriptions-item label="SHA-256" :span="2">
            <span class="file-detail__hash">{{ detail.fileHash || '—' }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ formatFileTime(detail.createTime) }}</el-descriptions-item>
          <el-descriptions-item label="更新时间">{{ formatFileTime(detail.updateTime) }}</el-descriptions-item>
        </el-descriptions>

        <div class="file-detail__section-title">引用关系（{{ detail.relations?.length ?? 0 }}）</div>
        <el-table :data="detail.relations || []" size="small" border empty-text="暂无引用关系">
          <el-table-column label="业务类型" prop="businessType" min-width="130" show-overflow-tooltip />
          <el-table-column label="业务ID" prop="businessId" min-width="140" show-overflow-tooltip />
          <el-table-column label="附件用途" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">{{ row.attachmentName || row.attachmentType }}</template>
          </el-table-column>
          <el-table-column label="状态" width="76" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.relationStatus === 'ACTIVE' ? 'success' : 'info'">
                {{ row.relationStatus === 'ACTIVE' ? '有效' : '已解绑' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="绑定时间" width="160">
            <template #default="{ row }">{{ formatFileTime(row.createTime) }}</template>
          </el-table-column>
        </el-table>

        <div class="file-detail__section-title">最近操作日志（{{ detail.logs?.length ?? 0 }}）</div>
        <el-table :data="detail.logs || []" size="small" border empty-text="暂无操作日志">
          <el-table-column label="操作" width="86">
            <template #default="{ row }">{{ fileOperationText(row.operationType) }}</template>
          </el-table-column>
          <el-table-column label="结果" prop="operationResult" width="72" />
          <el-table-column label="操作人" prop="operatorId" width="110" show-overflow-tooltip />
          <el-table-column label="来源IP" prop="sourceIp" width="116" show-overflow-tooltip />
          <el-table-column label="时间" width="160">
            <template #default="{ row }">{{ formatFileTime(row.createTime) }}</template>
          </el-table-column>
          <el-table-column label="失败原因" prop="failureReason" min-width="110" show-overflow-tooltip />
        </el-table>
      </template>
    </div>

    <BoryFilePreviewDialog
      v-model="previewVisible"
      :file-id="detail?.fileId"
      :file-name="detail?.originalName"
      :mime-type="detail?.contentType ?? undefined"
      :file-extension="detail?.fileExt ?? undefined"
      :file-size="detail?.fileSize"
    />
  </el-drawer>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'

import {
  adminGetFileDetail,
  fileErrorMessage,
  type FileAdminDetailVO
} from '@/api/common/file'
import BoryFilePreviewDialog from '@/components/BoryFile/FilePreviewDialog/index.vue'
import { useFileDownload } from '@/composables/useFile/useFileDownload'
import { fileExtLabel, formatFileSize, formatFileTime, fileCategoryText, fileOperationText, fileStatusTagType, fileStatusText } from '@/utils/file/fileFormat'

/** 文件管理后台：文件详情抽屉（元数据、SHA-256、引用关系、最近操作日志）。 */
const props = defineProps<{
  modelValue: boolean
  fileId?: string
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
}>()

const loading = ref(false)
const error = ref('')
const detail = ref<FileAdminDetailVO | null>(null)
const previewVisible = ref(false)

const { download, isDownloading } = useFileDownload()

async function load(fileId: string): Promise<void> {
  loading.value = true
  error.value = ''
  detail.value = null
  try {
    detail.value = await adminGetFileDetail(fileId)
  } catch (err) {
    error.value = fileErrorMessage(err, '文件详情加载失败')
  } finally {
    loading.value = false
  }
}

watch(
  () => [props.modelValue, props.fileId] as const,
  ([visible, fileId]: readonly [boolean, string | undefined]) => {
    if (visible && fileId) {
      void load(fileId)
    }
  },
  { immediate: true }
)

async function downloadFile(): Promise<void> {
  if (!detail.value) return
  await download(detail.value.fileId, detail.value.originalName)
}

async function copyHash(): Promise<void> {
  const hash = detail.value?.fileHash
  if (!hash) return
  try {
    await navigator.clipboard.writeText(hash)
    ElMessage.success('SHA-256 已复制')
  } catch {
    ElMessage.error('复制失败，请手动选择文本复制')
  }
}
</script>

<style scoped>
.file-detail {
  min-height: 200px;
}

.file-detail__actions {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

.file-detail__hash {
  word-break: break-all;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
}

.file-detail__section-title {
  margin: 16px 0 8px;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}
</style>
