/**
 * BZ-R02 诊断契约 · 逐组件覆盖门禁
 * ---------------------------------------------------------------------------
 * 为什么需要这份测试：
 *   diagnostics.ts 开头写的是「组件在挂载时必须能报告『未初始化』，绝不静默塌陷」，
 *   但历史上只有 bz-diagnostic.spec.ts 挂了 BzButton / BzInput 两个组件。
 *   2026-12-31 实测发现：**源码里 grep 到 reportBzDiagnostics 的组件，行为上不一定上报**
 *   （BzDialog 只在打开时上报），**源码里 grep 不到的组件，行为上可能上报**
 *   （BzIconButton 把渲染交给 BzButton，由 BzButton 上报）。
 *   → 所以本门禁用「真实挂载 + 真实日志」判定，不做源码字面扫描。
 *
 * 两个方向都断言，缺一不可：
 *   A 未初始化：每个组件挂载都必须产生 missing-density 日志（静默塌陷即红）
 *   B 已声明：局部容器声明 data-bz-density 时，每个组件都不得误报（host 取错即红）
 */
import { describe, it, expect, vi, afterEach } from 'vitest'
import { mount } from '@vue/test-utils'
import { nextTick, type Component } from 'vue'
import { clearBzDensity } from '../../src/design-system/runtime/density.ts'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'
import { BzBadge } from '../../src/components/Bz/BzBadge/index.ts'
import { BzButton } from '../../src/components/Bz/BzButton/index.ts'
import { BzCheckbox } from '../../src/components/Bz/BzCheckbox/index.ts'
import { BzCheckboxGroup } from '../../src/components/Bz/BzCheckboxGroup/index.ts'
import { BzDialog } from '../../src/components/Bz/BzDialog/index.ts'
import { BzForm } from '../../src/components/Bz/BzForm/index.ts'
import { BzFormItem } from '../../src/components/Bz/BzFormItem/index.ts'
import { BzIcon } from '../../src/components/Bz/BzIcon/index.ts'
import { BzIconButton } from '../../src/components/Bz/BzIconButton/index.ts'
import { BzInput } from '../../src/components/Bz/BzInput/index.ts'
import { BzInputNumber } from '../../src/components/Bz/BzInputNumber/index.ts'
import { BzPagination } from '../../src/components/Bz/BzPagination/index.ts'
import { BzPopover } from '../../src/components/Bz/BzPopover/index.ts'
import { BzRadio } from '../../src/components/Bz/BzRadio/index.ts'
import { BzRadioGroup } from '../../src/components/Bz/BzRadioGroup/index.ts'
import { BzSelect } from '../../src/components/Bz/BzSelect/index.ts'
import { BzSwitch } from '../../src/components/Bz/BzSwitch/index.ts'
import { BzTag } from '../../src/components/Bz/BzTag/index.ts'
import { BzTextarea } from '../../src/components/Bz/BzTextarea/index.ts'
import { BzTooltip } from '../../src/components/Bz/BzTooltip/index.ts'
import { BzTreeSelect } from '../../src/components/Bz/BzTreeSelect/index.ts'
import { ErpDataTable } from '../../src/components/BzErp/ErpDataTable/index.ts'
import { ErpDictTag } from '../../src/components/BzErp/ErpDictTag/index.ts'
import { ErpPagination } from '../../src/components/BzErp/ErpPagination/index.ts'
import { ErpQueryPanel } from '../../src/components/BzErp/ErpQueryPanel/index.ts'
import { ErpStatus } from '../../src/components/BzErp/ErpStatus/index.ts'
import { ErpUpload } from '../../src/components/BzErp/ErpUpload/index.ts'

interface Case {
  name: string
  comp: Component
  props: Record<string, unknown>
}

/** 27 个 BZ 组件的「最小可挂载夹具」：只给必填 props，其余走默认值 */
const CASES: Case[] = [
  { name: 'BzBadge', comp: BzBadge as Component, props: { value: 3 } },
  { name: 'BzButton', comp: BzButton as Component, props: {} },
  { name: 'BzCheckbox', comp: BzCheckbox as Component, props: { modelValue: false } },
  { name: 'BzCheckboxGroup', comp: BzCheckboxGroup as Component, props: { modelValue: [] } },
  { name: 'BzForm', comp: BzForm as Component, props: { model: {} } },
  { name: 'BzFormItem', comp: BzFormItem as Component, props: { label: '编码' } },
  { name: 'BzIcon', comp: BzIcon as Component, props: { name: 'save' } },
  { name: 'BzIconButton', comp: BzIconButton as Component, props: { label: '保存', name: 'save' } },
  { name: 'BzInput', comp: BzInput as Component, props: { modelValue: '' } },
  { name: 'BzInputNumber', comp: BzInputNumber as Component, props: { modelValue: null } },
  { name: 'BzPagination', comp: BzPagination as Component, props: { total: 100 } },
  { name: 'BzPopover', comp: BzPopover as Component, props: { modelValue: false } },
  { name: 'BzRadio', comp: BzRadio as Component, props: { value: 'a' } },
  { name: 'BzRadioGroup', comp: BzRadioGroup as Component, props: { modelValue: 'a' } },
  { name: 'BzSelect', comp: BzSelect as Component, props: { modelValue: null, options: [] } },
  { name: 'BzSwitch', comp: BzSwitch as Component, props: { modelValue: false } },
  { name: 'BzTag', comp: BzTag as Component, props: {} },
  { name: 'BzTextarea', comp: BzTextarea as Component, props: { modelValue: '' } },
  { name: 'BzTooltip', comp: BzTooltip as Component, props: { content: '提示' } },
  { name: 'BzTreeSelect', comp: BzTreeSelect as Component, props: { modelValue: null, data: [] } },
  { name: 'ErpDataTable', comp: ErpDataTable as Component, props: { data: [], columns: [] } },
  { name: 'ErpDictTag', comp: ErpDictTag as Component, props: { value: 'DRAFT' } },
  { name: 'ErpPagination', comp: ErpPagination as Component, props: { total: 0, page: 1, pageSize: 20 } },
  { name: 'ErpQueryPanel', comp: ErpQueryPanel as Component, props: {} },
  { name: 'ErpStatus', comp: ErpStatus as Component, props: { status: 'DRAFT' } },
  { name: 'ErpUpload', comp: ErpUpload as Component, props: {} },
]

/** 关闭态不渲染任何盒子、只在打开时按 host 解析的浮层类组件（逐条给出理由，不做无理由豁免） */
const CLOSED_STATE_EXEMPT: Record<string, string> = {
  BzDialog:
    'BzDialog 的层 Teleport 到 body 且关闭态不渲染任何盒子；' +
    '密度按「触发元素最近的 [data-bz-density]」在打开时复制（_internal/context.ts），' +
    '因此关闭态没有可解析的 host，也没有 40px 兜底会落在哪个盒子上。打开态必须在打开路径上报（见用例 B）。',
}

function mountWithDensityCase(c: Case, host: HTMLElement | null): string[] {
  clearBzDensity()
  resetBzDiagnosticLog()
  const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
  const wrapper = mount(c.comp as never, {
    props: c.props as never,
    slots: { default: 'x' },
    ...(host ? { attachTo: host } : {}),
  })
  const messages = spy.mock.calls.map((call) => String(call[0]))
  wrapper.unmount()
  spy.mockRestore()
  return messages.filter((m) => m.includes('密度未初始化'))
}

afterEach(() => {
  vi.restoreAllMocks()
  clearBzDensity()
  document.body.innerHTML = ''
})

describe('BZ-R02 · 逐组件挂载即上报（方向 A：未初始化不得静默）', () => {
  for (const c of CASES) {
    const reason = CLOSED_STATE_EXEMPT[c.name]
    it(`${c.name} ${reason ? '关闭态按登记豁免（理由见 CLOSED_STATE_EXEMPT）' : '挂载必须产生 missing-density 日志'}`, () => {
      const hits = mountWithDensityCase(c, null)
      if (reason) {
        expect(hits, `${c.name} 关闭态本就不渲染盒子，不应上报：${reason}`).toEqual([])
        return
      }
      expect(hits.length, `${c.name} 挂载后没有任何「密度未初始化」日志 —— 静默塌陷`).toBe(1)
    })
  }

  it('B 方向 · BzDialog 打开态必须在打开路径上报（关闭态的豁免不能变成真静默）', async () => {
    clearBzDensity()
    resetBzDiagnosticLog()
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {})
    const wrapper = mount(BzDialog as never, { props: { modelValue: true, reason: 'user-close' } as never })
    // 打开是异步时序（nextTick → 层挂载 → 焦点/滚动锁 → 上报），必须等真实落地后再判
    await nextTick()
    await nextTick()
    await new Promise((resolve) => setTimeout(resolve, 0))
    const hits = spy.mock.calls.map((call) => String(call[0])).filter((m) => m.includes('密度未初始化'))
    wrapper.unmount()
    expect(hits.length, 'BzDialog 打开后仍不上报 —— 豁免理由失效，必须改为修复').toBe(1)
  })
})

describe('BZ-R02 · 逐组件已声明密度不得误报（方向 B：host 取错即红）', () => {
  for (const c of CASES) {
    it(`${c.name} 在 data-bz-density=compact 容器内不得误报`, () => {
      const host = document.createElement('div')
      host.setAttribute('data-bz-density', 'compact')
      document.body.appendChild(host)

      const hits = mountWithDensityCase(c, host)
      expect(
        hits,
        `${c.name} 在已声明密度的容器里仍报「未初始化」：host 解析路径取错（应取组件自身根元素）`,
      ).toEqual([])
    })
  }
})
