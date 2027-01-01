<!--
  BzCollapseItem · BZ 基础组件（真实现，不包壳 Element Plus）
  无障碍（ARIA: Disclosure Pattern）：
    标题 = <button type="button">（原生 Enter / Space 由浏览器翻译成 click，
    因此**不自绑 keydown**，避免「原生激活 + 自造键盘处理器」双触发）
    + aria-expanded + aria-controls → 面板 id
    面板 = role="region" + aria-labelledby → 标题 id
  收起态不移除 DOM（保留表单内容与滚动位置），改用 [inert] 同时移出 Tab 序与无障碍树。
    为什么不用 hidden：hidden 等价 display:none，grid-template-rows 的 0fr→1fr 过渡根本不会播放，
    并且无法表达「正在收起」的中间态。
  禁用态选原生 disabled（而非只挂 aria-disabled）：不可聚焦才是「禁用」的正确强度，
    aria-disabled="true" 同时给出，保证 AT 读得出原因。
-->
<script setup lang="ts">
import { computed, onMounted, ref, useAttrs, useSlots } from 'vue'
import { nextBzId } from '../_internal/id.ts'
import { useBzCollapseContext } from '../_internal/collapseContext.ts'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzCollapseItemProps } from './BzCollapseItem.types.ts'

defineOptions({ name: 'BzCollapseItem', inheritAttrs: false })

const props = withDefaults(defineProps<BzCollapseItemProps>(), {
  name: undefined,
  title: undefined,
  disabled: false,
})

const attrs = useAttrs()
const slots = useSlots()
const rootRef = ref<HTMLElement | null>(null)

/** 自动 name 只生成一次，保证重渲染后 id 与受控值稳定 */
const autoName = nextBzId('bz-collapse-item')
const resolvedName = computed(() => props.name ?? autoName)
const headerId = nextBzId('bz-collapse-header')
const panelId = nextBzId('bz-collapse-panel')

const collapse = useBzCollapseContext()

/** disabled 条目即使在 v-model 里也被判定为未展开（父级无从得知谁被禁用） */
const open = computed(() => !props.disabled && (collapse?.isOpen(resolvedName.value) ?? false))

function handleClick(event: MouseEvent): void {
  if (props.disabled) {
    event.preventDefault()
    event.stopPropagation()
    return
  }
  collapse?.toggle(resolvedName.value)
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

defineExpose({ open, resolvedName })
</script>

<template>
  <div
    ref="rootRef"
    class="bz-collapse-item"
    :class="{ 'bz-collapse-item--open': open, 'bz-collapse-item--disabled': props.disabled }"
    v-bind="attrs"
  >
    <h3 class="bz-collapse-item__heading">
      <button
        :id="headerId"
        type="button"
        class="bz-collapse-item__header"
        :aria-expanded="open ? 'true' : 'false'"
        :aria-controls="panelId"
        :disabled="props.disabled"
        :aria-disabled="props.disabled ? 'true' : undefined"
        @click="handleClick"
      >
        <span class="bz-collapse-item__title"><slot name="title">{{ props.title }}</slot></span>
        <span class="bz-collapse-item__arrow" aria-hidden="true" />
      </button>
    </h3>
    <div
      :id="panelId"
      class="bz-collapse-item__wrap"
      role="region"
      :aria-labelledby="headerId"
      :inert="open ? undefined : true"
    >
      <div class="bz-collapse-item__panel"><slot /></div>
    </div>
  </div>
</template>

<style scoped>
.bz-collapse-item + .bz-collapse-item {
  border-block-start: var(--bz-border-width) solid var(--bz-comp-collapse-border);
}

/* 标题容器只做语义分级，不引入额外字号（字号仍由按钮自己走密度令牌） */
.bz-collapse-item__heading {
  margin: 0;
  font-size: inherit;
  font-weight: inherit;
  line-height: inherit;
}

/* 长标题（如「输入上下文快照（九要素…）」）在窄栏里必须可折行，不能撑破布局 */
.bz-collapse-item__title {
  min-inline-size: 0;
  overflow-wrap: anywhere;
}

/* 禁用条目整体不可选中（尺寸轴不变，仅交互与颜色变化） */
.bz-collapse-item--disabled {
  user-select: none;
}

.bz-collapse-item__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--bz-comp-control-gap);
  inline-size: 100%;
  /* 高度轴唯一来源：密度驱动的控件盒高，禁用态不得改写 */
  min-block-size: var(--bz-comp-control-height);
  padding: var(--bz-space-inline-xs) var(--bz-comp-control-padding-x);
  border: 0;
  background: transparent;
  color: var(--bz-comp-collapse-header-text);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  font-weight: var(--bz-comp-button-font-weight);
  line-height: var(--bz-line-height-tight);
  text-align: start;
  cursor: pointer;
  transition: background-color var(--bz-duration-fast) ease;
}

.bz-collapse-item__header:hover:not(:disabled) {
  background: var(--bz-comp-collapse-header-hover-bg);
}

.bz-collapse-item__header:focus-visible {
  /* 标题行焦点时没有 border-color 变化，外圈即唯一线索，必须用高对比令牌（门禁 focus-visible A） */
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

/* 禁用只改颜色与光标，不动 height / padding / font-size / border-radius（门禁 §3-9） */
.bz-collapse-item__header:disabled {
  color: var(--bz-color-text-tertiary);
  cursor: var(--bz-comp-disable-cursor);
}

/*
 * 展开动画：grid-template-rows 0fr → 1fr。
 * 不用 max-height hack 的原因：
 *  1. max-height 必须写死一个「够大」的值，要么产生动画时延（前段空转），要么裁掉长内容；
 *  2. 内容高度未知的折叠动画不能靠 JS 测 scrollHeight ——  Resize / 动态插入子项时全部失准；
 *  3. 0fr → 1fr 由布局自行求解，令牌化时长即可，无任何字面值。
 */
.bz-collapse-item__wrap {
  display: grid;
  grid-template-rows: 0fr;
  transition: grid-template-rows var(--bz-duration-base) ease;
}

.bz-collapse-item--open .bz-collapse-item__wrap {
  grid-template-rows: 1fr;
}

.bz-collapse-item__panel {
  min-block-size: 0;
  overflow: hidden;
  padding: 0 var(--bz-comp-control-padding-x) var(--bz-comp-collapse-panel-padding-y);
  color: var(--bz-comp-collapse-panel-text);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-font-size-sm);
  line-height: var(--bz-line-height-base);
}

.bz-collapse-item__arrow {
  flex: none;
  inline-size: calc(var(--bz-comp-collapse-arrow-size) / 2);
  block-size: calc(var(--bz-comp-collapse-arrow-size) / 2);
  border-inline-end: var(--bz-border-width) solid currentColor;
  border-block-end: var(--bz-border-width) solid currentColor;
  transform: rotate(45deg);
  transition: transform var(--bz-duration-base) ease;
}

.bz-collapse-item--open .bz-collapse-item__arrow {
  transform: rotate(-135deg);
}

/* 动效降级（门禁 §3-13） */
@media (prefers-reduced-motion: reduce) {
  .bz-collapse-item__wrap,
  .bz-collapse-item__arrow,
  .bz-collapse-item__header {
    transition: none;
  }
}
</style>
