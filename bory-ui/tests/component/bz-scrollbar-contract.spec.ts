/**
 * BzScrollbar · 滚动容器契约（vitest + jsdom）
 * ---------------------------------------------------------------------------
 * 判据来源（node_modules/element-plus/es/components/scrollbar 实测回读，非记忆）：
 *  · scrollbar.vue.mjs
 *      wrapKls = [wrapClass, 'el-scrollbar__wrap', native?无:'el-scrollbar__wrap--hidden-default']
 *      height/maxHeight 经 addUnit 施加在 **wrap** 的 style 上（不是根）；
 *      view = 动态组件 tag（默认 div），类为 'el-scrollbar__view' + viewClass；
 *      handleScroll 抛 { scrollTop, scrollLeft }（非原生 event 对象）；
 *      updateBar 有 rafId 单飞守卫（一帧最多一次 bar 重算）；
 *      expose = { wrapRef, update, scrollTo, setScrollTop, setScrollLeft, handleScroll }；
 *      noresize 关闭 ResizeObserver(view)/ResizeObserver(wrap)/window resize 三个监听。
 *  · thumb.vue.mjs / bar.mjs / util.mjs
 *      轨道 DOM 常驻，v-show="always || visible"；visible 在鼠标进入且 size 非零才真，
 *      即 **内容不溢出（size=NaN/0）时轨道永不出现**；
 *      renderThumbStyle = { [size]: `${ratio}%`, transform: translate${axis}(${move}%) }；
 *      GAP=4px 端隙与拖拽（mousedown/mousemove 文档监听、onselectstart 屏蔽）未移植。
 *  BZ 差异点（登记于 migration-baseline el-scrollbar.note）：
 *      @scroll 做了 rAF 节流（EP 不节流，仅 bar 重算节流）——本文件把节流语义钉死；
 *      轨道显隐用 v-show（EP 为 opacity + fade transition）。
 *  jsdom 事实：getBoundingClientRect / offset* / client* / scroll* 恒为 0，
 *      溢出判定必须用 Object.defineProperty 打桩 scrollHeight/clientHeight 等，
 *      禁止用假尺寸断言凑数。
 */
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzScrollbar from '../../src/components/Bz/BzScrollbar/BzScrollbar.vue'
import { initBzTestAppearance } from './bz-helpers'

enableAutoUnmount(afterEach)

beforeEach(() => {
  initBzTestAppearance()
})

afterEach(() => {
  document.body.innerHTML = ''
  vi.restoreAllMocks()
})

function mountScrollbar(props: Record<string, unknown> = {}, slotsText = '内容') {
  return mount(BzScrollbar, { props, slots: { default: slotsText }, attachTo: document.body })
}

/** 等一帧（rAF 可用时走 rAF；双帧保险节流回调已执行） */
async function nextFrames(n = 2): Promise<void> {
  for (let i = 0; i < n; i += 1) {
    await new Promise<void>((resolve) => {
      if (typeof requestAnimationFrame === 'function') requestAnimationFrame(() => resolve())
      else setTimeout(resolve, 0)
    })
  }
}

/** jsdom 无布局：按需要覆写 wrap 的滚动几何（scrollTop/scrollLeft 定义为可写，返回 wrap 元素） */
function stubWrapGeometry(
  wrapper: ReturnType<typeof mountScrollbar>,
  dims: Partial<{ scrollHeight: number; clientHeight: number; scrollWidth: number; clientWidth: number; scrollTop: number; scrollLeft: number }>,
): HTMLElement {
  const wrap = wrapper.find('.bz-scrollbar__wrap').element as HTMLElement
  for (const [key, value] of Object.entries(dims)) {
    let current = value
    Object.defineProperty(wrap, key, {
      get: () => current,
      set: (v: number) => {
        current = v
      },
      configurable: true,
    })
  }
  return wrap
}

describe('BzScrollbar', () => {
  it('三段式结构：根 bz-scrollbar > bz-scrollbar__wrap > bz-scrollbar__view，内容落 view', () => {
    const wrapper = mountScrollbar()
    expect(wrapper.classes()).toContain('bz-scrollbar')
    const wrap = wrapper.find('.bz-scrollbar__wrap')
    expect(wrap.exists()).toBe(true)
    const view = wrap.find('.bz-scrollbar__view')
    expect(view.exists()).toBe(true)
    expect(view.element.tagName).toBe('DIV')
    expect(view.text()).toBe('内容')
  })

  it('tag 动态视图标签（EP tag）：tag=section 时 view 渲染为 section', () => {
    const wrapper = mountScrollbar({ tag: 'section' })
    const view = wrapper.find('.bz-scrollbar__view')
    expect(view.element.tagName).toBe('SECTION')
  })

  it('class 落根（ScrollPane 用法），wrap-class / view-class 分别落 wrap / view（Sidebar 用法）', () => {
    const wrapper = mountScrollbar({ wrapClass: 'scrollbar-wrapper', viewClass: 'view-x', class: 'scroll-container' })
    expect(wrapper.classes()).toContain('scroll-container')
    expect(wrapper.classes()).toContain('bz-scrollbar')
    expect(wrapper.find('.bz-scrollbar__wrap').classes()).toContain('scrollbar-wrapper')
    expect(wrapper.find('.bz-scrollbar__view').classes()).toContain('view-x')
  })

  it('height / max-height 施加在 wrap 上（EP addUnit：number 补 px，string 原样）', () => {
    const wrapper = mountScrollbar({ maxHeight: 320, height: '20%' })
    const style = wrapper.find('.bz-scrollbar__wrap').attributes('style') ?? ''
    expect(style).toContain('max-height: 320px')
    expect(style).toContain('height: 20%')
  })

  it('jsdom 默认零尺寸 = 未溢出：纵横两轨均 display:none，悬停也不出现', async () => {
    const wrapper = mountScrollbar()
    await nextFrames()
    const barY = wrapper.find('.bz-scrollbar__bar--vertical')
    const barX = wrapper.find('.bz-scrollbar__bar--horizontal')
    expect(barY.exists()).toBe(true)
    expect(barY.attributes('style') ?? '').toContain('display: none')
    expect(barX.attributes('style') ?? '').toContain('display: none')
    await wrapper.find('.bz-scrollbar').trigger('mouseenter')
    expect(barY.attributes('style') ?? '').toContain('display: none')
  })

  it('溢出 + 悬停才出现纵轨；滑块尺寸=client/scroll 比例（EP renderThumbStyle 口径）', async () => {
    const wrapper = mountScrollbar()
    stubWrapGeometry(wrapper, { scrollHeight: 500, clientHeight: 200 })
    ;(wrapper.vm as unknown as { update: () => void }).update()
    await nextFrames()
    const barY = wrapper.find('.bz-scrollbar__bar--vertical')
    expect(barY.attributes('style') ?? '').toContain('display: none')
    await wrapper.find('.bz-scrollbar').trigger('mouseenter')
    expect(barY.attributes('style') ?? '').not.toContain('display: none')
    const thumb = barY.find('.bz-scrollbar__thumb')
    expect(thumb.attributes('style') ?? '').toContain('height: 40%')
  })

  it('always：不悬停也常驻轨道（EP always || visible 的 v-show 语义）', async () => {
    const wrapper = mountScrollbar({ always: true })
    await nextFrames()
    const barY = wrapper.find('.bz-scrollbar__bar--vertical')
    expect(barY.attributes('style') ?? '').not.toContain('display: none')
  })

  it('@scroll 节流：同帧多次滚动只抛一次，payload 为 {scrollTop,scrollLeft}', async () => {
    const wrapper = mountScrollbar()
    const wrap = stubWrapGeometry(wrapper, { scrollTop: 10, scrollLeft: 4 })
    await wrap.dispatchEvent(new Event('scroll'))
    wrap.scrollTop = 20
    await wrap.dispatchEvent(new Event('scroll'))
    // 帧尾之前不得抛出（同步零发射 = 节流生效）
    expect(wrapper.emitted('scroll') ?? []).toHaveLength(0)
    await nextFrames()
    const events = wrapper.emitted('scroll') ?? []
    expect(events).toHaveLength(1)
    expect(events[0][0]).toEqual({ scrollTop: 20, scrollLeft: 4 })
    // 下一帧再滚动可再抛（节流不是只发一次）
    wrap.scrollTop = 30
    await wrap.dispatchEvent(new Event('scroll'))
    await nextFrames()
    expect((wrapper.emitted('scroll') ?? []).length).toBe(2)
  })

  it('noresize=true 不挂 ResizeObserver；默认为 root 与 wrap 各挂一个', () => {
    const observed: unknown[] = []
    class FakeRO {
      constructor(cb: ResizeObserverCallback) {
        void cb
      }
      observe(target: unknown): void {
        observed.push(target)
      }
      disconnect(): void {}
    }
    vi.stubGlobal('ResizeObserver', FakeRO)
    mountScrollbar({ noresize: true })
    expect(observed).toHaveLength(0)
    observed.length = 0
    mountScrollbar()
    expect(observed).toHaveLength(2)
    vi.unstubAllGlobals()
  })

  it('expose 对齐 EP：wrapRef / update / setScrollTop / setScrollLeft / scrollTo', () => {
    const wrapper = mountScrollbar()
    const vm = wrapper.vm as unknown as {
      wrapRef: HTMLElement
      update: () => void
      setScrollTop: (v: number) => void
      setScrollLeft: (v: number) => void
      scrollTo: (x: number, y: number) => void
    }
    expect(vm.wrapRef).toBe(wrapper.find('.bz-scrollbar__wrap').element)
    expect(typeof vm.update).toBe('function')
    const wrap = stubWrapGeometry(wrapper, {})
    vm.setScrollTop(12)
    vm.setScrollLeft(5)
    expect([wrap.scrollTop, wrap.scrollLeft]).toEqual([12, 5])
    const scrollToSpy = vi.fn()
    Object.defineProperty(wrap, 'scrollTo', { value: scrollToSpy, configurable: true })
    vm.scrollTo(1, 2)
    expect(scrollToSpy).toHaveBeenCalledWith(1, 2)
  })
})
