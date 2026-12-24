<script setup lang="ts">
import BoryFilePreviewDialog from '@/components/BoryFile/FilePreviewDialog/index.vue'

/** 印章域附件预览弹窗：委托统一文件预览弹窗（受控 fileId 流或本地临时文件）。 */
const props = withDefaults(
  defineProps<{
    modelValue: boolean
    fileId?: string | null
    fileName?: string | null
    mimeType?: string | null
    fileExtension?: string | null
    localUrl?: string | null
  }>(),
  {
    fileId: null,
    fileName: null,
    mimeType: null,
    fileExtension: null,
    localUrl: null
  }
)

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
}>()
</script>

<template>
  <BoryFilePreviewDialog
    :model-value="props.modelValue"
    :file-id="props.fileId || undefined"
    :file-name="props.fileName || undefined"
    :mime-type="props.mimeType || undefined"
    :file-extension="props.fileExtension || undefined"
    :local-url="props.localUrl || undefined"
    @update:model-value="emit('update:modelValue', $event)"
  />
</template>
