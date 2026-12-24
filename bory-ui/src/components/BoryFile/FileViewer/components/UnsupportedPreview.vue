<template>
  <div class="bory-unsupported-preview">
    <el-icon class="bory-unsupported-preview__icon" :size="48">
      <component :is="iconName" />
    </el-icon>
    <div class="bory-unsupported-preview__title">{{ title }}</div>
    <div class="bory-unsupported-preview__desc">{{ description }}</div>
    <div v-if="downloadable" class="bory-unsupported-preview__actions">
      <el-button type="primary" icon="Download" :loading="downloading" @click="emit('download')">
        下载文件查看
      </el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'

/**
 * 不可预览占位：禁止预览（可执行文件等）、暂不支持预览（压缩包/Office 转换不可用等）或预览失败。
 */
const props = defineProps<{
  forbidden?: boolean
  message?: string
  fileName?: string
  downloadable?: boolean
  downloading?: boolean
}>()

const emit = defineEmits<{
  (e: 'download'): void
}>()

const title = computed(() => {
  if (props.forbidden) return '该文件不支持在线预览'
  if (props.message) return '无法预览该文件'
  return '该类型文件暂不支持在线预览'
})

const description = computed(() => {
  if (props.forbidden) {
    return '出于安全考虑，可执行文件或脚本类文件不提供在线预览，请下载后自行确认来源。'
  }
  if (props.message) return props.message
  if (props.fileName) {
    return `文件「${props.fileName}」暂不支持在线预览，请下载后查看。`
  }
  return '请下载后查看文件内容。'
})

const iconName = computed(() => (props.forbidden ? 'WarningFilled' : 'Document'))
</script>

<style scoped>
.bory-unsupported-preview {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  width: 100%;
  height: 100%;
  min-height: 260px;
  padding: 24px;
  box-sizing: border-box;
  text-align: center;
}

.bory-unsupported-preview__icon {
  color: var(--el-text-color-placeholder);
}

.bory-unsupported-preview__title {
  font-size: 15px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.bory-unsupported-preview__desc {
  max-width: 520px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
  word-break: break-word;
}

.bory-unsupported-preview__actions {
  margin-top: 6px;
}
</style>
