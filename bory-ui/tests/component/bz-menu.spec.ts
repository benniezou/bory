/**
 * BzMenu / BzMenuItem / BzSubMenu · 导航件行为契约（vitest + jsdom）
 * ---------------------------------------------------------------------------
 * 契约来源（见 BZ-COMP/collapse-menu.md 普查表）：
 *   EP 实测调用点 3 处，全部在 src/layout/**：
 *     Sidebar/index.vue:5-16（vertical + collapse + unique-opened + 三个传色 API）
 *     TopNav/index.vue:2-32（horizontal + @select="handleSelect" → router.push）
 *     TopBar/index.vue:2-11（horizontal + 传色）
 *   views / components 目录下 el-menu 用量为 0。
 *   关键事实：三处均未用 router 属性（导航由 app-link 包裹或 @select 里的 router.push 完成），
 *   所以 BzMenu 不引入 vue-router，改用「href 渲染真实 a 标签 + select(index, keyPath) 事件」解耦。
 *
 * 覆盖：menubar/menu 角色分级、aria-haspopup/expanded/controls、逐键键盘路径
 *      （同级前后、Home/End、进出子菜单、Enter/Space 激活、Escape 归还焦点）、
 *      禁用项移出 Tab 序且不可激活、受控高亮与 keyPath、折叠态可访问名称、
 *      unique-opened、弹层模式悬停开合、不依赖 vue-router、密度诊断。
 */
import { describe, it, expect, afterEach, vi } from 'vitest'
import { mount, enableAutoUnmount, type VueWrapper } from '@vue/test-utils'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { h } from 'vue'
import BzMenu from '../../src/components/Bz/BzMenu/BzMenu.vue'
import BzMenuItem from '../../src/components/Bz/BzMenuItem/BzMenuItem.vue'
import BzSubMenu from '../../src/components/Bz/BzSubMenu/BzSubMenu.vue'
import { resolveBzMenuKeyAction } from '../../src/components/Bz/_internal/menuKeyboard.ts'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'

enableAutoUnmount(afterEach)

let attached: HTMLElement[] = []
function mountHost(density = 'standard'): HTMLElement {
  const el = document.createElement('div')
  el.setAttribute('data-bz-density', density)
  document.body.appendChild(el)
  attached.push(el)
  return el
}

afterEach(() => {
  attached.forEach((el) => el.remove())
  attached = []
})

/** 三个同层条目：甲（可用）、乙（禁用）、生产（子菜单，含两个子项） */
const children = () => [
  h(BzMenuItem, { index: 'home' }, { default: () => '首页' }),
  h(BzMenuItem, { index: 'order', disabled: true }, { default: () => '订单' }),
  h(
    BzSubMenu,
    { index: 'prod', title: '生产' },
    {
      default: () => [
        h(BzMenuItem, { index: 'prod-a' }, { default: () => '工序 A' }),
        h(BzMenuItem, { index: 'prod-b' }, { default: () => '工序 B' }),
      ],
    },
  ),
]

function mountMenu(props: Record<string, unknown> = {}, slot: () => unknown[] = children) {
  return mount(BzMenu, { props, slots: { default: slot }, attachTo: mountHost() })
}

/** 本层条目（排除嵌套面板里的子项），顺序即 DOM 顺序 */
function levelItems(w: VueWrapper) {
  return w.findAll(':scope > li > [role="menuitem"]')
}

function panelItems(w: VueWrapper, panelIndex = 0) {
  const panel = w.findAll('ul.bz-submenu__panel')[panelIndex]
  expect(panel).toBeDefined()
  return panel.findAll(':scope > li > [role="menuitem"]')
}

function activeTag() {
  return document.activeElement as HTMLElement | null
}

describe('resolveBzMenuKeyAction · 键盘映射纯函数', () => {
  it('横向 menubar：左右走同级，上下进子菜单', () => {
    expect(resolveBzMenuKeyAction({ axis: 'horizontal', key: 'ArrowRight', hasPopup: false })).toBe('next')
    expect(resolveBzMenuKeyAction({ axis: 'horizontal', key: 'ArrowLeft', hasPopup: false })).toBe('prev')
    expect(resolveBzMenuKeyAction({ axis: 'horizontal', key: 'ArrowDown', hasPopup: true })).toBe('open')
    expect(resolveBzMenuKeyAction({ axis: 'horizontal', key: 'ArrowUp', hasPopup: true })).toBe('open')
    expect(resolveBzMenuKeyAction({ axis: 'horizontal', key: 'ArrowDown', hasPopup: false })).toBe('none')
  })

  it('纵向 menu：上下走同级，右进子菜单，左关闭本层', () => {
    expect(resolveBzMenuKeyAction({ axis: 'vertical', key: 'ArrowDown', hasPopup: false })).toBe('next')
    expect(resolveBzMenuKeyAction({ axis: 'vertical', key: 'ArrowUp', hasPopup: false })).toBe('prev')
    expect(resolveBzMenuKeyAction({ axis: 'vertical', key: 'ArrowRight', hasPopup: true })).toBe('open')
    expect(resolveBzMenuKeyAction({ axis: 'vertical', key: 'ArrowLeft', hasPopup: false })).toBe('close')
  })

  it('子菜单已展开时，纵向再点右箭头是关闭而非重复打开', () => {
    expect(resolveBzMenuKeyAction({ axis: 'vertical', key: 'ArrowRight', hasPopup: true, popupOpen: true })).toBe('closeChildren')
    expect(resolveBzMenuKeyAction({ axis: 'vertical', key: 'ArrowLeft', hasPopup: true, popupOpen: true })).toBe('close')
  })

  it('Home / End / Enter / Space / Escape / Tab', () => {
    expect(resolveBzMenuKeyAction({ axis: 'vertical', key: 'Home' })).toBe('first')
    expect(resolveBzMenuKeyAction({ axis: 'horizontal', key: 'End' })).toBe('last')
    expect(resolveBzMenuKeyAction({ axis: 'vertical', key: 'Enter' })).toBe('activate')
    expect(resolveBzMenuKeyAction({ axis: 'vertical', key: ' ' })).toBe('activate')
    expect(resolveBzMenuKeyAction({ axis: 'vertical', key: 'Escape' })).toBe('close')
    // Tab 属于「离开菜单」，必须交还浏览器，不能被菜单吞掉
    expect(resolveBzMenuKeyAction({ axis: 'vertical', key: 'Tab' })).toBe('none')
    expect(resolveBzMenuKeyAction({ axis: 'vertical', key: 'PageDown' })).toBe('none')
  })
})

describe('BzMenu · 结构与角色', () => {
  it('横向是 menubar，纵向是 menu，并声明 aria-orientation', () => {
    const bar = mountMenu({ mode: 'horizontal' })
    expect(bar.attributes('role')).toBe('menubar')
    expect(bar.attributes('aria-orientation')).toBe('horizontal')
    expect(bar.classes()).toContain('bz-menu--horizontal')
    const list = mountMenu({ mode: 'vertical' })
    expect(list.attributes('role')).toBe('menu')
    expect(list.attributes('aria-orientation')).toBe('vertical')
    expect(list.classes()).toContain('bz-menu--vertical')
  })

  it('li 只做列表壳（role=none），可聚焦的是 __body 且角色为 menuitem', () => {
    const w = mountMenu()
    const shell = w.findAll(':scope > li')[0]
    expect(shell.attributes('role')).toBe('none')
    const body = levelItems(w)[0]
    expect(body.element.tagName).toBe('BUTTON')
    expect(body.attributes('type')).toBe('button')
    expect(body.classes()).toContain('bz-menu-item__body')
  })

  it('子菜单触发器 aria-haspopup=true，面板 role=menu 且 aria-labelledby 指回触发器', () => {
    const w = mountMenu()
    const trigger = levelItems(w)[2]
    expect(trigger.attributes('aria-haspopup')).toBe('true')
    expect(trigger.attributes('aria-expanded')).toBe('false')
    const panel = w.findAll('ul.bz-submenu__panel')[0]
    expect(panel.attributes('role')).toBe('menu')
    expect(panel.attributes('aria-labelledby')).toBe(trigger.attributes('id'))
    expect(trigger.attributes('aria-controls')).toBe(panel.attributes('id'))
  })

  it('同一层只保留一个 tabindex=0（roving tabindex），禁用项恒为 -1', async () => {
    const w = mountMenu()
    // 条目在 onMounted 里向所属层注册，首个 Tab 停靠点要等这一帧之后才落在 DOM 上
    await w.vm.$nextTick()
    const items = levelItems(w)
    const roving = items.filter((el) => el.attributes('tabindex') === '0')
    expect(roving).toHaveLength(1)
    expect(roving[0].text()).toContain('首页')
    expect(items[1].attributes('tabindex')).toBe('-1')
    expect(items[2].attributes('tabindex')).toBe('-1')
  })
})

describe('BzMenu · 受控高亮与选中（EP default-active / @select 实测语义）', () => {
  it('activeIndex 命中项加 --active，并用 aria-current 表达「不只靠颜色」', () => {
    const w = mountMenu({ activeIndex: 'home' })
    const home = levelItems(w)[0]
    expect(home.element.parentElement?.classList.contains('bz-menu-item--active')).toBe(true)
    expect(home.attributes('aria-current')).toBe('true')
  })

  it('带 href 的项渲染真实 a 标签，aria-current 为 page', () => {
    const w = mountMenu(
      { activeIndex: 'ext' },
      () => [h(BzMenuItem, { index: 'ext', href: 'https://example.com', target: '_blank' }, { default: () => '外部' })],
    )
    const a = w.find('a.bz-menu-item__body')
    expect(a.exists()).toBe(true)
    expect(a.attributes('href')).toBe('https://example.com')
    expect(a.attributes('target')).toBe('_blank')
    expect(a.attributes('rel')).toBe('noopener')
    expect(a.attributes('aria-current')).toBe('page')
  })

  it('点击条目上报 select(index, keyPath)，组件自身不改写高亮', async () => {
    const w = mountMenu()
    await levelItems(w)[0].trigger('click')
    expect(w.emitted('select')).toEqual([['home', ['home']]])
    expect(levelItems(w)[0].element.parentElement?.classList.contains('bz-menu-item--active')).toBe(false)
  })

  it('子菜单内点击的 keyPath 含祖先 index（对齐 TopNav handleSelect(key, keyPath)）', async () => {
    const w = mountMenu()
    await panelItems(w)[0].trigger('click')
    expect(w.emitted('select')).toEqual([['prod-a', ['prod', 'prod-a']]])
  })

  it('点击子菜单标题只开合，不上报 select', async () => {
    const w = mountMenu()
    await levelItems(w)[2].trigger('click')
    expect(w.emitted('select')).toBeUndefined()
    expect(levelItems(w)[2].attributes('aria-expanded')).toBe('true')
  })

  it('Layer 1 不引用 vue-router（导航能力留在业务侧）', () => {
    const files = [
      'src/components/Bz/BzMenu/BzMenu.vue',
      'src/components/Bz/BzMenu/BzMenu.types.ts',
      'src/components/Bz/BzMenuItem/BzMenuItem.vue',
      'src/components/Bz/BzSubMenu/BzSubMenu.vue',
      'src/components/Bz/_internal/menuContext.ts',
      'src/components/Bz/_internal/menuKeyboard.ts',
    ]
    for (const f of files) {
      const src = readFileSync(resolve(__dirname, '..', '..', f), 'utf8')
      expect(src.includes('vue-router'), `${f} 不应依赖 vue-router`).toBe(false)
    }
  })
})

describe('BzMenu · 纵向键盘逐键路径', () => {
  it('ArrowDown 跳过禁用项到子菜单触发器，末尾回环到首项', async () => {
    const w = mountMenu()
    const [home, order, trigger] = levelItems(w)
    home.element.focus()
    await home.trigger('keydown', { key: 'ArrowDown' })
    expect(activeTag()).toBe(trigger.element)
    expect(order.element.getAttribute('tabindex')).toBe('-1')
    await trigger.trigger('keydown', { key: 'ArrowDown' })
    expect(activeTag()).toBe(home.element)
  })

  it('ArrowUp 从首项回环到末项', async () => {
    const w = mountMenu()
    const [home, , trigger] = levelItems(w)
    home.element.focus()
    await home.trigger('keydown', { key: 'ArrowUp' })
    expect(activeTag()).toBe(trigger.element)
  })

  it('Home / End 直达首末可用项', async () => {
    const w = mountMenu()
    const [home, , trigger] = levelItems(w)
    home.element.focus()
    await home.trigger('keydown', { key: 'End' })
    expect(activeTag()).toBe(trigger.element)
    await trigger.trigger('keydown', { key: 'Home' })
    expect(activeTag()).toBe(home.element)
  })

  it('ArrowRight 打开子菜单并把焦点送进首个子项', async () => {
    const w = mountMenu()
    const trigger = levelItems(w)[2]
    trigger.element.focus()
    await trigger.trigger('keydown', { key: 'ArrowRight' })
    expect(trigger.attributes('aria-expanded')).toBe('true')
    expect(w.find('.bz-submenu--open').exists()).toBe(true)
    expect(activeTag()).toBe(panelItems(w)[0].element)
  })

  it('子项 ArrowLeft 关闭本层并把焦点还给触发器', async () => {
    const w = mountMenu()
    const trigger = levelItems(w)[2]
    await trigger.trigger('keydown', { key: 'ArrowRight' })
    const first = panelItems(w)[0]
    expect(activeTag()).toBe(first.element)
    await first.trigger('keydown', { key: 'ArrowLeft' })
    expect(levelItems(w)[2].attributes('aria-expanded')).toBe('false')
    expect(activeTag()).toBe(levelItems(w)[2].element)
  })

  it('子菜单内 ArrowDown / ArrowUp 只在子项之间循环', async () => {
    const w = mountMenu()
    await levelItems(w)[2].trigger('keydown', { key: 'ArrowRight' })
    const [a, b] = panelItems(w)
    expect(activeTag()).toBe(a.element)
    await a.trigger('keydown', { key: 'ArrowDown' })
    expect(activeTag()).toBe(b.element)
    await b.trigger('keydown', { key: 'ArrowDown' })
    expect(activeTag()).toBe(a.element)
    await a.trigger('keydown', { key: 'ArrowUp' })
    expect(activeTag()).toBe(b.element)
  })

  it('Enter 与 Space 都激活当前条目，且 Space 被 preventDefault（不滚页面）', async () => {
    const w = mountMenu()
    const home = levelItems(w)[0]
    home.element.focus()
    await home.trigger('keydown', { key: 'Enter' })
    expect(w.emitted('select')).toEqual([['home', ['home']]])
    const space = new KeyboardEvent('keydown', { key: ' ', bubbles: true, cancelable: true })
    home.element.dispatchEvent(space)
    await w.vm.$nextTick()
    expect(w.emitted('select')).toHaveLength(2)
    // Space 若不 preventDefault，浏览器会滚动页面，键盘用户一点就丢位置
    expect(space.defaultPrevented).toBe(true)
  })

  it('禁用项：Enter / 点击都不激活，也不上报 select', async () => {
    const w = mountMenu()
    const order = levelItems(w)[1]
    expect(order.attributes('aria-disabled')).toBe('true')
    order.element.focus()
    await order.trigger('keydown', { key: 'Enter' })
    await order.trigger('click')
    expect(w.emitted('select')).toBeUndefined()
  })

  it('焦点落在禁用项上时，方向键仍从它出发跳到下一个可用项', async () => {
    const w = mountMenu()
    const [, order, trigger] = levelItems(w)
    order.element.focus()
    await order.trigger('keydown', { key: 'ArrowDown' })
    expect(activeTag()).toBe(trigger.element)
    await trigger.trigger('keydown', { key: 'ArrowUp' })
    expect(activeTag()).toBe(levelItems(w)[0].element)
  })
})

describe('BzMenu · 横向 menubar 键盘路径', () => {
  it('ArrowRight / ArrowLeft 走同级，ArrowDown 打开弹层并聚焦首项', async () => {
    const w = mountMenu({ mode: 'horizontal' })
    const [home, , trigger] = levelItems(w)
    home.element.focus()
    await home.trigger('keydown', { key: 'ArrowRight' })
    expect(activeTag()).toBe(trigger.element)
    await trigger.trigger('keydown', { key: 'ArrowDown' })
    expect(trigger.attributes('aria-expanded')).toBe('true')
    expect(w.find('.bz-submenu__wrap--popup').exists()).toBe(true)
    expect(activeTag()).toBe(panelItems(w)[0].element)
  })

  it('弹层内 Escape 关闭弹层并把焦点还给触发器', async () => {
    const w = mountMenu({ mode: 'horizontal' })
    await levelItems(w)[2].trigger('keydown', { key: 'ArrowDown' })
    const first = panelItems(w)[0]
    await first.trigger('keydown', { key: 'Escape' })
    expect(w.find('.bz-submenu__wrap--popup').exists()).toBe(false)
    expect(activeTag()).toBe(levelItems(w)[2].element)
  })

  it('横向 menubar 的 ArrowLeft 走同级，并关掉离开的弹层（不留悬空浮层）', async () => {
    const w = mountMenu({ mode: 'horizontal' })
    const [home, , trigger] = levelItems(w)
    await trigger.trigger('keydown', { key: 'ArrowDown' })
    expect(trigger.attributes('aria-expanded')).toBe('true')
    await trigger.trigger('keydown', { key: 'ArrowLeft' })
    expect(activeTag()).toBe(home.element)
    expect(trigger.attributes('aria-expanded')).toBe('false')
    expect(w.find('.bz-submenu__wrap--popup').exists()).toBe(false)
  })
})

describe('BzMenu · 折叠模式与弹层（Sidebar isCollapse）', () => {
  it('collapse 时纵向菜单加 --collapse 并强制子菜单走弹层', async () => {
    const w = mountMenu({ mode: 'vertical', collapse: true })
    expect(w.classes()).toContain('bz-menu--collapse')
    await levelItems(w)[2].trigger('click')
    expect(w.find('.bz-submenu__wrap--popup').exists()).toBe(true)
    expect(w.find('.bz-submenu__wrap--inline').exists()).toBe(false)
  })

  it('collapse 时标题不删除而是视觉隐藏，无障碍名称仍可读', () => {
    const w = mountMenu({ mode: 'vertical', collapse: true })
    const home = levelItems(w)[0]
    expect(home.element.parentElement?.classList.contains('bz-menu-item--collapse')).toBe(true)
    expect(home.text()).toContain('首页')
    const trigger = levelItems(w)[2]
    expect(trigger.element.parentElement?.classList.contains('bz-submenu--collapse')).toBe(true)
    expect(trigger.text()).toContain('生产')
  })

  it('collapse 下纯图标条目缺少可访问名称时抛 DEV 诊断', () => {
    resetBzDiagnosticLog()
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    mountMenu({ mode: 'vertical', collapse: true }, () => [
      h(BzMenuItem, { index: 'only-icon' }, { icon: () => h('i', { class: 'fake-icon' }) }),
    ])
    expect(spy).toHaveBeenCalled()
    expect(spy.mock.calls.some((args) => String(args[0]).includes('menu-collapsed-item-unlabeled'))).toBe(true)
    spy.mockRestore()
  })

  it('弹层模式下悬停打开、移出关闭；内联模式悬停不自动开合', async () => {
    const w = mountMenu({ mode: 'horizontal' })
    const root = w.findAll(':scope > li')[2]
    await root.trigger('pointerenter')
    expect(w.find('.bz-submenu__wrap--popup').exists()).toBe(true)
    await root.trigger('pointerleave')
    expect(w.find('.bz-submenu__wrap--popup').exists()).toBe(false)

    const inline = mountMenu({ mode: 'vertical' })
    await inline.findAll(':scope > li')[2].trigger('pointerenter')
    expect(inline.find('.bz-submenu--open').exists()).toBe(false)
  })

  it('弹层模式下打开新子菜单会自动关掉旧的（悬停导航不留双浮层）', async () => {
    const w = mountMenu({ mode: 'horizontal' }, () => [
      h(BzSubMenu, { index: 'g1', title: '组一' }, { default: () => h(BzMenuItem, { index: 'g1a' }, { default: () => 'A' }) }),
      h(BzSubMenu, { index: 'g2', title: '组二' }, { default: () => h(BzMenuItem, { index: 'g2a' }, { default: () => 'B' }) }),
    ])
    await levelItems(w)[0].trigger('click')
    expect(w.findAll('.bz-submenu__wrap--popup')).toHaveLength(1)
    await levelItems(w)[1].trigger('click')
    expect(w.findAll('.bz-submenu__wrap--popup')).toHaveLength(1)
    expect(levelItems(w)[0].attributes('aria-expanded')).toBe('false')
    expect(levelItems(w)[1].attributes('aria-expanded')).toBe('true')
  })
})

describe('BzMenu · unique-opened（Sidebar 实测 unique-opened="true"）', () => {
  const twoGroups = () => [
    h(BzSubMenu, { index: 'g1', title: '组一' }, { default: () => h(BzMenuItem, { index: 'g1a' }, { default: () => 'A' }) }),
    h(BzSubMenu, { index: 'g2', title: '组二' }, { default: () => h(BzMenuItem, { index: 'g2a' }, { default: () => 'B' }) }),
  ]

  it('开启后展开第二个会收起第一个', async () => {
    const w = mountMenu({ uniqueOpened: true }, twoGroups)
    await levelItems(w)[0].trigger('click')
    await levelItems(w)[1].trigger('click')
    const flags = levelItems(w).map((el) => el.attributes('aria-expanded'))
    expect(flags).toEqual(['false', 'true'])
  })

  it('未开启时允许多个同时展开', async () => {
    const w = mountMenu({}, twoGroups)
    await levelItems(w)[0].trigger('click')
    await levelItems(w)[1].trigger('click')
    const flags = levelItems(w).map((el) => el.attributes('aria-expanded'))
    expect(flags).toEqual(['true', 'true'])
  })

  it('切到折叠模式时收起全部内联展开态，不留悬空面板', async () => {
    const w = mountMenu({}, twoGroups)
    await levelItems(w)[0].trigger('click')
    expect(w.findAll('.bz-submenu__wrap--inline')).toHaveLength(2)
    await w.setProps({ collapse: true })
    expect(w.findAll('.bz-submenu__wrap--popup')).toHaveLength(0)
    expect(levelItems(w)[0].attributes('aria-expanded')).toBe('false')
  })
})

describe('BzMenu · 属性透传与运行时诊断', () => {
  it('class 与 aria-label 透传到菜单根（业务可自带导航语义）', () => {
    const w = mountMenu(
      { class: 'side', 'aria-label': '主导航' },
      () => [h(BzMenuItem, { index: 'a' }, { default: () => 'A' })],
    )
    expect(w.classes()).toContain('bz-menu')
    expect(w.classes()).toContain('side')
    expect(w.attributes('aria-label')).toBe('主导航')
  })

  it('无密度容器时按 BZ 约定报「密度未初始化」，不静默塌陷', () => {
    resetBzDiagnosticLog()
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    mount(BzMenu, { props: { activeIndex: 'a' }, slots: { default: () => h(BzMenuItem, { index: 'a' }, { default: () => 'A' }) } })
    expect(spy).toHaveBeenCalled()
    spy.mockRestore()
  })
})
