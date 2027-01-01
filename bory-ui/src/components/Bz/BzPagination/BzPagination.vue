<!--
  BzPagination · BZ 原生分页（零 Element Plus 依赖、零新增 npm 依赖）
  =========================================================================
  一、EP 对齐清单（源码实测：node_modules/element-plus/es/components/pagination/）
  ------------------------------------------------------------------
  props（pagination.mjs paginationProps）：
   · total                 Number，缺席判定 EP 用 typeof!==number；BZ 收紧为「非有限数即缺席」（对齐
                           normalizeErpPagination 的 Number.isFinite 防 NaN 语义）
   · page-count            Number；与 total 同时给时 page-count 优先（pageCountBridge 同序）
   · pager-count           默认 7；EP validator：整数且 5<v<22 且奇数（非法值 EP 仅告警）；
                           BZ 差异：非法值内部钳制到 [5,21] 并奇数化，不渲染错乱布局
   · current-page          Number（受控）；BZ v-model:current-page
   · page-size             Number（受控）；BZ v-model:page-size
   · default-page-size     非受控初值，缺省等价 10
   · default-current-page  非受控初值，缺省等价 1
   · page-sizes            数组，缺省 [10,20,30,40,50,100]
   · layout                逗号分隔；'->' 之后部件进 rightwrapper；缺省 "prev, pager, next, jumper, ->, total"；
                           未知项 EP 渲染 undefined，BZ 过滤（更稳）
   · background / disabled / hide-on-single-page  Boolean，语义照抄
   · teleported / popper-class / popper-style / append-size-to
                           仅服务 EP 的 sizes 下拉（ElSelect 浮层）。BZ sizes 用原生 select
                           （零浮层、键盘/IME/读屏由浏览器承担），本组参数不适用，不实现
   · size / small          EP 尺寸轴。BZ 按 D17 单轴密度裁决不声明 size 属性：
                           EP size 语义由 [data-bz-density] 三档 + --bz-comp-control-height 承载
   · prev-text / next-text 支持（BZ 实现）；prev-icon / next-icon 不实现（BZ 内置箭头 SVG，
                           自定义文案走 prev-text/next-text）
  事件（paginationEmits）：
   · update:current-page(number) / update:page-size(number)
   · current-change(number) / size-change(number)
   · prev-click / next-click(number)：钳制后的新页码
   · change：EP 为 (currentPage, pageSize) 双参；BZ 定为对象 { currentPage, pageSize }
     （D07：对齐 ERP 对象载荷风格；差异已知会调用方）
  行为：
   · 越界钳制：setter 把 v 钳到 [1, pageCount]；displayPage 拉回越界当前页（含挂载即越界）
   · 改 pageSize 后重算并钳制 currentPage（EP handleSizeChange 同序）
   · pager 省略号算法（pager.vue pagers computed，逐条照抄）：
     half=(pagerCount-1)/2；pageCount>pagerCount 才出省略号；
     showPrev = cur > pagerCount-half；showNext = cur < pageCount-half；
     仅后段 2..pagerCount-1；仅前段 pageCount-(pagerCount-2)..pageCount-1；
     双侧 cur±(floor(pagerCount/2)-1)；无省略号 2..pageCount-1；
     首 1 与尾 pageCount 常驻（pageCount>1 才出尾项）
   · 省略号点击快速跳转 ±(pagerCount-2) 页并钳制（EP onPagerClick 同式）
   · assertValidUsage：total/page-count 至少其一，否则整体不渲染（EP return null）
   · BZ 差异：EP 无监听器时不发 update:*（vnodeProps 探测）；BZ 恒定发 update:*（标准
     Vue v-model 语义，父不接则受控值不动，等效）；同页重复操作去重不重复发事件
     （对齐 ErpPagination.visitPage，优于 EP 的重复 emit）

  二、项目真实调用点普查（2ee24db5 树，rg -e '<el-pagination($|[ >/])' src）
  ------------------------------------------------------------------
   · 241 处 / 212 文件；属性分布：:total 214、:page-size 214、:current-page 214、
     layout 213、:page-sizes 200、class 58、v-show 27、style 7、:pager-count 1、:background 1
   · layout 形态 TOP：「total, sizes, prev, pager, next, jumper」187 处；
     「total, sizes, prev, pager, next」24 处 → BZ 默认布局之外必须原样支持
   · 事件形态：@size-change 212、@current-change 199、v-model:page-size/current-page 各 32
   · 业务旧件 src/components/Pagination/index.vue（只读参考）：page/limit 命名 +
     autoScroll/hidden 包装，迁移时由适配层映射 page→current-page、limit→page-size

  三、与 BzErp/ErpPagination 的语义映射（迁移等价性依据）
  ------------------------------------------------------------------
   · page ↔ current-page；pageSize ↔ page-size；
     change {page,pageSize} ↔ change {currentPage,pageSize}（字段更名，载荷同为对象）
   · 钳制：normalizeErpPagination 的 page∈[1,maxPage]、maxPage=max(1,ceil(total/pageSize))
     与 BZ 内部实现逐条一致（BZ 用有限数判定兜 NaN）
   · buildErpPageItems 的固定 7 页窗口是 EP pager-count 算法的特例（pagerCount=7 时首尾
     常驻+双侧省略号形态一致），BZ 可等价覆盖
   · ERP showTotal/showJumper 开关 → BZ layout 含 total/jumper；loading 态 BZ 无对应
     （迁移建议 loading→disabled），待主会话裁定
-->
<script setup lang="ts">
import { computed, h, onMounted, ref, useAttrs, watch, type PropType, type VNode } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzPaginationProps, BzPaginationEmits } from './BzPagination.types.ts'

defineOptions({ name: 'BzPagination', inheritAttrs: false })

const props = withDefaults(defineProps<BzPaginationProps>(), {
  pagerCount: 7,
  pageSizes: () => [10, 20, 30, 40, 50, 100],
  layout: 'prev, pager, next, jumper, ->, total',
  background: false,
  disabled: false,
  hideOnSinglePage: false,
  prevText: '',
  nextText: '',
})

const emit = defineEmits<BzPaginationEmits>()
const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)

/** EP isAbsent 的收紧版：非有限数（NaN/Infinity）一律视为缺席，对齐 normalizeErpPagination */
const isAbsent = (v: unknown): boolean => typeof v !== 'number' || !Number.isFinite(v)

const innerPageSize = ref(isAbsent(props.defaultPageSize) ? 10 : (props.defaultPageSize as number))
const innerCurrentPage = ref(
  isAbsent(props.defaultCurrentPage) ? 1 : (props.defaultCurrentPage as number),
)

const pageSize = computed(() =>
  isAbsent(props.pageSize) ? innerPageSize.value : (props.pageSize as number),
)
const currentPageRaw = computed(() =>
  isAbsent(props.currentPage) ? innerCurrentPage.value : (props.currentPage as number),
)

const pageCount = computed(() => {
  if (!isAbsent(props.pageCount)) return Math.max(1, Math.floor(props.pageCount as number))
  if (!isAbsent(props.total)) return Math.max(1, Math.ceil((props.total as number) / pageSize.value))
  return 0
})

/** pager-count 防御：整数化 → 钳 [5,21] → 奇数化（EP 只告警，BZ 保证可渲染） */
const pagerCountSafe = computed(() => {
  let n = Math.trunc(props.pagerCount)
  if (!Number.isFinite(n)) n = 7
  n = Math.min(Math.max(n, 5), 21)
  if (n % 2 === 0) n = n >= 21 ? n - 1 : n + 1
  return n
})

/** 渲染与钳制一律用 displayPage：受控值越界时显示与事件都落到合法域 */
const displayPage = computed(() =>
  Math.min(Math.max(currentPageRaw.value, 1), Math.max(pageCount.value, 1)),
)

function setCurrent(v: number): void {
  if (props.disabled) return
  if (!Number.isFinite(v)) return
  const clamped = Math.min(Math.max(Math.trunc(v), 1), Math.max(pageCount.value, 1))
  if (clamped === currentPageRaw.value) return
  if (isAbsent(props.currentPage)) innerCurrentPage.value = clamped
  emit('update:current-page', clamped)
  emit('current-change', clamped)
}

/** 受控/改 pageSize 导致越界 → 拉回（immediate 覆盖「挂载即越界」） */
watch(
  displayPage,
  (v) => {
    if (v !== currentPageRaw.value) setCurrent(v)
  },
  { immediate: true },
)

watch(
  [displayPage, pageSize],
  ([page, size]) => {
    emit('change', { currentPage: page, pageSize: size })
  },
  { flush: 'post' },
)

/** layout 解析：'->' 之后部件进右移包装；未知部件过滤（EP 会渲染 undefined 占位） */
const KNOWN_PARTS = ['prev', 'pager', 'next', 'sizes', 'total', 'jumper'] as const
const segments = computed(() => {
  const left: string[] = []
  const right: string[] = []
  let inRight = false
  for (const token of props.layout.split(',').map((t) => t.trim())) {
    if (token === '->') {
      inRight = true
      continue
    }
    if (!KNOWN_PARTS.includes(token as (typeof KNOWN_PARTS)[number])) continue
    if (inRight) right.push(token)
    else left.push(token)
  }
  return [
    { right: false, parts: left },
    { right: true, parts: right },
  ]
})

const hasData = computed(() => !isAbsent(props.total) || !isAbsent(props.pageCount))
const visible = computed(
  () =>
    hasData.value &&
    segments.value.some((seg) => seg.parts.length > 0) &&
    !(props.hideOnSinglePage && pageCount.value <= 1),
)

const displayTotal = computed(() => (isAbsent(props.total) ? 0 : (props.total as number)))

/* -------- pager 省略号算法（逐条对齐 EP pager.vue pagers computed） -------- */
const pagerState = computed(() => {
  const count = pageCount.value
  const pc = pagerCountSafe.value
  const half = (pc - 1) / 2
  const cur = displayPage.value
  let showPrevMore = false
  let showNextMore = false
  if (count > pc) {
    showPrevMore = cur > pc - half
    showNextMore = cur < count - half
  }
  const numbers: number[] = []
  if (showPrevMore && !showNextMore) {
    for (let i = count - (pc - 2); i < count; i += 1) numbers.push(i)
  } else if (!showPrevMore && showNextMore) {
    for (let i = 2; i < pc; i += 1) numbers.push(i)
  } else if (showPrevMore && showNextMore) {
    const offset = Math.floor(pc / 2) - 1
    for (let i = cur - offset; i <= cur + offset; i += 1) numbers.push(i)
  } else {
    for (let i = 2; i < count; i += 1) numbers.push(i)
  }
  return { showPrevMore, showNextMore, numbers }
})

const stepCount = computed(() => pagerCountSafe.value - 2)

/* -------- 交互 -------- */
const prevDisabled = computed(() => props.disabled || displayPage.value <= 1)
const nextDisabled = computed(() => props.disabled || displayPage.value >= pageCount.value)

function handlePrev(): void {
  if (props.disabled) return
  const target = Math.max(displayPage.value - 1, 1)
  setCurrent(target)
  emit('prev-click', target)
}
function handleNext(): void {
  if (props.disabled) return
  const target = Math.min(displayPage.value + 1, Math.max(pageCount.value, 1))
  setCurrent(target)
  emit('next-click', target)
}
function handleQuickMove(forward: boolean): void {
  if (props.disabled) return
  setCurrent(displayPage.value + (forward ? stepCount.value : -stepCount.value))
}
function handleSizeSelect(event: Event): void {
  if (props.disabled) return
  const selected = Number((event.target as HTMLSelectElement).value)
  if (!Number.isFinite(selected) || selected < 1) return
  const size = Math.floor(selected)
  if (size === pageSize.value) return
  if (isAbsent(props.pageSize)) innerPageSize.value = size
  emit('update:page-size', size)
  emit('size-change', size)
  const nextCount = !isAbsent(props.pageCount)
    ? Math.max(1, Math.floor(props.pageCount as number))
    : Math.max(1, Math.ceil(displayTotal.value / size))
  if (currentPageRaw.value > nextCount) setCurrent(nextCount)
}

/* -------- jumper -------- */
const jumperInput = ref<string | null>(null)
const jumperValue = computed(() => jumperInput.value ?? String(displayPage.value))

function onJumperInput(event: Event): void {
  if (props.disabled) return
  jumperInput.value = (event.target as HTMLInputElement).value
}
function submitJumper(event?: Event): void {
  // 回显同步：VTU/jsdom 与真实浏览器都会在 input+change 同帧到达（如 VTU.setValue 先 input 后
  // change），此时 vdom value 从未离开旧值、Vue diff 判定 props 未变化不会 patch input，
  // 必须对元素做命令式回写；随后置 null 让显示权交回 displayPage（翻页后能自然跟随）。
  // 元素从事件 target 取，不用模板 ref：part vnode 在 computed 里创建，
  // Vue 会警告 "ref cannot be used on hoisted vnodes" 且不注册 owner，ref 不可靠。
  const el = event ? (event.target as HTMLInputElement) : null
  const sync = (): void => {
    const target = String(displayPage.value)
    if (el && el.value !== target) {
      el.value = target
    }
    jumperInput.value = null
  }
  if (props.disabled) {
    sync()
    return
  }
  const raw = (jumperInput.value ?? '').trim()
  if (raw === '') {
    sync()
    return
  }
  const n = Number(raw)
  if (!Number.isFinite(n)) {
    sync()
    return
  }
  setCurrent(n)
  sync()
}

/* -------- 键盘：pager 内左右方向键移动焦点（Enter/Space 由原生 button 承担，不双绑防双触发） -------- */
function onPagerKeydown(event: KeyboardEvent): void {
  if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return
  // 容器取 currentTarget（keydown 绑在 ul 上），不用模板 ref：
  // part vnode 在 computed 里创建，Vue 会警告 "ref cannot be used on hoisted vnodes" 且不注册 owner。
  const container = event.currentTarget as HTMLElement | null
  if (!container) return
  const buttons = Array.from(container.querySelectorAll<HTMLButtonElement>('button:not(:disabled)'))
  const idx = buttons.indexOf(event.target as HTMLButtonElement)
  if (idx < 0) return
  const target =
    event.key === 'ArrowRight' ? Math.min(idx + 1, buttons.length - 1) : Math.max(idx - 1, 0)
  buttons[target]?.focus()
  event.preventDefault()
}

/* -------- 渲染片段 -------- */
function chevron(forward: boolean): VNode {
  return h(
    'svg',
    {
      class: 'bz-pagination__icon',
      viewBox: '0 0 24 24',
      'aria-hidden': 'true',
      focusable: 'false',
    },
    [
      h('path', {
        d: forward ? 'M9 5 16 12 9 19' : 'M15 5 8 12 15 19',
        fill: 'none',
        stroke: 'currentColor',
        'stroke-width': '2',
        'stroke-linecap': 'round',
        'stroke-linejoin': 'round',
      }),
    ],
  )
}

function numberItem(page: number): VNode {
  const active = page === displayPage.value
  return h('li', [
    h(
      'button',
      {
        type: 'button',
        class: 'bz-pagination__number',
        disabled: props.disabled,
        'aria-current': active ? 'page' : undefined,
        'aria-label': `第 ${page} 页`,
        onClick: () => setCurrent(page),
      },
      String(page),
    ),
  ])
}

function moreItem(forward: boolean): VNode {
  return h('li', [
    h(
      'button',
      {
        type: 'button',
        class: 'bz-pagination__more',
        disabled: props.disabled,
        'aria-label': `${forward ? '向后' : '向前'} ${stepCount.value} 页`,
        onClick: () => handleQuickMove(forward),
      },
      '…',
    ),
  ])
}

function renderPart(part: string): VNode | null {
  switch (part) {
    case 'prev':
      return h(
        'button',
        {
          type: 'button',
          class: ['bz-pagination__btn', 'bz-pagination__prev'],
          disabled: prevDisabled.value,
          'aria-disabled': prevDisabled.value ? 'true' : undefined,
          'aria-label': '上一页',
          onClick: handlePrev,
        },
        props.prevText ? props.prevText : chevron(false),
      )
    case 'next':
      return h(
        'button',
        {
          type: 'button',
          class: ['bz-pagination__btn', 'bz-pagination__next'],
          disabled: nextDisabled.value,
          'aria-disabled': nextDisabled.value ? 'true' : undefined,
          'aria-label': '下一页',
          onClick: handleNext,
        },
        props.nextText ? props.nextText : chevron(true),
      )
    case 'pager':
      return h(
        'ul',
        {
          class: 'bz-pagination__pager',
          onKeydown: (event: KeyboardEvent) => onPagerKeydown(event),
        },
        [
          pageCount.value > 0 ? numberItem(1) : null,
          pagerState.value.showPrevMore ? moreItem(false) : null,
          ...pagerState.value.numbers.map((p) => numberItem(p)),
          pagerState.value.showNextMore ? moreItem(true) : null,
          pageCount.value > 1 ? numberItem(pageCount.value) : null,
        ],
      )
    case 'sizes':
      return h(
        'select',
        {
          class: 'bz-pagination__sizes-select',
          value: String(pageSize.value),
          disabled: props.disabled,
          'aria-label': '每页条数',
          onChange: handleSizeSelect,
        },
        props.pageSizes.map((size) => h('option', { value: String(size) }, `${size} 条/页`)),
      )
    case 'total':
      return h('span', { class: 'bz-pagination__total' }, `共 ${displayTotal.value} 条`)
    case 'jumper':
      return h('span', { class: 'bz-pagination__jump' }, [
        h('span', { class: 'bz-pagination__goto' }, '前往'),
        h('input', {
          class: 'bz-pagination__editor',
          type: 'number',
          min: 1,
          max: Math.max(pageCount.value, 1),
          value: jumperValue.value,
          disabled: props.disabled,
          'aria-label': '页码',
          onInput: onJumperInput,
          onChange: submitJumper,
          onKeydown: (event: KeyboardEvent) => {
            if (event.key === 'Enter') submitJumper(event)
          },
        }),
        h('span', { class: 'bz-pagination__classifier' }, '页'),
      ])
    default:
      return null
  }
}

/**
 * 分组节点：vnode 在根组件的渲染 effect 内创建（经 groups computed 求值），
 * 反应性追踪与 scoped 样式 data-v 标注均归属根组件；PartHost 只做透传挂载。
 * （此前用 render 函数子件 LayoutPart 承载部件，vnode 创建于子件作用域：
 *   data-v 缺失致样式旁落，且 jumperInput 写入与渲染时序错乱回显失效。）
 */
const PartHost = {
  name: 'BzPaginationPart',
  props: { node: { type: Object as PropType<VNode>, required: true } },
  setup: (p: { node: VNode }) => () => p.node,
}

const groups = computed(() =>
  segments.value.map((seg) => ({
    right: seg.right,
    nodes: seg.parts
      .map((part) => renderPart(part))
      .filter((n): n is VNode => n !== null),
  })),
)

const rootClasses = computed(() => ({
  'bz-pagination--background': props.background,
}))

onMounted(() => {
  if (visible.value) reportBzDiagnostics({ host: rootRef.value })
  if (import.meta.env.DEV && !hasData.value) {
    console.warn('[BZ] BzPagination：total 与 page-count 至少需给其一，否则整体不渲染（EP 同规则）')
  }
})
</script>

<template>
  <nav
    v-if="visible"
    ref="rootRef"
    class="bz-pagination"
    :class="rootClasses"
    aria-label="分页"
    :aria-disabled="disabled ? 'true' : undefined"
    v-bind="attrs"
  >
    <template v-for="(g, gi) in groups" :key="gi">
      <div v-if="g.right && g.nodes.length" class="bz-pagination__rightwrapper">
        <PartHost v-for="(node, ni) in g.nodes" :key="ni" :node="node" />
      </div>
      <template v-else-if="!g.right">
        <PartHost v-for="(node, ni) in g.nodes" :key="`l${gi}-${ni}`" :node="node" />
      </template>
    </template>
  </nav>
</template>

<style scoped>
.bz-pagination {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--bz-comp-control-gap);
  font-size: var(--bz-comp-control-font-size);
  color: var(--bz-color-text-primary);
}

.bz-pagination__rightwrapper {
  display: flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  margin-inline-start: auto;
}

.bz-pagination__btn,
.bz-pagination__number,
.bz-pagination__more {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: var(--bz-comp-control-height-sm);
  padding: 0;
  border: var(--bz-border-width) solid transparent;
  border-radius: var(--bz-comp-control-radius);
  background: transparent;
  color: var(--bz-color-text-secondary);
  font: inherit;
  font-size: var(--bz-comp-control-font-size);
  cursor: pointer;
  user-select: none;
}

.bz-pagination__number,
.bz-pagination__more {
  min-width: var(--bz-comp-control-height-sm);
}

.bz-pagination__btn {
  padding-inline: var(--bz-comp-control-padding-x);
}

.bz-pagination__btn:hover:not(:disabled),
.bz-pagination__number:hover:not(:disabled),
.bz-pagination__more:hover:not(:disabled) {
  color: var(--bz-color-action-primary);
  background: var(--bz-color-surface-hover);
}

.bz-pagination__number[aria-current='page'] {
  border-color: var(--bz-color-action-primary);
  background: var(--bz-color-action-primary);
  color: var(--bz-color-text-inverse);
}

.bz-pagination__btn:disabled,
.bz-pagination__number:disabled,
.bz-pagination__more:disabled {
  color: var(--bz-color-text-disabled);
  cursor: not-allowed;
}

.bz-pagination__btn:focus-visible,
.bz-pagination__number:focus-visible,
.bz-pagination__more:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

/* background 形态：非当前页给浅底，与 EP background 语义一致 */
.bz-pagination--background .bz-pagination__btn,
.bz-pagination--background .bz-pagination__number,
.bz-pagination--background .bz-pagination__more {
  background: var(--bz-color-surface-subtle);
}

.bz-pagination--background .bz-pagination__number[aria-current='page'] {
  background: var(--bz-color-action-primary);
}

.bz-pagination__icon {
  width: calc(var(--bz-comp-control-height) * 0.4);
  height: calc(var(--bz-comp-control-height) * 0.4);
}

.bz-pagination__pager {
  display: flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  margin: 0;
  padding: 0;
  list-style: none;
}

.bz-pagination__sizes-select {
  height: var(--bz-comp-control-height);
  padding-inline: var(--bz-comp-control-padding-x);
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-comp-control-radius);
  background: var(--bz-color-surface-card);
  color: var(--bz-color-text-primary);
  font: inherit;
  font-size: var(--bz-comp-control-font-size);
}

.bz-pagination__sizes-select:disabled {
  color: var(--bz-color-text-disabled);
  background: var(--bz-color-surface-subtle);
  cursor: not-allowed;
}

.bz-pagination__total {
  color: var(--bz-color-text-secondary);
  font-size: var(--bz-comp-control-font-size);
}

.bz-pagination__jump {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  color: var(--bz-color-text-secondary);
}

.bz-pagination__goto,
.bz-pagination__classifier {
  font-size: var(--bz-comp-control-font-size);
}

.bz-pagination__editor {
  width: calc(var(--bz-comp-control-height) * 1.6);
  height: var(--bz-comp-control-height);
  padding-inline: var(--bz-space-inline-sm);
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-comp-control-radius);
  background: var(--bz-color-surface-card);
  color: var(--bz-color-text-primary);
  font: inherit;
  font-size: var(--bz-comp-control-font-size);
  appearance: textfield;
}

.bz-pagination__editor::-webkit-inner-spin-button,
.bz-pagination__editor::-webkit-outer-spin-button {
  margin: 0;
  appearance: none;
}

.bz-pagination__editor:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-pagination__editor:disabled {
  color: var(--bz-color-text-disabled);
  background: var(--bz-color-surface-subtle);
}
</style>
