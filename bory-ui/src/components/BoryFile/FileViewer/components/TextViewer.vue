<template>
  <div class="bory-text-viewer">
    <el-alert
      v-if="tooLarge"
      type="info"
      :closable="false"
      show-icon
      :title="`文本文件较大（${sizeText}），已截断显示，建议下载后查看`"
    />
    <el-alert
      v-if="loadError"
      type="error"
      :closable="false"
      show-icon
      :title="loadError"
    />
    <div v-if="loading" class="bory-text-viewer__loading">
      <el-icon class="is-loading"><Loading /></el-icon>
      <span>文本加载中…</span>
    </div>
    <pre v-else-if="!loadError" class="bory-text-viewer__content">{{ content }}</pre>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { Loading } from '@element-plus/icons-vue'

import { fileErrorMessage } from '@/api/common/file'
import { formatFileSize } from '@/utils/file/fileFormat'

/**
 * TXT 安全文本预览：仅以转义文本节点渲染（不解析 HTML），大文件截断提示。
 */
const props = withDefaults(defineProps<{
  src: string
  fileName?: string
  maxBytes?: number
}>(), {
  maxBytes: 1024 * 1024
})

const content = ref('')
const loading = ref(false)
const loadError = ref('')
const truncatedSize = ref(0)
const tooLarge = computed(() => truncatedSize.value > props.maxBytes)

let loadSeq = 0

async function loadText(src: string): Promise<void> {
  const seq = ++loadSeq
  content.value = ''
  loadError.value = ''
  truncatedSize.value = 0
  if (!src) {
    loadError.value = '缺少文本预览地址'
    return
  }
  loading.value = true
  try {
    const response = await fetch(src)
    if (!response.ok) {
      throw new Error(`文本加载失败（HTTP ${response.status}）`)
    }
    const buffer = await response.arrayBuffer()
    if (seq !== loadSeq) return
    const bytes = new Uint8Array(buffer)
    if (bytes.byteLength > props.maxBytes) {
      truncatedSize.value = bytes.byteLength
      content.value = new TextDecoder('utf-8').decode(bytes.slice(0, props.maxBytes))
    } else {
      content.value = new TextDecoder('utf-8').decode(bytes)
    }
  } catch (error) {
    if (seq !== loadSeq) return
    loadError.value = fileErrorMessage(error, '文本预览失败')
  } finally {
    if (seq === loadSeq) loading.value = false
  }
}

watch(() => props.src, (src: string) => {
  void loadText(src)
}, { immediate: true })

const sizeText = computed(() => formatFileSize(truncatedSize.value))
</script>

<style scoped>
.bory-text-viewer {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
  height: 100%;
  padding: 12px;
  overflow: auto;
  background: var(--erp-surface-1, #fff);
  box-sizing: border-box;
}

.bory-text-viewer__loading {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 24px;
  color: var(--el-text-color-secondary);
  justify-content: center;
}

.bory-text-viewer__content {
  margin: 0;
  padding: 12px;
  border-radius: 4px;
  background: var(--erp-surface-2, #f5f7fa);
  color: var(--el-text-color-primary);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 13px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
