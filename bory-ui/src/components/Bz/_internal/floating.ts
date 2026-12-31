import { onBeforeUnmount, onMounted, ref, unref, watch, type Ref } from 'vue'

export type BzFloatingPlacement = 'top' | 'right' | 'bottom' | 'left'

export interface BzFloatingRect {
  top: number
  left: number
  width: number
  height: number
}

export interface BzFloatingComputeOptions {
  offset?: number
  viewportPadding?: number
  viewportWidth?: number
  viewportHeight?: number
}

export interface BzFloatingPosition {
  top: number
  left: number
  placement: BzFloatingPlacement
}

const OPPOSITE: Record<BzFloatingPlacement, BzFloatingPlacement> = {
  top: 'bottom',
  bottom: 'top',
  left: 'right',
  right: 'left',
}

function placeFor(
  trigger: BzFloatingRect,
  floating: BzFloatingRect,
  placement: BzFloatingPlacement,
  offset: number,
): { top: number; left: number } {
  if (placement === 'top') {
    return {
      top: trigger.top - floating.height - offset,
      left: trigger.left + (trigger.width - floating.width) / 2,
    }
  }
  if (placement === 'bottom') {
    return {
      top: trigger.top + trigger.height + offset,
      left: trigger.left + (trigger.width - floating.width) / 2,
    }
  }
  if (placement === 'left') {
    return {
      top: trigger.top + (trigger.height - floating.height) / 2,
      left: trigger.left - floating.width - offset,
    }
  }
  return {
    top: trigger.top + (trigger.height - floating.height) / 2,
    left: trigger.left + trigger.width + offset,
  }
}

function fitsViewport(
  pos: { top: number; left: number },
  floating: BzFloatingRect,
  padding: number,
  width: number,
  height: number,
): boolean {
  return (
    pos.top >= padding &&
    pos.left >= padding &&
    pos.top + floating.height <= height - padding &&
    pos.left + floating.width <= width - padding
  )
}

function clamp(value: number, min: number, max: number): number {
  if (max < min) return min
  return Math.min(Math.max(value, min), max)
}

/** 纯函数：根据 trigger/浮层矩形计算 fixed 坐标，先 flip 找可完整容纳的方向，再 shift 夹紧到视口 */
export function computeBzFloatingPosition(
  trigger: BzFloatingRect,
  floating: BzFloatingRect,
  preferred: BzFloatingPlacement,
  options: BzFloatingComputeOptions = {},
): BzFloatingPosition {
  const offset = options.offset ?? 6
  const padding = options.viewportPadding ?? 8
  const viewportWidth = options.viewportWidth ?? 1024
  const viewportHeight = options.viewportHeight ?? 768

  let placement = preferred
  let pos = placeFor(trigger, floating, placement, offset)
  if (!fitsViewport(pos, floating, padding, viewportWidth, viewportHeight)) {
    const opposite = OPPOSITE[preferred]
    const alt = placeFor(trigger, floating, opposite, offset)
    if (fitsViewport(alt, floating, padding, viewportWidth, viewportHeight)) {
      placement = opposite
      pos = alt
    }
  }

  const maxLeft = viewportWidth - padding - floating.width
  const maxTop = viewportHeight - padding - floating.height
  return {
    placement,
    top: clamp(pos.top, padding, maxTop),
    left: clamp(pos.left, padding, maxLeft),
  }
}

export interface UseBzFloatingOptions {
  placement?: BzFloatingPlacement | Ref<BzFloatingPlacement>
  offset?: number
  viewportPadding?: number
  open?: Ref<boolean>
}

export function useBzFloating(
  triggerRef: Ref<HTMLElement | null>,
  floatingRef: Ref<HTMLElement | null>,
  options: UseBzFloatingOptions = {},
) {
  const placement = ref<BzFloatingPlacement>(unref(options.placement) ?? 'top')
  const style = ref<Record<string, string>>({
    position: 'fixed',
    top: '0px',
    left: '0px',
    zIndex: 'var(--bz-z-popover)',
  })

  function update(): void {
    if (typeof window === 'undefined') return
    const trigger = triggerRef.value
    const floating = floatingRef.value
    if (!trigger || !floating) return
    const triggerRect = trigger.getBoundingClientRect()
    const floatingRect = floating.getBoundingClientRect()
    const preferred = unref(options.placement) ?? 'top'
    const result = computeBzFloatingPosition(
      { top: triggerRect.top, left: triggerRect.left, width: triggerRect.width, height: triggerRect.height },
      { top: 0, left: 0, width: floatingRect.width, height: floatingRect.height },
      preferred,
      {
        offset: options.offset,
        viewportPadding: options.viewportPadding,
        viewportWidth: window.innerWidth || 1024,
        viewportHeight: window.innerHeight || 768,
      },
    )
    placement.value = result.placement
    style.value = {
      position: 'fixed',
      top: `${Math.round(result.top)}px`,
      left: `${Math.round(result.left)}px`,
      zIndex: 'var(--bz-z-popover)',
    }
  }

  function onViewportChange(): void {
    update()
  }

  watch(
    () => unref(options.placement),
    (value) => {
      if (value) placement.value = value
      update()
    },
  )

  if (options.open) {
    watch(options.open, (isOpen) => {
      if (isOpen) update()
    })
  }

  onMounted(() => {
    if (typeof window !== 'undefined') {
      window.addEventListener('resize', onViewportChange)
      window.addEventListener('scroll', onViewportChange, true)
    }
  })

  onBeforeUnmount(() => {
    if (typeof window !== 'undefined') {
      window.removeEventListener('resize', onViewportChange)
      window.removeEventListener('scroll', onViewportChange, true)
    }
  })

  return { placement, style, update }
}
