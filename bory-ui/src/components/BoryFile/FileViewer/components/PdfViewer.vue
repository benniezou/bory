<template>
  <div class="bory-pdf-viewer">
    <iframe
      class="bory-pdf-viewer__frame"
      :src="src"
      :title="fileName || 'PDF预览'"
      frameborder="0"
    />
  </div>
</template>

<script setup lang="ts">
/**
 * PDF 预览：使用浏览器内置 PDF 查看器（iframe + Blob URL），翻页/缩放由内置工具栏提供。
 */
defineProps<{
  src: string
  fileName?: string
}>()
</script>

<style scoped>
.bory-pdf-viewer {
  width: 100%;
  height: 100%;
  background: var(--erp-surface-2, #f5f7fa);
}

.bory-pdf-viewer__frame {
  width: 100%;
  height: 100%;
  border: none;
}
</style>
