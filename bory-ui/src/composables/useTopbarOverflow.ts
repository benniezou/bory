import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
  watch,
  type Ref
} from 'vue'

export interface TopbarDomainItem {
  key: string
  label: string
  path?: string
  icon?: string
}

export interface UseTopbarOverflowOptions {
  /** 域容器 ref（对应 .aerps-topbar__domains） */
  containerRef: Ref<HTMLElement | null>
  /** 全部一级域配置（保持固定顺序） */
  domains: Ref<TopbarDomainItem[]> | TopbarDomainItem[]
  /** 为“更多”按钮预留的宽度（含 gap），默认 88px */
  moreButtonReserveWidth?: number
  /** 项之间间距（需与 CSS gap 对齐），默认 4px */
  itemGap?: number
}

export function useTopbarOverflow(options: UseTopbarOverflowOptions) {
  const {
    containerRef,
    domains,
    moreButtonReserveWidth = 88,
    itemGap = 4
  } = options

  const visibleCount = ref<number>(Number.MAX_SAFE_INTEGER)
  const itemWidths = ref<Record<string, number>>({})
  let observer: ResizeObserver | null = null
  let rafId: number | null = null
  let timerId: number | null = null
  let disposed = false
  let measureRetries = 0

  const domainList = computed<TopbarDomainItem[]>(() =>
    Array.isArray(domains) ? domains : domains.value
  )

  const visibleDomains = computed<TopbarDomainItem[]>(() =>
    domainList.value.slice(0, visibleCount.value)
  )

  const overflowDomains = computed<TopbarDomainItem[]>(() =>
    domainList.value.slice(visibleCount.value)
  )

  const hasOverflow = computed<boolean>(() => overflowDomains.value.length > 0)

  function measureItemWidths() {
    const container = containerRef.value
    if (!container) return

    const els = container.querySelectorAll('[data-domain-key]')
    if (els.length === 0) return

    const nextWidths: Record<string, number> = { ...itemWidths.value }
    els.forEach((el: Element) => {
      const node = el as HTMLElement
      const key = node.getAttribute('data-domain-key')
      if (key === null || key === '') return
      // getBoundingClientRect().width 保留亚像素精度，向上取整避免边缘抖动
      const width = Math.ceil(node.getBoundingClientRect().width)
      if (width > 0) {
        nextWidths[key] = width
      }
    })
    itemWidths.value = nextWidths
  }

  function recalculate() {
    if (disposed) return

    const container = containerRef.value
    const list = domainList.value as TopbarDomainItem[]
    if (!container || list.length === 0) {
      visibleCount.value = list.length
      return
    }

    measureItemWidths()

    const containerWidth = container.clientWidth
    if (containerWidth <= 0) return

    const widths: number[] = list.map((item: TopbarDomainItem) => itemWidths.value[item.key] ?? 0)
    // 如果尚有未测量的项，先放开渲染一帧再测量
    if (widths.some((width: number) => width === 0)) {
      visibleCount.value = list.length
      if (measureRetries < 2) {
        measureRetries += 1
        nextTick(() => {
          if (disposed) return
          measureItemWidths()
          recalculate()
        })
      }
      return
    }
    measureRetries = 0

    const totalWidth =
      widths.reduce((sum: number, width: number) => sum + width, 0) + Math.max(0, list.length - 1) * itemGap

    // 全部能放下时，不需要预留“更多”按钮宽度
    if (totalWidth <= containerWidth) {
      visibleCount.value = list.length
      return
    }

    const usableWidth = Math.max(0, containerWidth - moreButtonReserveWidth)
    let used = 0
    let count = 0

    for (let i = 0; i < list.length; i += 1) {
      const nextCost = widths[i] + (count > 0 ? itemGap : 0)
      if (used + nextCost <= usableWidth) {
        used += nextCost
        count += 1
      } else {
        break
      }
    }

    // 至少保留 1 个域，避免极端窄屏下完全空白
    visibleCount.value = Math.max(1, count)
  }

  function clearScheduled() {
    if (rafId !== null) {
      cancelAnimationFrame(rafId)
      rafId = null
    }
    if (timerId !== null) {
      window.clearTimeout(timerId)
      timerId = null
    }
  }

  function runScheduled() {
    clearScheduled()
    if (disposed) return
    recalculate()
  }

  function scheduleRecalculate() {
    if (disposed) return
    if (rafId !== null) cancelAnimationFrame(rafId)
    if (timerId !== null) window.clearTimeout(timerId)
    rafId = requestAnimationFrame(() => {
      rafId = null
      runScheduled()
    })
    // 隐藏标签页或后台节流时 rAF 不触发，用定时器兜底完成折叠
    timerId = window.setTimeout(() => {
      timerId = null
      runScheduled()
    }, 80)
  }

  function remeasureAll() {
    if (disposed) return
    measureRetries = 0
    // 先放开全部域让隐藏项进入 DOM 参与测量，再立即折叠，避免闪烁
    visibleCount.value = domainList.value.length
    nextTick(() => {
      if (disposed) return
      measureItemWidths()
      recalculate()
    })
  }

  onMounted(() => {
    void nextTick(() => {
      if (disposed) return
      recalculate()
      if (containerRef.value && typeof ResizeObserver !== 'undefined') {
        observer = new ResizeObserver(() => {
          scheduleRecalculate()
        })
        observer.observe(containerRef.value)
      }
    })
    if (typeof document !== 'undefined' && document.fonts?.ready) {
      document.fonts.ready.then(() => {
        remeasureAll()
      }).catch(() => {})
    }
    window.addEventListener('resize', scheduleRecalculate)
  })

  watch(
    domainList,
    () => {
      remeasureAll()
    },
    { deep: true }
  )

  onBeforeUnmount(() => {
    disposed = true
    clearScheduled()
    window.removeEventListener('resize', scheduleRecalculate)
    observer?.disconnect()
    observer = null
  })

  return {
    visibleDomains,
    overflowDomains,
    hasOverflow,
    recalculate: scheduleRecalculate
  }
}
