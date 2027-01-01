<!--
  BzImage · BZ 基础组件（真实现，不包壳 Element Plus）
  对标 el-image（业务实测 1 处 / 1 文件；:src、fit=cover、:style、
  :preview-src-list、preview-teleported 五项，见 BzImage.types.ts 的未移植登记）。
  错误态走 #error 插槽，插槽缺省时渲染 .bz-image__error 兜底容器（EP 同形）。
  预览为最小查看器：蒙层点击自身 / 关闭按钮 / Esc 关闭；Teleport 仅在
  preview-teleported 时启用，保证局部层叠上下文内也能正确置顶。
-->
<script setup lang="ts">
import { computed, nextTick, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzImageEmits, BzImageProps } from './BzImage.types.ts'

defineOptions({ name: 'BzImage', inheritAttrs: false })

const props = withDefaults(defineProps<BzImageProps>(), {
  src: '',
  fit: 'fill',
  alt: '',
  previewSrcList: () => [],
  previewTeleported: false,
})

const emit = defineEmits<BzImageEmits>()
const attrs = useAttrs()

const rootRef = ref<HTMLElement | null>(null)
const failed = ref(false)
const previewVisible = ref(false)
const viewerRef = ref<HTMLElement | null>(null)

const previewable = computed(() => props.previewSrcList.length > 0)

const fitStyle = computed(() => ({ objectFit: props.fit }))

const previewSrc = computed(() => {
  const idx = props.previewSrcList.indexOf(props.src)
  return idx >= 0 ? props.previewSrcList[idx] : props.previewSrcList[0]
})

const onLoad = (): void => {
  failed.value = false
  emit('load')
}

const onError = (): void => {
  failed.value = true
  emit('error')
}

const openPreview = (): void => {
  if (!previewable.value) return
  previewVisible.value = true
  emit('open')
  nextTick(() => viewerRef.value?.focus())
}

const closePreview = (): void => {
  if (!previewVisible.value) return
  previewVisible.value = false
  emit('close')
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

// src 变化时重置错误态（EP 的 watch(src) 语义）
watch(
  () => props.src,
  () => {
    failed.value = false
  },
)

defineExpose({ openPreview, closePreview })
</script>

<template>
  <div ref="rootRef" class="bz-image" :class="{ 'bz-image--previewable': previewable }" v-bind="attrs">
    <img
      v-if="!failed"
      class="bz-image__inner"
      :src="props.src"
      :alt="props.alt"
      :style="fitStyle"
      @load="onLoad"
      @error="onError"
      @click="openPreview"
    />
    <div v-else class="bz-image__error">
      <slot name="error">加载失败</slot>
    </div>
    <Teleport to="body" :disabled="!props.previewTeleported">
      <div
        v-if="previewVisible"
        ref="viewerRef"
        class="bz-image__viewer"
        role="dialog"
        aria-label="图片预览"
        tabindex="-1"
        @click.self="closePreview"
        @keydown.esc="closePreview"
      >
        <img class="bz-image__viewer-img" :src="previewSrc" :alt="props.alt" />
        <button type="button" class="bz-image__viewer-close" aria-label="关闭预览" @click="closePreview">
          ×
        </button>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.bz-image {
  display: inline-block;
  position: relative;
  overflow: hidden;
}

.bz-image__inner {
  display: block;
  width: 100%;
  height: 100%;
  vertical-align: top;
}

.bz-image--previewable .bz-image__inner {
  cursor: zoom-in;
}

.bz-image__error {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  font-size: var(--bz-font-size-sm);
  color: var(--bz-color-text-tertiary);
  background: var(--bz-color-surface-subtle);
}

.bz-image__viewer {
  position: fixed;
  inset: 0;
  z-index: var(--bz-comp-overlay-z);
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--bz-comp-mask-color);
  outline: none;
}

.bz-image__viewer-img {
  max-width: 100%;
  max-height: 100%;
}

.bz-image__viewer-close {
  position: absolute;
  top: var(--bz-space-inline-sm);
  right: var(--bz-space-inline-sm);
  border: 0;
  background: transparent;
  color: var(--bz-color-text-inverse);
  font-size: var(--bz-font-size-title);
  line-height: 1;
  cursor: pointer;
}

.bz-image__viewer-close:focus-visible {
  /* 关闭键是查看器唯一可聚焦动作，焦点环必须高对比（门禁 A/C） */
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}
</style>
