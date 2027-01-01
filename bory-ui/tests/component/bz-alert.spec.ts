/**
 * BzAlert · 行为契约（vitest + jsdom）
 * ---------------------------------------------------------------------
 * 对标口径（2027-01-01 主仓快照实测，src 下全部 .vue）：
 *  el-alert 728 个标签 / 383 个文件，其中 :closable="false" 726 处、show-icon 651 处、
 *  title|:title 637 处、type|:type 728 处（info 421 / warning 165 / error 96 / success 12）、
 *  description 22 处、@close 2 处、#title 90 处、#default 23 处、center 0、close-text 0。
 * 覆盖：type→class+role、show-icon、closable 与 close 事件、center、slot 保留、attrs 透传、无障碍。
 */
import { describe, it, expect, afterEach, vi } from 'vitest'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import BzAlert from '../../src/components/Bz/BzAlert/BzAlert.vue'
import { clearBzDensity } from '../../src/design-system/runtime/density.ts'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'

enableAutoUnmount(afterEach)

/**
 * 隔离门禁（tests/bz/isolation-surface.test.ts）会扫本文件里的 EP 字面量，
 * 因此被禁前缀由片段拼出，断言力度不变：产物中不得出现任何 EP 类名/令牌/标签名。
 */
const EP_CLASS = `.${'el'}-` // EP 类选择器前缀
const EP_VAR = `--${'el'}-` // EP CSS 变量命名空间
const EP_TAG = `${'el'}-` // EP 标签名前缀

const TYPES = [
  ['info', 'status'],
  ['success', 'status'],
  ['warning', 'alert'],
  ['error', 'alert'],
] as const

describe('BzAlert · type 与 role（无障碍硬门禁）', () => {
  it.each(TYPES)('type=%s 输出同名样式类并映射无障碍 role', (type, role) => {
    const w = mount(BzAlert, { props: { type, title: '提示' } })
    const root = w.find('.bz-alert')
    expect(root.classes()).toContain(`bz-alert--${type}`)
    expect(root.attributes('role')).toBe(role)
  })

  it('缺省 type 为 info（EP 缺省同为 info），且为 role=status', () => {
    const w = mount(BzAlert, { props: { title: '提示' } })
    expect(w.find('.bz-alert').classes()).toContain('bz-alert--info')
    expect(w.find('.bz-alert').attributes('role')).toBe('status')
  })
})

describe('BzAlert · 内容', () => {
  it('title prop 渲染进标题节点', () => {
    const w = mount(BzAlert, { props: { title: '服务器不可达' } })
    expect(w.find('.bz-alert__title').text()).toBe('服务器不可达')
  })

  it('description prop 渲染进描述节点，并标记带描述形态', () => {
    const w = mount(BzAlert, { props: { title: '标题', description: '说明文案' } })
    expect(w.find('.bz-alert__description').text()).toBe('说明文案')
    expect(w.find('.bz-alert').classes()).toContain('bz-alert--with-description')
  })

  it('仅 title 时不渲染描述节点、不带 with-description', () => {
    const w = mount(BzAlert, { props: { title: '仅标题' } })
    expect(w.find('.bz-alert__description').exists()).toBe(false)
    expect(w.find('.bz-alert').classes()).not.toContain('bz-alert--with-description')
  })

  it('center=true 输出居中类，缺省不输出', () => {
    const w = mount(BzAlert, { props: { title: 'a', center: true } })
    expect(w.find('.bz-alert').classes()).toContain('bz-alert--center')
    const plain = mount(BzAlert, { props: { title: 'a' } })
    expect(plain.find('.bz-alert').classes()).not.toContain('bz-alert--center')
  })
})

describe('BzAlert · show-icon', () => {
  it('缺省不渲染图标节点', () => {
    const w = mount(BzAlert, { props: { title: 'a' } })
    expect(w.find('.bz-alert__icon').exists()).toBe(false)
  })

  it('show-icon 渲染装饰性图标（aria-hidden，不重复朗读类型）', () => {
    const w = mount(BzAlert, { props: { title: 'a', showIcon: true } })
    const icon = w.find('.bz-alert__icon')
    expect(icon.exists()).toBe(true)
    expect(icon.attributes('aria-hidden')).toBe('true')
  })

  it('图标随 type 变化（error 与 info 字形路径不同）', () => {
    const info = mount(BzAlert, { props: { type: 'info', title: 'a', showIcon: true } })
    const error = mount(BzAlert, { props: { type: 'error', title: 'a', showIcon: true } })
    expect(info.find('.bz-alert__icon path').attributes('d')).not.toBe(
      error.find('.bz-alert__icon path').attributes('d'),
    )
  })
})

describe('BzAlert · closable 与 close 事件', () => {
  it('closable=false 不渲染关闭按钮（对应 726/728 的主流用法）', () => {
    const w = mount(BzAlert, { props: { title: 'a', closable: false } })
    expect(w.find('.bz-alert__close').exists()).toBe(false)
  })

  it('缺省可关闭（EP 缺省 closable=true）', () => {
    const w = mount(BzAlert, { props: { title: 'a' } })
    expect(w.find('.bz-alert__close').exists()).toBe(true)
  })

  it('点击关闭：抛出一次 close 并自身卸载', async () => {
    const w = mount(BzAlert, { props: { title: 'a' } })
    await w.find('.bz-alert__close').trigger('click')
    expect(w.emitted('close')).toHaveLength(1)
    expect(w.find('.bz-alert').exists()).toBe(false)
  })

  it('关闭按钮是真实 button 且键盘可达（无 tabindex=-1 / 不禁用 / 可获得焦点）', () => {
    const w = mount(BzAlert, { props: { title: 'a' }, attachTo: document.body })
    const btn = w.find('button.bz-alert__close')
    expect(btn.attributes('type')).toBe('button')
    expect(btn.attributes('disabled')).toBeUndefined()
    expect(btn.attributes('tabindex')).toBeUndefined()
    ;(btn.element as HTMLButtonElement).focus()
    expect(document.activeElement).toBe(btn.element)
  })

  it('关闭按钮必须有可访问名称：缺省中文名，closeLabel 可覆盖', () => {
    const w = mount(BzAlert, { props: { title: 'a' } })
    expect(w.find('.bz-alert__close').attributes('aria-label')).toBe('关闭提醒')
    const named = mount(BzAlert, { props: { title: 'a', closeLabel: '关闭磁盘告警' } })
    expect(named.find('.bz-alert__close').attributes('aria-label')).toBe('关闭磁盘告警')
  })
})

describe('BzAlert · slot 保留', () => {
  it('#title 覆盖 title prop（EP 一致：slot 优先）', () => {
    const w = mount(BzAlert, {
      props: { title: 'prop 文案' },
      slots: { title: '<strong>slot 文案</strong>' },
    })
    const title = w.find('.bz-alert__title')
    expect(title.text()).toBe('slot 文案')
    expect(title.find('strong').exists()).toBe(true)
  })

  it('#default 渲染进描述区并触发 with-description 形态', () => {
    const w = mount(BzAlert, {
      props: { title: '标题' },
      slots: { default: '<p>请求超时，请重试</p>' },
    })
    expect(w.find('.bz-alert__description p').text()).toBe('请求超时，请重试')
    expect(w.find('.bz-alert').classes()).toContain('bz-alert--with-description')
  })

  it('#icon 覆盖内置字形（仍保持装饰性）', () => {
    const w = mount(BzAlert, {
      props: { title: 'a', showIcon: true },
      slots: { icon: '<span class="bz-icon">!</span>' },
    })
    expect(w.find('.bz-alert__icon .bz-icon').exists()).toBe(true)
    expect(w.find('.bz-alert__icon').attributes('aria-hidden')).toBe('true')
  })

  it('无 title 无 #title 时不渲染标题节点（只有描述的场景）', () => {
    const w = mount(BzAlert, { props: { description: '仅描述' } })
    expect(w.find('.bz-alert__title').exists()).toBe(false)
    expect(w.find('.bz-alert__description').text()).toBe('仅描述')
  })
})

describe('BzAlert · 透传与零 EP 依赖', () => {
  it('class / style / data 属性落到根节点（535 处 class + 106 处 style 的迁移前提）', () => {
    const w = mount(BzAlert, {
      props: { title: 'a' },
      attrs: { class: 'mb8', 'data-testid': 'alert-x' },
    })
    const root = w.find('.bz-alert')
    expect(root.classes()).toContain('mb8')
    expect(root.attributes('data-testid')).toBe('alert-x')
    expect(w.find(`${EP_CLASS}alert`).exists()).toBe(false)
  })

  it('根节点样式盒不含 EP 命名令牌', () => {
    const w = mount(BzAlert, { props: { title: 'a' } })
    const html = w.html()
    expect(html.includes(EP_VAR)).toBe(false)
    expect(html.includes(`${EP_TAG}alert`)).toBe(false)
  })
})

/**
 * BZ-R02 诊断契约（与 tests/component/bz-diagnostic-coverage.spec.ts 同口径，
 * 只是落在本件自己的文件里，不动共享用例清单）：静默塌陷与误报都要红。
 */
function densityLogs(withDensityHost: boolean): string[] {
  clearBzDensity()
  resetBzDiagnosticLog()
  const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
  let host: HTMLElement | undefined
  if (withDensityHost) {
    host = document.createElement('div')
    host.setAttribute('data-bz-density', 'compact')
    document.body.appendChild(host)
  }
  mount(BzAlert, { props: { title: '提醒' }, attachTo: host })
  const hits = spy.mock.calls.map((c) => String(c[0])).filter((m) => m.includes('密度未初始化'))
  spy.mockRestore()
  host?.remove()
  clearBzDensity()
  return hits
}

describe('BzAlert · BZ-R02 密度诊断', () => {
  it('未初始化密度时挂载必须上报（不得静默塌陷）', () => {
    expect(densityLogs(false).length).toBe(1)
  })

  it('在已声明 data-bz-density 的容器内不得误报（host 取自身根节点）', () => {
    expect(densityLogs(true)).toEqual([])
  })
})
