<template>
  <div class="bory-image-viewer" @wheel.prevent="handleWheel">
    <img
      class="bory-image-viewer__img"
      :class="{ 'is-dragging': dragging }"
      :src="src"
      :alt="fileName || '图片预览'"
      :style="imageStyle"
      draggable="false"
      @mousedown.prevent="startDrag"
    />
    <div class="bory-image-viewer__toolbar">
      <el-button circle size="small" icon="ZoomOut" title="缩小 (-)" @click="zoomOut" />
      <span class="bory-image-viewer__percent">{{ Math.round(scale * 100) }}%</span>
      <el-button circle size="small" icon="ZoomIn" title="放大 (+)" @click="zoomIn" />
      <el-button circle size="small" icon="Refresh" title="重置 (0)" @click="resetZoom" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'

const props = defineProps<{
  src: string
  fileName?: string
}>()

const MIN_SCALE = 0.2
const MAX_SCALE = 5
const SCALE_STEP = 0.2

const scale = ref(1)
const offsetX = ref(0)
const offsetY = ref(0)
const dragging = ref(false)

const imageStyle = computed(() => ({
  transform: `translate(${offsetX.value}px, ${offsetY.value}px) scale(${scale.value})`,
  cursor: scale.value > 1 ? (dragging.value ? 'grabbing' : 'grab') : 'default'
}))

function clampScale(value: number): number {
  return Math.min(MAX_SCALE, Math.max(MIN_SCALE, Number(value.toFixed(2))))
}

function zoomIn(): void {
  scale.value = clampScale(scale.value + SCALE_STEP)
}

function zoomOut(): void {
  scale.value = clampScale(scale.value - SCALE_STEP)
  if (scale.value <= 1) {
    offsetX.value = 0
    offsetY.value = 0
  }
}

function resetZoom(): void {
  scale.value = 1
  offsetX.value = 0
  offsetY.value = 0
}

function handleWheel(event: WheelEvent): void {
  if (event.deltaY < 0) {
    zoomIn()
  } else {
    zoomOut()
  }
}

// ---------------------------------------------------------------- 拖拽平移

let dragStartX = 0
let dragStartY = 0
let originX = 0
let originY = 0

function handleMouseMove(event: MouseEvent): void {
  offsetX.value = originX + (event.clientX - dragStartX)
  offsetY.value = originY + (event.clientY - dragStartY)
}

function stopDrag(): void {
  dragging.value = false
  window.removeEventListener('mousemove', handleMouseMove)
  window.removeEventListener('mouseup', stopDrag)
}

function startDrag(event: MouseEvent): void {
  if (scale.value <= 1) return
  dragging.value = true
  dragStartX = event.clientX
  dragStartY = event.clientY
  originX = offsetX.value
  originY = offsetY.value
  window.addEventListener('mousemove', handleMouseMove)
  window.addEventListener('mouseup', stopDrag)
}

watch(() => props.src, () => resetZoom())

onBeforeUnmount(() => stopDrag())

defineExpose({ zoomIn, zoomOut, resetZoom })
</script>

<style scoped>
.bory-image-viewer {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  overflow: hidden;
  background: var(--erp-surface-2, #f5f7fa);
  user-select: none;
}

.bory-image-viewer__img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
  transition: transform 0.05s linear;
  transform-origin: center center;
}

.bory-image-viewer__img.is-dragging {
  transition: none;
}

.bory-image-viewer__toolbar {
  position: absolute;
  right: 16px;
  bottom: 16px;
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px 8px;
  border-radius: 18px;
  background: rgba(0, 0, 0, 0.55);
}

.bory-image-viewer__toolbar :deep(.el-button) {
  color: #fff;
  background: transparent;
  border: none;
}

.bory-image-viewer__percent {
  min-width: 44px;
  color: #fff;
  font-size: 12px;
  text-align: center;
}
</style>
