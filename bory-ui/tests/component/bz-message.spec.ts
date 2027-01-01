/**
 * BzMessage · 原生轻提示行为契约（vitest + jsdom）
 * 覆盖：四类型渲染与 class / 字符串简写 / duration 自动关闭与计时器清理 /
 *       手动关闭 / 多条堆叠不重叠 / 无障碍 role 与 aria-live / DOM 容器清理 / 门面隔离。
 * 约定：每例独立注册 bzNativeServiceAdapter，afterEach 复位门面与组件栈。
 */
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import {
  registerBzServiceAdapter,
  resetBzServiceAdapter,
  bzMessage,
} from '../../src/design-system/services/bz-service.ts'
import { bzNativeServiceAdapter } from '../../src/design-system/services/bz-native-service-adapter.ts'
import {
  showBzMessage,
  resetBzMessages,
} from '../../src/components/Bz/BzMessage/index.ts'
import { initBzTestAppearance } from './bz-helpers.ts'

function messageEls(): HTMLElement[] {
  return Array.from(document.querySelectorAll('.bz-message'))
}
function listEls(): HTMLElement[] {
  return Array.from(document.querySelectorAll('.bz-message-list'))
}

describe('BzMessage · 原生轻提示', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    initBzTestAppearance()
    resetBzServiceAdapter()
    registerBzServiceAdapter(bzNativeServiceAdapter)
  })

  afterEach(() => {
    resetBzMessages()
    resetBzServiceAdapter()
    vi.useRealTimers()
    document.body.innerHTML = ''
  })

  it('四种类型各自渲染类型 class 与文案', () => {
    bzMessage({ message: '操作成功', type: 'success' })
    bzMessage({ message: '提示信息', type: 'info' })
    bzMessage({ message: '请注意', type: 'warning' })
    bzMessage({ message: '操作失败', type: 'error' })

    const els = messageEls()
    expect(els).toHaveLength(4)
    expect(els[0].classList.contains('bz-message--success')).toBe(true)
    expect(els[1].classList.contains('bz-message--info')).toBe(true)
    expect(els[2].classList.contains('bz-message--warning')).toBe(true)
    expect(els[3].classList.contains('bz-message--error')).toBe(true)
    expect(els[0].textContent).toContain('操作成功')
    expect(els[3].textContent).toContain('操作失败')
  })

  it('未显式给类型时默认 info', () => {
    bzMessage({ message: '默认类型' })
    expect(messageEls()[0].classList.contains('bz-message--info')).toBe(true)
  })

  it('字符串简写等价于 info 类型消息', () => {
    bzMessage('字符串简写')
    const els = messageEls()
    expect(els).toHaveLength(1)
    expect(els[0].classList.contains('bz-message--info')).toBe(true)
    expect(els[0].textContent).toContain('字符串简写')
  })

  it('duration 到期先加退出 class，落定后从 DOM 移除', () => {
    bzMessage({ message: '临时提示', duration: 1000 })
    expect(messageEls()).toHaveLength(1)

    vi.advanceTimersByTime(999)
    const open = messageEls()[0]
    expect(open).toBeDefined()
    expect(open.classList.contains('bz-message--closing')).toBe(false)

    vi.advanceTimersByTime(1)
    expect(messageEls()[0].classList.contains('bz-message--closing')).toBe(true)

    vi.advanceTimersByTime(500)
    expect(messageEls()).toHaveLength(0)
  })

  it('duration=0 表示常驻，不自动关闭', () => {
    bzMessage({ message: '常驻提示', duration: 0 })
    vi.advanceTimersByTime(120000)
    expect(messageEls()).toHaveLength(1)
    expect(messageEls()[0].classList.contains('bz-message--closing')).toBe(false)
  })

  it('缺省 duration 走 3000ms 档', () => {
    bzMessage({ message: '缺省时长' })
    vi.advanceTimersByTime(2999)
    expect(messageEls()[0].classList.contains('bz-message--closing')).toBe(false)
    vi.advanceTimersByTime(2)
    expect(messageEls()[0].classList.contains('bz-message--closing')).toBe(true)
  })

  it('手动 close 立即进入退出动画，落定后移除；原 duration 计时器不产生二次副作用', () => {
    const handle = showBzMessage({ message: '手动关闭', duration: 5000 })
    expect(messageEls()).toHaveLength(1)

    handle.close()
    expect(messageEls()[0].classList.contains('bz-message--closing')).toBe(true)

    vi.advanceTimersByTime(500)
    expect(messageEls()).toHaveLength(0)

    // 原 5000ms 计时器若未清理，这里会触发对已销毁实例的二次操作；断言无异常且 DOM 稳定
    expect(() => vi.advanceTimersByTime(10000)).not.toThrow()
    expect(messageEls()).toHaveLength(0)
  })

  it('多条消息堆叠在同一容器、互不覆盖', () => {
    bzMessage({ message: '第一条' })
    bzMessage({ message: '第二条' })
    bzMessage({ message: '第三条' })

    expect(listEls()).toHaveLength(1)
    const container = listEls()[0]
    const els = messageEls()
    expect(els).toHaveLength(3)
    for (const el of els) {
      expect(container.contains(el)).toBe(true)
    }
    // 堆叠顺序 = 调用顺序（不同节点，不存在同位覆盖）
    expect(els[0].textContent).toContain('第一条')
    expect(els[2].textContent).toContain('第三条')
  })

  it('closeAll 关闭全部消息（适配器可选能力）', () => {
    bzMessage({ message: 'A' })
    bzMessage({ message: 'B' })
    expect(messageEls()).toHaveLength(2)

    bzNativeServiceAdapter.closeAll?.()
    vi.advanceTimersByTime(500)
    expect(messageEls()).toHaveLength(0)
  })

  it('无障碍：error/warning 为 alert + assertive，success/info 为 status + polite', () => {
    bzMessage({ message: '成功', type: 'success' })
    bzMessage({ message: '信息', type: 'info' })
    bzMessage({ message: '告警', type: 'warning' })
    bzMessage({ message: '错误', type: 'error' })

    const els = messageEls()
    expect(els[0].getAttribute('role')).toBe('status')
    expect(els[0].getAttribute('aria-live')).toBe('polite')
    expect(els[1].getAttribute('role')).toBe('status')
    expect(els[1].getAttribute('aria-live')).toBe('polite')
    expect(els[2].getAttribute('role')).toBe('alert')
    expect(els[2].getAttribute('aria-live')).toBe('assertive')
    expect(els[3].getAttribute('role')).toBe('alert')
    expect(els[3].getAttribute('aria-live')).toBe('assertive')
  })

  it('全部退场后消息容器一并从 DOM 清理', () => {
    bzMessage({ message: '会消失' })
    vi.advanceTimersByTime(5000)
    expect(messageEls()).toHaveLength(0)
    expect(listEls()).toHaveLength(0)
  })

  it('门面隔离：resetBzServiceAdapter 后轻提示门面抛未就绪诊断', () => {
    resetBzServiceAdapter()
    expect(() => bzMessage({ message: 'x' })).toThrow(/服务门面未就绪/)
  })
})
