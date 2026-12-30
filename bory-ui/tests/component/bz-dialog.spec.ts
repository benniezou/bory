/**
 * BzDialog · 组件测试（Teleport / 遮罩 / ESC / 焦点捕获与恢复 / 无障碍 / 多次开关）
 */
import { describe, it, expect, vi } from 'vitest'
import { nextTick } from 'vue'
import { mount } from '@vue/test-utils'
import { BzDialog } from '../../src/components/Bz/BzDialog/index.ts'

function bodyPanel(): HTMLElement | null {
  return document.body.querySelector('.bz-dialog')
}

function pressEscape(): void {
  document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))
}

describe('BzDialog', () => {
  it('modelValue=false 时不渲染任何节点', () => {
    mount(BzDialog, { props: { modelValue: false, title: '标题' } })
    expect(bodyPanel()).toBeNull()
  })

  it('打开时 Teleport 到 body，并具备 role / aria-modal / aria-labelledby', async () => {
    const wrapper = mount(BzDialog, { props: { modelValue: true, title: '供应商选择' } })
    await nextTick()
    await nextTick()
    const panel = bodyPanel() as HTMLElement
    expect(panel).not.toBeNull()
    expect(panel.parentElement?.parentElement).toBe(document.body)
    expect(panel.getAttribute('role')).toBe('dialog')
    expect(panel.getAttribute('aria-modal')).toBe('true')
    const labelledby = panel.getAttribute('aria-labelledby')
    expect(labelledby).toBeTruthy()
    expect(document.getElementById(labelledby as string)?.textContent).toBe('供应商选择')
    expect(wrapper.text()).toBe('')
  })

  it('Teleport 后主题与密度令牌仍可用（令牌挂在 :root，不在组件宿主上）', async () => {
    document.documentElement.dataset.bzTheme = 'light'
    document.documentElement.dataset.bzDensity = 'compact'
    mount(BzDialog, { props: { modelValue: true, title: '继承验证' } })
    await nextTick()
    const panel = bodyPanel() as HTMLElement
    expect(panel).not.toBeNull()
    // 面板位于 body 下，仍是 html 的后代，故可以读取到 :root 上的 BZ 令牌
    expect(document.documentElement.contains(panel)).toBe(true)
    expect(panel.classList.contains('bz-dialog')).toBe(true)
  })

  it('ESC 关闭：更新 modelValue 并带 escape 原因', async () => {
    const wrapper = mount(BzDialog, { props: { modelValue: true } })
    pressEscape()
    await nextTick()
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([false])
    expect(wrapper.emitted('close')?.[0]).toEqual(['escape'])
  })

  it('closeOnPressEscape=false 时 ESC 不关闭', async () => {
    const wrapper = mount(BzDialog, { props: { modelValue: true, closeOnPressEscape: false } })
    pressEscape()
    await nextTick()
    expect(wrapper.emitted('update:modelValue')).toBeFalsy()
  })

  it('点击遮罩关闭；closeOnClickModal=false 时无效', async () => {
    const wrapper = mount(BzDialog, { props: { modelValue: true } })
    await nextTick()
    const mask = document.body.querySelector('.bz-dialog__mask') as HTMLElement
    mask.click()
    await nextTick()
    expect(wrapper.emitted('close')?.[0]).toEqual(['mask'])

    const wrapper2 = mount(BzDialog, { props: { modelValue: true, closeOnClickModal: false } })
    await nextTick()
    ;(document.body.querySelectorAll('.bz-dialog__mask')[1] as HTMLElement).click()
    await nextTick()
    expect(wrapper2.emitted('close')).toBeFalsy()
  })

  it('关闭按钮发出 close-button 原因', async () => {
    const wrapper = mount(BzDialog, { props: { modelValue: true, title: '关闭' } })
    await nextTick()
    ;(document.body.querySelector('.bz-dialog__close') as HTMLElement).click()
    await nextTick()
    expect(wrapper.emitted('close')?.[0]).toEqual(['close-button'])
  })

  it('打开后焦点自动进入面板内第一个可聚焦元素，关闭后回到原焦点', async () => {
    const outside = document.createElement('button')
    outside.textContent = 'trigger'
    document.body.appendChild(outside)
    outside.focus()
    expect(document.activeElement).toBe(outside)

    const wrapper = mount(BzDialog, { props: { modelValue: true, title: '焦点' } })
    await nextTick()
    await nextTick()
    const focusable = document.body.querySelector('.bz-dialog button') as HTMLElement
    expect(document.activeElement).toBe(focusable)

    await wrapper.setProps({ modelValue: false })
    await nextTick()
    expect(document.activeElement).toBe(outside)
  })

  it('Tab 在面板内循环（末尾回到首项，首位 Shift+Tab 回到末项）', async () => {
    const wrapper = mount(BzDialog, { props: { modelValue: true, title: '陷阱' }, slots: { default: '<input class="t1" /><input class="t2" />' } })
    await nextTick()
    await nextTick()
    const panel = bodyPanel() as HTMLElement
    const items = Array.from(panel.querySelectorAll('button, input')) as HTMLElement[]
    const first = items[0]
    const last = items[items.length - 1]

    last.focus()
    panel.dispatchEvent(new KeyboardEvent('keydown', { key: 'Tab', bubbles: true, cancelable: true }))
    expect(document.activeElement).toBe(first)

    first.focus()
    panel.dispatchEvent(new KeyboardEvent('keydown', { key: 'Tab', shiftKey: true, bubbles: true, cancelable: true }))
    expect(document.activeElement).toBe(last)
    await wrapper.setProps({ modelValue: false })
  })

  it('header / default / footer 插槽均生效', async () => {
    mount(BzDialog, {
      props: { modelValue: true },
      slots: {
        header: '<span class="h">自定义头</span>',
        default: '<p class="b">主体</p>',
        footer: '<span class="f">底部</span>',
      },
    })
    await nextTick()
    expect(document.body.querySelector('.h')).not.toBeNull()
    expect(document.body.querySelector('.b')).not.toBeNull()
    expect(document.body.querySelector('.f')).not.toBeNull()
  })

  it('width 支持数字与字符串，落到面板 style', async () => {
    const wrapper = mount(BzDialog, { props: { modelValue: true, width: 480 } })
    await nextTick()
    expect((bodyPanel() as HTMLElement).style.width).toBe('480px')
    await wrapper.setProps({ width: '40vw' })
    expect((bodyPanel() as HTMLElement).style.width).toBe('40vw')
  })

  it('beforeClose 返回 false 时拦截关闭，返回 true 时放行', async () => {
    const block = vi.fn().mockResolvedValue(false)
    const wrapper = mount(BzDialog, { props: { modelValue: true, beforeClose: block } })
    pressEscape()
    await nextTick()
    await nextTick()
    expect(block).toHaveBeenCalledWith('escape')
    expect(wrapper.emitted('update:modelValue')).toBeFalsy()

    const pass = vi.fn().mockResolvedValue(true)
    const wrapper2 = mount(BzDialog, { props: { modelValue: true, beforeClose: pass } })
    pressEscape()
    await nextTick()
    await nextTick()
    expect(wrapper2.emitted('update:modelValue')?.[0]).toEqual([false])
  })

  it('反复打开/关闭不泄漏监听器，状态稳定', async () => {
    const wrapper = mount(BzDialog, { props: { modelValue: false } })
    for (let i = 0; i < 3; i += 1) {
      await wrapper.setProps({ modelValue: true })
      await nextTick()
      expect(wrapper.emitted('open')).toHaveLength(i + 1)
      await wrapper.setProps({ modelValue: false })
      await nextTick()
      expect(bodyPanel()).toBeNull()
    }
    pressEscape()
    await nextTick()
    // 已关闭后再按 ESC 不应产生新的 close
    expect(wrapper.emitted('close')).toBeFalsy()
  })

  it('teleported=false 时就地渲染（不进入 body 顶层）', async () => {
    const wrapper = mount(BzDialog, {
      props: { modelValue: true, teleported: false },
      attachTo: document.body,
    })
    await nextTick()
    expect(wrapper.find('.bz-dialog').exists()).toBe(true)
  })
})
