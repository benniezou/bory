/**
 * BzLoading 接线的行为测试（ARCH-01-05：不建组件，接 bz-service）。
 *
 * 覆盖用户裁决里点名的五个场景：
 *   调用 / 关闭 / 重复调用 / 异常 / 组件卸载。
 */
import { effectScope } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

const calls: string[] = []
let openThrows = false

vi.mock('@/design-system/services/bz-service', () => ({
  loading: (text?: string) => {
    if (openThrows) throw new Error('[BZ] 服务门面未就绪')
    calls.push(`open:${text ?? ''}`)
    return { close: () => calls.push('close') }
  },
  message: () => {},
  notify: () => {},
  messageBox: async () => true,
  confirm: async () => true,
}))

// 必须在 mock 之后引入被测模块
const { useLoading, resetBzLoadingForTests } = await import('@/composables/useBzService')

beforeEach(() => {
  calls.length = 0
  openThrows = false
  resetBzLoadingForTests()
})

afterEach(() => {
  resetBzLoadingForTests()
})

describe('useLoading · 调用与关闭', () => {
  it('start 打开一次并生效，stop 关闭一次', () => {
    const scope = effectScope()
    const loading = scope.run(() => useLoading())!

    loading.start('处理中')
    expect(loading.active.value).toBe(true)
    expect(calls).toEqual(['open:处理中'])

    loading.stop()
    expect(loading.active.value).toBe(false)
    expect(calls).toEqual(['open:处理中', 'close'])
    scope.stop()
  })

  it('重复 stop 是幂等的，不会多关一次', () => {
    const loading = effectScope().run(() => useLoading())!
    loading.start()
    loading.stop()
    loading.stop()
    loading.stop()
    expect(calls.filter((c) => c === 'close')).toHaveLength(1)
  })
})

describe('useLoading · 重复调用不叠层', () => {
  it('同一实例 start 三次只开一层，需 stop 三次才关', () => {
    const loading = effectScope().run(() => useLoading())!
    loading.start('A')
    loading.start('B')
    loading.start('C')
    expect(calls).toEqual(['open:A'])
    loading.stop()
    loading.stop()
    expect(calls).toEqual(['open:A'])
    loading.stop()
    expect(calls).toEqual(['open:A', 'close'])
  })

  it('两个实例共享同一层遮罩：先关的一方不关掉另一方的', () => {
    const s1 = effectScope()
    const s2 = effectScope()
    const a = s1.run(() => useLoading())!
    const b = s2.run(() => useLoading())!

    a.start('A')
    b.start('B')
    expect(calls).toEqual(['open:A'])

    a.stop()
    expect(calls).toEqual(['open:A'])
    expect(a.active.value).toBe(false)
    expect(b.active.value).toBe(true)

    b.stop()
    expect(calls).toEqual(['open:A', 'close'])
    s1.stop()
    s2.stop()
  })
})

describe('useLoading · 异常', () => {
  it('门面未注册（open 抛错）时不增加计数，不残留 active', () => {
    openThrows = true
    const loading = effectScope().run(() => useLoading())!
    expect(() => loading.start('X')).toThrow()
    expect(loading.active.value).toBe(false)
    expect(calls).toEqual([])

    // 恢复后仍能正常打开，说明计数没有被污染
    openThrows = false
    loading.start('Y')
    expect(calls).toEqual(['open:Y'])
    loading.stop()
    expect(calls).toEqual(['open:Y', 'close'])
  })
})

describe('useLoading · 组件卸载', () => {
  it('作用域销毁自动关闭本实例持有的遮罩', () => {
    const scope = effectScope()
    const loading = scope.run(() => useLoading())!
    loading.start('提交中')
    expect(calls).toEqual(['open:提交中'])

    scope.stop()
    expect(calls).toEqual(['open:提交中', 'close'])
  })

  it('卸载只释放自己那几层，不误关他人', () => {
    const s1 = effectScope()
    const s2 = effectScope()
    const a = s1.run(() => useLoading())!
    const b = s2.run(() => useLoading())!

    a.start('A')
    b.start('B')
    s1.stop()
    expect(calls).toEqual(['open:A'])

    b.stop()
    expect(calls).toEqual(['open:A', 'close'])
    s2.stop()
  })
})
