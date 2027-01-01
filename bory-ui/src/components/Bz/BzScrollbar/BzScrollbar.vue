<!--
  BzScrollbar · BZ 基础组件（真实现，不包壳 Element Plus）
  对标 el-scrollbar（业务实测 14 处 / 9 文件；class 10、v-loading 6、max-height 2、
  wrap-class 1；:vertical 为 EP 无效属性残留，@wheel 属调用方自身行为，均不移植）。
  结构三段式与 EP 同形：根（overflow hidden）> wrap（滚动宿主，height/maxHeight
  施加于此）> view（tag 动态标签），外加纵横两轨 .bz-scrollbar__bar。
  轨道显隐对齐 EP thumb：always 常驻，否则悬停且内容溢出才出现（不溢出时 v-show
  收起，即 display:none）；EP 用 opacity + fade transition，BZ 简化为 v-show，
  无动画即天然满足 prefers-reduced-motion。
  滚动条外观复用既有 --bz-comp-scrollbar-* 令牌（tokens/components.scss 路线 A
  登记块），不新造第二套；隐藏原生条后由自绘 thumb 承接观感。
  @scroll 为 rAF 节流语义（一帧多次滚动合并为一次抛出 {scrollTop, scrollLeft}），
  与 EP 的原样透传是登记在案的差异点。
-->
<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, useAttrs, watch } from 'vue'
import type { CSSProperties } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzScrollPosition, BzScrollbarEmits, BzScrollbarProps } from './BzScrollbar.types.ts'

defineOptions({ name: 'BzScrollbar', inheritAttrs: false })

const props = withDefaults(defineProps<BzScrollbarProps>(), {
  height: '',
  maxHeight: '',
  tag: 'div',
  noresize: false,
  always: false,
})

const emit = defineEmits<BzScrollbarEmits>()

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const wrapRef = ref<HTMLElement | null>(null)

/** 溢出状态（EP bar 的 size 判定依据；jsdom 下恒为未溢出） */
const overflow = ref({ x: false, y: false })
const hovering = ref(false)
/** 滑块几何（百分比，与 EP renderThumbStyle 的 size/move 同构） */
const thumb = ref({ xSize: 0, xMove: 0, ySize: 0, yMove: 0 })

const toCssSize = (value: string | number): string =>
  typeof value === 'number' ? `${value}px` : String(value)

const wrapStyleValue = computed(() => {
  const size: CSSProperties = {}
  if (props.height !== '' && props.height != null) size.height = toCssSize(props.height)
  if (props.maxHeight !== '' && props.maxHeight != null) size.maxHeight = toCssSize(props.maxHeight)
  return [props.wrapStyle, size]
})

const thumbXStyle = computed(() => ({
  width: `${thumb.value.xSize}%`,
  transform: `translateX(${thumb.value.xMove}%)`,
}))
const thumbYStyle = computed(() => ({
  height: `${thumb.value.ySize}%`,
  transform: `translateY(${thumb.value.yMove}%)`,
}))

const barXVisible = computed(() => props.always || (hovering.value && overflow.value.x))
const barYVisible = computed(() => props.always || (hovering.value && overflow.value.y))

/** 重算溢出与滑块几何（EP 同名 update 的前半段；不含 end-reached 状态机） */
const update = (): void => {
  const wrap = wrapRef.value
  if (!wrap) return
  overflow.value = {
    x: wrap.scrollWidth > wrap.clientWidth,
    y: wrap.scrollHeight > wrap.clientHeight,
  }
  updateThumb()
}

const updateThumb = (): void => {
  const wrap = wrapRef.value
  if (!wrap) return
  const yRatio = overflow.value.y && wrap.scrollHeight ? (wrap.clientHeight / wrap.scrollHeight) * 100 : 0
  const xRatio = overflow.value.x && wrap.scrollWidth ? (wrap.clientWidth / wrap.scrollWidth) * 100 : 0
  const yTrack = wrap.clientHeight - (wrap.scrollHeight ? yRatio : 0)
  const xTrack = wrap.clientWidth - (wrap.scrollWidth ? xRatio : 0)
  thumb.value = {
    ySize: yRatio,
    xSize: xRatio,
    // move% 相对滑块自身（与 EP translate% 口径一致）；EP 的 GAP=4px 端隙微调未移植
    yMove: overflow.value.y && yTrack > 0 ? (wrap.scrollTop / (wrap.scrollHeight - wrap.clientHeight)) * yTrack : 0,
    xMove: overflow.value.x && xTrack > 0 ? (wrap.scrollLeft / (wrap.scrollWidth - wrap.clientWidth)) * xTrack : 0,
  }
}

/** @scroll 节流：同一帧内的多次滚动只在帧尾抛一次（无 rAF 环境退化为直抛） */
let pendingFrame = 0
const handleScroll = (): void => {
  updateThumb()
  if (pendingFrame) return
  const schedule: (cb: () => void) => number =
    typeof requestAnimationFrame === 'function'
      ? (cb) => requestAnimationFrame(cb)
      : (cb) => {
          cb()
          return 0
        }
  pendingFrame = schedule(() => {
    pendingFrame = 0
    const wrap = wrapRef.value
    if (!wrap) return
    const position: BzScrollPosition = { scrollTop: wrap.scrollTop, scrollLeft: wrap.scrollLeft }
    emit('scroll', position)
  })
}

let observer: ResizeObserver | null = null
const startObserver = (): void => {
  if (props.noresize || typeof ResizeObserver !== 'function' || observer) return
  observer = new ResizeObserver(() => update())
  if (rootRef.value) observer.observe(rootRef.value)
  if (wrapRef.value) observer.observe(wrapRef.value)
}
const stopObserver = (): void => {
  observer?.disconnect()
  observer = null
}

watch(
  () => props.noresize,
  (noresize) => {
    if (noresize) stopObserver()
    else startObserver()
  },
)
watch(
  () => [props.height, props.maxHeight],
  () => {
    nextTick(update)
  },
)

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
  nextTick(update)
  startObserver()
})

onBeforeUnmount(() => {
  stopObserver()
  if (pendingFrame && typeof cancelAnimationFrame === 'function') cancelAnimationFrame(pendingFrame)
  pendingFrame = 0
})

const scrollTo = (x: number | ScrollToOptions, y?: number): void => {
  const wrap = wrapRef.value
  if (!wrap) return
  if (typeof x === 'object') wrap.scrollTo(x)
  else if (typeof y === 'number') wrap.scrollTo(x, y)
}
const setScrollTop = (value: number): void => {
  if (wrapRef.value) wrapRef.value.scrollTop = value
}
const setScrollLeft = (value: number): void => {
  if (wrapRef.value) wrapRef.value.scrollLeft = value
}

/** 对外 API 对齐 EP expose（wrapRef / update / scrollTo / setScrollTop / setScrollLeft） */
defineExpose({ wrapRef, update, scrollTo, setScrollTop, setScrollLeft })
</script>

<template>
  <div
    ref="rootRef"
    class="bz-scrollbar"
    @mouseenter="hovering = true"
    @mouseleave="hovering = false"
    v-bind="attrs"
  >
    <div
      ref="wrapRef"
      class="bz-scrollbar__wrap"
      :class="props.wrapClass"
      :style="wrapStyleValue"
      @scroll.passive="handleScroll"
    >
      <component
        :is="props.tag"
        class="bz-scrollbar__view"
        :class="props.viewClass"
        :style="props.viewStyle"
      >
        <slot />
      </component>
    </div>
    <div v-show="barYVisible" class="bz-scrollbar__bar bz-scrollbar__bar--vertical">
      <div class="bz-scrollbar__thumb" :style="thumbYStyle" />
    </div>
    <div v-show="barXVisible" class="bz-scrollbar__bar bz-scrollbar__bar--horizontal">
      <div class="bz-scrollbar__thumb" :style="thumbXStyle" />
    </div>
  </div>
</template>

<style scoped>
.bz-scrollbar {
  position: relative;
  overflow: hidden;
  height: 100%;
}

.bz-scrollbar__wrap {
  height: 100%;
  overflow: auto;
  /* 隐藏原生滚动条：轨道外观由自绘 bar 承接（令牌同源，观感与 .bz-scroll-area 一致） */
  scrollbar-width: none;
}

.bz-scrollbar__wrap::-webkit-scrollbar {
  display: none;
  width: 0;
  height: 0;
}

.bz-scrollbar__view {
  box-sizing: border-box;
}

.bz-scrollbar__bar {
  position: absolute;
  border-radius: var(--bz-comp-scrollbar-radius);
  background: var(--bz-comp-scrollbar-track);
}

.bz-scrollbar__bar--vertical {
  top: 0;
  right: 0;
  bottom: 0;
  width: var(--bz-comp-scrollbar-width);
}

.bz-scrollbar__bar--horizontal {
  left: 0;
  right: 0;
  bottom: 0;
  height: var(--bz-comp-scrollbar-width);
}

.bz-scrollbar__thumb {
  position: relative;
  display: block;
  width: 100%;
  height: 100%;
  background: var(--bz-comp-scrollbar-thumb);
  background-clip: padding-box;
  border: var(--bz-comp-scrollbar-thumb-border) solid transparent;
  border-radius: var(--bz-comp-scrollbar-radius);
}

.bz-scrollbar__thumb:hover {
  background: var(--bz-comp-scrollbar-thumb-hover);
  background-clip: padding-box;
}
</style>
