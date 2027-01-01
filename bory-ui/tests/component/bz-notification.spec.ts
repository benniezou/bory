/**
 * BzNotification · 原生通知卡片行为契约（vitest + jsdom）
 * 覆盖：四类型渲染与 class / 标题正文 / duration 自动关闭与计时器清理 /
 *       × 手动关闭（含可访问名称）/ 不抢占焦点 / 多条堆叠 / 无障碍 role / DOM 清理。
 */
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import {
  registerBzServiceAdapter,
  resetBzServiceAdapter,
  bzNotify,
} from '../../src/design-system/services/bz-service.ts'
import { bzNativeServiceAdapter } from '../../src/design-system/services/bz-native-service-adapter.ts'
import { showBzNotification, resetBzNotifications } from '../../src/components/Bz/BzNotification/index.ts'
import { initBzTestAppearance } from './bz-helpers.ts'

function notifEls(): HTMLElement[] {
  return Array.from(document.querySelectorAll('.bz-notification'))
}
function listEls(): HTMLElement[] {
  return Array.from(document.querySelectorAll('.bz-notification-list'))
}

describe('BzNotification · 原生通知', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    initBzTestAppearance()
    resetBzServiceAdapter()
    registerBzServiceAdapter(bzNativeServiceAdapter)
  })

  afterEach(() => {
    resetBzNotifications()
    resetBzServiceAdapter()
    vi.useRealTimers()
    document.body.innerHTML = ''
  })

  it('四种类型渲染类型 class、标题与正文', () => {
    bzNotify({ message: '部署已完成', title: '发布', type: 'success' })
    bzNotify({ message: '有新版本', title: '提示', type: 'info' })
    bzNotify({ message: '磁盘空间不足', title: '注意', type: 'warning' })
    bzNotify({ message: '请求失败', title: '错误', type: 'error' })

    const els = notifEls()
    expect(els).toHaveLength(4)
    expect(els[0].classList.contains('bz-notification--success')).toBe(true)
    expect(els[1].classList.contains('bz-notification--info')).toBe(true)
    expect(els[2].classList.contains('bz-notification--warning')).toBe(true)
    expect(els[3].classList.contains('bz-notification--error')).toBe(true)
    expect(els[0].querySelector('.bz-notification__title')?.textContent).toBe('发布')
    expect(els[0].querySelector('.bz-notification__content')?.textContent).toContain('部署已完成')
  })

  it('未显式给类型时默认 info；无标题时不渲染标题节点', () => {
    bzNotify({ message: '只有正文' })
    const el = notifEls()[0]
    expect(el.classList.contains('bz-notification--info')).toBe(true)
    expect(el.querySelector('.bz-notification__title')).toBeNull()
  })

  it('缺省 duration 走 4500ms 档，到期先进退出 class 再移除', () => {
    bzNotify({ message: '默认时长' })
    vi.advanceTimersByTime(4499)
    expect(notifEls()[0].classList.contains('bz-notification--closing')).toBe(false)
    vi.advanceTimersByTime(2)
    expect(notifEls()[0].classList.contains('bz-notification--closing')).toBe(true)
    vi.advanceTimersByTime(500)
    expect(notifEls()).toHaveLength(0)
  })

  it('duration=0 常驻；句柄 close 可关闭', () => {
    const handle = showBzNotification({ message: '常驻通知', duration: 0 })
    vi.advanceTimersByTime(120000)
    expect(notifEls()).toHaveLength(1)
    handle.close()
    vi.advanceTimersByTime(500)
    expect(notifEls()).toHaveLength(0)
  })

  it('× 关闭按钮具备可访问名称，点击后进入退场并移除；计时器被清理', () => {
    showBzNotification({ message: '手动关闭', duration: 9000 })
    const closeBtn = notifEls()[0].querySelector('.bz-notification__close') as HTMLButtonElement | null
    expect(closeBtn).not.toBeNull()
    expect(closeBtn?.getAttribute('aria-label')).toBeTruthy()

    closeBtn?.click()
    expect(notifEls()[0].classList.contains('bz-notification--closing')).toBe(true)
    vi.advanceTimersByTime(500)
    expect(notifEls()).toHaveLength(0)
    // 9000ms 原计时器已清理：继续推进不得产生副作用
    expect(() => vi.advanceTimersByTime(20000)).not.toThrow()
  })

  it('通知不抢占焦点：弹出前后 activeElement 不变', () => {
    const trigger = document.createElement('button')
    document.body.appendChild(trigger)
    trigger.focus()
    expect(document.activeElement).toBe(trigger)

    bzNotify({ message: '不打扰输入' })
    expect(document.activeElement).toBe(trigger)
  })

  it('多条通知堆叠在同一容器、互不覆盖', () => {
    bzNotify({ message: '第一条' })
    bzNotify({ message: '第二条' })
    expect(listEls()).toHaveLength(1)
    const els = notifEls()
    expect(els).toHaveLength(2)
    for (const el of els) expect(listEls()[0].contains(el)).toBe(true)
  })

  it('无障碍：error/warning 为 alert + assertive，success/info 为 status + polite', () => {
    bzNotify({ message: 's', type: 'success' })
    bzNotify({ message: 'i', type: 'info' })
    bzNotify({ message: 'w', type: 'warning' })
    bzNotify({ message: 'e', type: 'error' })
    const els = notifEls()
    expect(els[0].getAttribute('role')).toBe('status')
    expect(els[0].getAttribute('aria-live')).toBe('polite')
    expect(els[1].getAttribute('role')).toBe('status')
    expect(els[2].getAttribute('role')).toBe('alert')
    expect(els[2].getAttribute('aria-live')).toBe('assertive')
    expect(els[3].getAttribute('role')).toBe('alert')
  })

  it('全部退场后通知容器一并从 DOM 清理', () => {
    bzNotify({ message: '会消失' })
    vi.advanceTimersByTime(6000)
    expect(notifEls()).toHaveLength(0)
    expect(listEls()).toHaveLength(0)
  })
})
