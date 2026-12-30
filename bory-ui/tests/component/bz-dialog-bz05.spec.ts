/**
 * BZ-05-REMEDIATE-01 · Dialog 无障碍（aria-describedby）与背景 inert / 关闭异常收口
 * 覆盖 T05 / T06 / T07 / T08 / T09 / T11 / T12 / T13 / T14 / T15 / T17
 */
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { nextTick, ref, type Ref } from 'vue'
import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import BzDialog from '../../src/components/Bz/BzDialog/BzDialog.vue'
import type {
  BzDialogCloseReason,
  BzDialogProps,
} from '../../src/components/Bz/BzDialog/BzDialog.types.ts'
import {
  getBzDialogStackSize,
  resetBzDialogStack,
} from '../../src/components/Bz/BzDialog/dialog-stack.ts'
import { scrollLock } from '../../src/components/Bz/BzDialog/scroll-lock.ts'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'

interface MountDialogOptions {
  initialOpen?: boolean
  props?: Record<string, any>
  slots?: Record<string, string>
}

interface MountedDialog {
  wrapper: VueWrapper
  open: Ref<boolean>
  closed: BzDialogCloseReason[]
  setOpen: (value: boolean) => Promise<void>
  requestClose: (reason: BzDialogCloseReason) => Promise<void>
}

const mountedDialogs: MountedDialog[] = []

async function settle(): Promise<void> {
  await flushPromises()
  await nextTick()
  await flushPromises()
  await nextTick()
}

function openDialog(options: MountDialogOptions = {}): MountedDialog {
  const open = ref(options.initialOpen ?? true)
  const closed: BzDialogCloseReason[] = []
  let wrapper: VueWrapper
  const props: Record<string, any> = {
    ...(options.props ?? {}),
    modelValue: open.value,
    'onUpdate:modelValue': (value: boolean) => {
      open.value = value
      void wrapper.setProps({ modelValue: value }).then(() => nextTick())
    },
    onClose: (reason: BzDialogCloseReason) => {
      closed.push(reason)
    },
  }
  wrapper = mount(BzDialog, { props, slots: options.slots })
  const mounted: MountedDialog = {
    wrapper,
    open,
    closed,
    setOpen: async (value: boolean) => {
      open.value = value
      await wrapper.setProps({ modelValue: value })
      await settle()
    },
    requestClose: async (reason: BzDialogCloseReason) => {
      const exposed = wrapper.vm as unknown as {
        requestClose: (target: BzDialogCloseReason) => Promise<void>
      }
      await exposed.requestClose(reason)
    },
  }
  mountedDialogs.push(mounted)
  return mounted
}

function readModelValue(wrapper: VueWrapper): boolean {
  return (wrapper.props() as BzDialogProps).modelValue === true
}

function dialogRootByTitle(title: string): HTMLElement {
  const root = Array.from(
    document.querySelectorAll<HTMLElement>('[data-bz-dialog-root]'),
  ).find((item) => item.textContent?.includes(title))
  if (!root) throw new Error(`未找到 Dialog root：${title}`)
  return root
}

function panelByTitle(title: string): HTMLElement {
  const panel = dialogRootByTitle(title).querySelector<HTMLElement>('.bz-dialog')
  if (!panel) throw new Error(`未找到 Dialog panel：${title}`)
  return panel
}

function maskByTitle(title: string): HTMLElement {
  const mask = dialogRootByTitle(title).querySelector<HTMLElement>('.bz-dialog__mask')
  if (!mask) throw new Error(`未找到 Dialog mask：${title}`)
  return mask
}

function createBackground(): { app: HTMLElement; button: HTMLButtonElement } {
  const app = document.createElement('div')
  app.id = 'app'
  const button = document.createElement('button')
  button.textContent = '背景按钮'
  app.appendChild(button)
  document.body.appendChild(app)
  return { app, button }
}

async function openTwoDialogs(prefix: string): Promise<{
  outer: MountedDialog
  inner: MountedDialog
}> {
  const outer = openDialog({ props: { title: `${prefix}-外层` } })
  await settle()
  const inner = openDialog({ props: { title: `${prefix}-内层` } })
  await settle()
  return { outer, inner }
}

beforeEach(() => {
  resetBzDialogStack()
  document.body.innerHTML = ''
  document.body.removeAttribute('style')
  document.body.removeAttribute('data-bz-scroll-locked')
  document.documentElement.dataset.bzDensity = 'standard'
  resetBzDiagnosticLog()
})

afterEach(() => {
  for (const item of [...mountedDialogs].reverse()) {
    try {
      item.wrapper.unmount()
    } catch {
      // 已卸载的 wrapper 不重复处理
    }
  }
  mountedDialogs.length = 0
  resetBzDialogStack()
  vi.restoreAllMocks()
  document.body.innerHTML = ''
  document.body.removeAttribute('style')
  document.body.removeAttribute('data-bz-scroll-locked')
})

describe('BZ-05-REMEDIATE-01 · Dialog 整改', () => {
  it('T05 programmatic：ref 调 requestClose 走 beforeClose 与 close 事件', async () => {
    const beforeClose = vi.fn(() => true)
    const dialog = openDialog({
      props: { title: 'T05', beforeClose },
    })
    await settle()

    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)

    await dialog.requestClose('programmatic')
    await settle()

    expect(beforeClose).toHaveBeenCalledTimes(1)
    expect(beforeClose).toHaveBeenCalledWith('programmatic')
    expect(dialog.wrapper.emitted('update:modelValue')?.[0]).toEqual([false])
    expect(dialog.wrapper.emitted('close')?.[0]).toEqual(['programmatic'])
    expect(dialog.closed).toEqual(['programmatic'])
    expect(dialog.open.value).toBe(false)
    expect(getBzDialogStackSize()).toBe(0)
    expect(scrollLock.isLocked).toBe(false)
    expect(scrollLock.lockCount).toBe(0)
    expect(document.body.style.overflow).toBe('')
  })

  it.each([
    ['同步 false', () => false],
    ['异步 Promise<false>', () => Promise.resolve(false)],
  ])('T06 beforeClose 返回 %s：不关闭且锁保持', async (_label, beforeClose) => {
    const beforeCloseSpy = vi.fn(beforeClose)
    const dialog = openDialog({
      props: { title: 'T06', beforeClose: beforeCloseSpy },
    })
    await settle()

    maskByTitle('T06').click()
    await settle()

    expect(beforeCloseSpy).toHaveBeenCalledWith('mask')
    expect(dialog.open.value).toBe(true)
    expect(readModelValue(dialog.wrapper)).toBe(true)
    expect(dialog.wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(dialog.wrapper.emitted('close')).toBeUndefined()
    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)
    expect(document.body.style.overflow).toBe('hidden')
    expect(document.body.getAttribute('data-bz-scroll-locked')).toBe('true')
    expect(panelByTitle('T06')).not.toBeNull()
  })

  it('T07 有 description prop：aria-describedby 由 dialogId 派生并指向面板内描述节点', async () => {
    openDialog({
      props: { title: 'T07-有描述', description: '供应商选择说明' },
    })
    await settle()

    const panel = panelByTitle('T07-有描述')
    const titleId = panel.getAttribute('aria-labelledby') ?? ''
    const descId = panel.getAttribute('aria-describedby')
    expect(titleId).toMatch(/^bz-dialog-title-\d+$/)
    expect(descId).toMatch(/^bz-dialog-desc-\d+$/)
    expect(descId).toBe(
      `bz-dialog-desc-${titleId.replace('bz-dialog-title-', '')}`,
    )

    const desc = document.getElementById(descId as string)
    expect(desc).not.toBeNull()
    expect(panel.contains(desc)).toBe(true)
    expect(desc?.classList.contains('bz-dialog__desc')).toBe(true)
    expect(desc?.closest('[inert]')).toBeNull()
    expect(desc?.textContent).toContain('供应商选择说明')
  })

  it('T07 #description 插槽优先于 description prop', async () => {
    openDialog({
      props: { title: 'T07-插槽', description: 'prop 描述' },
      slots: { description: '<span class="slot-desc">插槽描述</span>' },
    })
    await settle()

    const panel = panelByTitle('T07-插槽')
    const descId = panel.getAttribute('aria-describedby')
    expect(descId).toBeTruthy()
    const desc = document.getElementById(descId as string)
    expect(desc).not.toBeNull()
    expect(desc?.textContent).toContain('插槽描述')
    expect(desc?.textContent).not.toContain('prop 描述')
  })

  it.each([
    ['未传', {}],
    ['仅空白字符串', { description: '   ' }],
  ])(
    'T07 无有效描述（%s）：默认插槽不充当描述且不输出 aria-describedby',
    async (_label, extraProps) => {
      openDialog({
        props: { title: 'T07-无描述', ...extraProps },
        slots: { default: '<p class="body-content">表单正文</p>' },
      })
      await settle()

      const panel = panelByTitle('T07-无描述')
      expect(panel.hasAttribute('aria-describedby')).toBe(false)
      expect(panel.querySelector('.bz-dialog__desc')).toBeNull()
      expect(panel.querySelector('.body-content')?.textContent).toBe('表单正文')
    },
  )

  it('T07 多层描述 id 同源且唯一，各自指向本层描述节点', async () => {
    openDialog({
      props: { title: 'T07-外层', description: '外层描述' },
    })
    await settle()
    openDialog({
      props: { title: 'T07-内层', description: '内层描述' },
    })
    await settle()

    const outerPanel = panelByTitle('T07-外层')
    const innerPanel = panelByTitle('T07-内层')
    const outerDescId = outerPanel.getAttribute('aria-describedby')
    const innerDescId = innerPanel.getAttribute('aria-describedby')
    expect(outerDescId).toBeTruthy()
    expect(innerDescId).toBeTruthy()
    expect(outerDescId).not.toBe(innerDescId)

    const outerDesc = document.getElementById(outerDescId as string)
    const innerDesc = document.getElementById(innerDescId as string)
    expect(outerDesc?.textContent).toContain('外层描述')
    expect(innerDesc?.textContent).toContain('内层描述')
    expect(innerDesc?.closest('[inert]')).toBeNull()
  })

  it('T08 单层打开：背景兄弟 inert、面板与遮罩不在 inert 子树、关闭还原', async () => {
    const { app } = createBackground()
    const extra = document.createElement('aside')
    extra.id = 'extra-bg'
    document.body.appendChild(extra)

    const dialog = openDialog({
      props: { title: 'T08-单层' },
      slots: { default: '<button class="body-btn">确定</button>' },
    })
    await settle()

    const root = dialogRootByTitle('T08-单层')
    const panel = panelByTitle('T08-单层')
    const mask = maskByTitle('T08-单层')
    expect(root.parentElement).toBe(document.body)
    expect(panel.closest('[inert]')).toBeNull()
    expect(mask.closest('[inert]')).toBeNull()
    expect(root.hasAttribute('inert')).toBe(false)
    expect(panel.hasAttribute('inert')).toBe(false)
    expect(mask.hasAttribute('inert')).toBe(false)
    expect(root.hasAttribute('data-bz-inert-applied')).toBe(false)

    expect(app.hasAttribute('inert')).toBe(true)
    expect(app.hasAttribute('data-bz-inert-applied')).toBe(true)
    expect(extra.hasAttribute('inert')).toBe(true)
    expect(extra.hasAttribute('data-bz-inert-applied')).toBe(true)

    await dialog.setOpen(false)
    await settle()

    expect(app.hasAttribute('inert')).toBe(false)
    expect(app.hasAttribute('data-bz-inert-applied')).toBe(false)
    expect(extra.hasAttribute('inert')).toBe(false)
    expect(extra.hasAttribute('data-bz-inert-applied')).toBe(false)
    expect(document.body.querySelector('[data-bz-dialog-root]')).toBeNull()
    expect(document.querySelectorAll('[data-bz-inert-applied]')).toHaveLength(0)
    expect(getBzDialogStackSize()).toBe(0)
    expect(scrollLock.isLocked).toBe(false)
  })

  it('T08 多层：下层 root 被 inert，关内层恢复外层背景隔离且锁保持', async () => {
    const { app } = createBackground()
    const outer = openDialog({ props: { title: 'T08-外层' } })
    await settle()
    expect(app.hasAttribute('inert')).toBe(true)
    const outerRoot = dialogRootByTitle('T08-外层')
    expect(outerRoot.hasAttribute('inert')).toBe(false)

    const inner = openDialog({ props: { title: 'T08-内层' } })
    await settle()

    const innerRoot = dialogRootByTitle('T08-内层')
    expect(innerRoot.hasAttribute('inert')).toBe(false)
    expect(panelByTitle('T08-内层').closest('[inert]')).toBeNull()
    expect(maskByTitle('T08-内层').closest('[inert]')).toBeNull()
    expect(outerRoot.hasAttribute('inert')).toBe(true)
    expect(outerRoot.hasAttribute('data-bz-inert-applied')).toBe(true)
    expect(app.hasAttribute('inert')).toBe(true)
    expect(getBzDialogStackSize()).toBe(2)
    expect(scrollLock.lockCount).toBe(1)

    await inner.requestClose('programmatic')
    await settle()

    expect(inner.open.value).toBe(false)
    expect(outer.open.value).toBe(true)
    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)
    expect(document.body.style.overflow).toBe('hidden')
    expect(outerRoot.hasAttribute('inert')).toBe(false)
    expect(outerRoot.hasAttribute('data-bz-inert-applied')).toBe(false)
    expect(app.hasAttribute('inert')).toBe(true)
    expect(app.hasAttribute('data-bz-inert-applied')).toBe(true)
    expect(panelByTitle('T08-外层').closest('[inert]')).toBeNull()

    await outer.requestClose('programmatic')
    await settle()

    expect(app.hasAttribute('inert')).toBe(false)
    expect(app.hasAttribute('data-bz-inert-applied')).toBe(false)
    expect(document.querySelectorAll('[data-bz-inert-applied]')).toHaveLength(0)
    expect(getBzDialogStackSize()).toBe(0)
    expect(scrollLock.isLocked).toBe(false)
  })

  it('T08 反复开关 5 次：不残留 inert 与标记', async () => {
    const { app } = createBackground()
    const dialog = openDialog({
      initialOpen: false,
      props: { title: 'T08-反复' },
    })

    for (let i = 0; i < 5; i += 1) {
      await dialog.setOpen(true)
      await settle()

      const panel = panelByTitle('T08-反复')
      expect(panel.closest('[inert]')).toBeNull()
      expect(panel.hasAttribute('inert')).toBe(false)
      expect(maskByTitle('T08-反复').closest('[inert]')).toBeNull()
      expect(app.hasAttribute('inert')).toBe(true)
      expect(app.hasAttribute('data-bz-inert-applied')).toBe(true)
      expect(getBzDialogStackSize()).toBe(1)
      expect(scrollLock.lockCount).toBe(1)

      await dialog.requestClose('programmatic')
      await settle()

      expect(dialog.open.value).toBe(false)
      expect(app.hasAttribute('inert')).toBe(false)
      expect(app.hasAttribute('data-bz-inert-applied')).toBe(false)
      expect(document.querySelectorAll('[data-bz-inert-applied]')).toHaveLength(0)
      expect(getBzDialogStackSize()).toBe(0)
      expect(scrollLock.isLocked).toBe(false)
      expect(scrollLock.lockCount).toBe(0)
    }
  })

  it('T08 未挂到文档的根：syncInert early return 不抛错且不写 inert', async () => {
    const { app } = createBackground()
    const dialog = openDialog({
      initialOpen: false,
      props: { title: 'T08-未挂载', teleported: false },
    })

    await expect(dialog.setOpen(true)).resolves.toBeUndefined()
    await settle()

    const root = dialog.wrapper.find('[data-bz-dialog-root]').element as HTMLElement
    expect(root.isConnected).toBe(false)
    expect(root.hasAttribute('inert')).toBe(false)
    expect(app.hasAttribute('inert')).toBe(false)
    expect(document.querySelectorAll('[data-bz-inert-applied]')).toHaveLength(0)
    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.lockCount).toBe(1)
  })

  it('T09 打开中卸载：栈 0、锁 0、body overflow 还原且无 inert 残留', async () => {
    createBackground()
    const dialog = openDialog({ props: { title: 'T09' } })
    await settle()

    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)
    expect(document.body.style.overflow).toBe('hidden')

    dialog.wrapper.unmount()
    await settle()

    expect(getBzDialogStackSize()).toBe(0)
    expect(scrollLock.isLocked).toBe(false)
    expect(scrollLock.lockCount).toBe(0)
    expect(document.body.style.overflow).toBe('')
    expect(document.querySelectorAll('[data-bz-inert-applied]')).toHaveLength(0)
  })

  async function expectSecondLayerClose(
    reason: BzDialogCloseReason,
    trigger: (
      inner: MountedDialog,
      prefix: string,
    ) => Promise<void> | void,
  ): Promise<void> {
    const prefix = `T11-${reason}`
    const { outer, inner } = await openTwoDialogs(prefix)
    expect(getBzDialogStackSize()).toBe(2)
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)

    await trigger(inner, prefix)
    await settle()

    expect(inner.open.value).toBe(false)
    expect(outer.open.value).toBe(true)
    expect(inner.closed).toEqual([reason])
    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)
    expect(document.body.style.overflow).toBe('hidden')
    expect(document.body.getAttribute('data-bz-scroll-locked')).toBe('true')
    expect(panelByTitle(`${prefix}-外层`)).not.toBeNull()
  }

  it('T11 第二层以 mask 关闭：外层仍锁且 lockCount=1', async () => {
    await expectSecondLayerClose('mask', (_inner, prefix) => {
      maskByTitle(`${prefix}-内层`).click()
    })
  })

  it('T11 第二层以 escape 关闭：外层仍锁且 lockCount=1', async () => {
    await expectSecondLayerClose('escape', () => {
      document.dispatchEvent(
        new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }),
      )
    })
  })

  it('T11 第二层以 close-button 关闭：外层仍锁且 lockCount=1', async () => {
    await expectSecondLayerClose('close-button', (_inner, prefix) => {
      const closeButton = dialogRootByTitle(`${prefix}-内层`).querySelector(
        '.bz-dialog__close',
      ) as HTMLElement | null
      expect(closeButton).not.toBeNull()
      closeButton?.click()
    })
  })

  it('T11 第二层以 programmatic 关闭：外层仍锁且 lockCount=1', async () => {
    await expectSecondLayerClose('programmatic', async (inner) => {
      await inner.requestClose('programmatic')
    })
  })

  it('T12 beforeClose 同步抛错：视同拒绝关闭、锁保持、诊断恰一次', async () => {
    const { app } = createBackground()
    const beforeClose = vi.fn(() => {
      throw new Error('sync boom')
    })
    const dialog = openDialog({
      props: { title: 'T12', beforeClose },
    })
    await settle()
    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)

    resetBzDiagnosticLog()
    const errorSpy = vi.spyOn(console, 'error').mockImplementation(() => {})
    await dialog.requestClose('mask')
    await settle()

    expect(beforeClose).toHaveBeenCalledWith('mask')
    expect(dialog.open.value).toBe(true)
    expect(readModelValue(dialog.wrapper)).toBe(true)
    expect(dialog.wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(dialog.wrapper.emitted('close')).toBeUndefined()
    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)
    expect(document.body.style.overflow).toBe('hidden')
    expect(app.hasAttribute('inert')).toBe(true)
    expect(panelByTitle('T12').closest('[inert]')).toBeNull()
    expect(errorSpy).toHaveBeenCalledTimes(1)
    expect(errorSpy.mock.calls[0]?.[0]).toBe(
      '[BZ] beforeClose(mask) 抛出异常，已按拒绝关闭处理',
    )

    await dialog.wrapper.setProps({ beforeClose: () => true })
    await dialog.requestClose('programmatic')
    await settle()
    expect(dialog.open.value).toBe(false)
    expect(getBzDialogStackSize()).toBe(0)
    expect(scrollLock.isLocked).toBe(false)
    expect(errorSpy).toHaveBeenCalledTimes(1)
  })

  it('T13 beforeClose Promise.reject：视同拒绝关闭、锁保持、诊断恰一次且无未处理 rejection', async () => {
    const { app } = createBackground()
    const beforeClose = vi.fn(() => Promise.reject(new Error('async boom')))
    const dialog = openDialog({
      props: { title: 'T13', beforeClose },
    })
    await settle()
    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)

    resetBzDiagnosticLog()
    const errorSpy = vi.spyOn(console, 'error').mockImplementation(() => {})
    await dialog.requestClose('escape')
    await settle()

    expect(beforeClose).toHaveBeenCalledWith('escape')
    expect(dialog.open.value).toBe(true)
    expect(readModelValue(dialog.wrapper)).toBe(true)
    expect(dialog.wrapper.emitted('update:modelValue')).toBeUndefined()
    expect(dialog.wrapper.emitted('close')).toBeUndefined()
    expect(getBzDialogStackSize()).toBe(1)
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)
    expect(document.body.style.overflow).toBe('hidden')
    expect(app.hasAttribute('inert')).toBe(true)
    expect(panelByTitle('T13').closest('[inert]')).toBeNull()
    expect(errorSpy).toHaveBeenCalledTimes(1)
    expect(errorSpy.mock.calls[0]?.[0]).toBe(
      '[BZ] beforeClose(escape) 抛出异常，已按拒绝关闭处理',
    )

    await dialog.wrapper.setProps({ beforeClose: () => true })
    await dialog.requestClose('programmatic')
    await settle()
    expect(dialog.open.value).toBe(false)
    expect(getBzDialogStackSize()).toBe(0)
    expect(scrollLock.isLocked).toBe(false)
    expect(errorSpy).toHaveBeenCalledTimes(1)
  })

  it('T14 宿主①默认 to=body：面板不在 inert 子树且背景兄弟 inert', async () => {
    const { app } = createBackground()
    const outside = document.createElement('div')
    outside.id = 'outside-bg'
    document.body.appendChild(outside)

    const dialog = openDialog({ props: { title: 'T14-body' } })
    await settle()

    const root = dialogRootByTitle('T14-body')
    const panel = panelByTitle('T14-body')
    const mask = maskByTitle('T14-body')
    expect(root.parentElement).toBe(document.body)
    expect(panel.closest('[inert]')).toBeNull()
    expect(mask.closest('[inert]')).toBeNull()
    expect(root.hasAttribute('inert')).toBe(false)
    expect(app.hasAttribute('inert')).toBe(true)
    expect(outside.hasAttribute('inert')).toBe(true)

    await dialog.requestClose('programmatic')
    await settle()
    expect(app.hasAttribute('inert')).toBe(false)
    expect(outside.hasAttribute('inert')).toBe(false)
    expect(outside.hasAttribute('data-bz-inert-applied')).toBe(false)
  })

  it('T14 宿主②body 直接子节点宿主：宿主内背景 inert 且面板可交互', async () => {
    const { app } = createBackground()
    const host = document.createElement('div')
    host.id = 'host'
    const hostBg = document.createElement('button')
    hostBg.className = 'host-bg'
    hostBg.textContent = '宿主背景'
    host.appendChild(hostBg)
    document.body.appendChild(host)

    const dialog = openDialog({
      props: { title: 'T14-host', to: '#host' },
    })
    await settle()

    const root = dialogRootByTitle('T14-host')
    const panel = panelByTitle('T14-host')
    const mask = maskByTitle('T14-host')
    expect(root.parentElement).toBe(host)
    expect(panel.closest('[inert]')).toBeNull()
    expect(mask.closest('[inert]')).toBeNull()
    expect(host.hasAttribute('inert')).toBe(false)
    expect(root.hasAttribute('inert')).toBe(false)
    expect(panel.hasAttribute('inert')).toBe(false)
    expect(mask.hasAttribute('inert')).toBe(false)
    expect(app.hasAttribute('inert')).toBe(true)
    expect(hostBg.hasAttribute('inert')).toBe(true)
    expect(hostBg.hasAttribute('data-bz-inert-applied')).toBe(true)

    await dialog.requestClose('programmatic')
    await settle()
    expect(app.hasAttribute('inert')).toBe(false)
    expect(hostBg.hasAttribute('inert')).toBe(false)
    expect(hostBg.hasAttribute('data-bz-inert-applied')).toBe(false)
  })

  it('T14 宿主③body 内嵌套宿主：逐层隔离背景兄弟且活动层可交互', async () => {
    const app = document.createElement('div')
    app.id = 'app'
    const appBg = document.createElement('button')
    appBg.className = 'app-bg'
    appBg.textContent = '应用背景'
    app.appendChild(appBg)
    const innerHost = document.createElement('div')
    innerHost.id = 'inner-host'
    const innerBg = document.createElement('button')
    innerBg.className = 'inner-bg'
    innerBg.textContent = '内层宿主背景'
    innerHost.appendChild(innerBg)
    app.appendChild(innerHost)
    document.body.appendChild(app)
    const outside = document.createElement('div')
    outside.id = 'outside-bg'
    document.body.appendChild(outside)

    const dialog = openDialog({
      props: { title: 'T14-nested', to: '#inner-host' },
    })
    await settle()

    const root = dialogRootByTitle('T14-nested')
    const panel = panelByTitle('T14-nested')
    const mask = maskByTitle('T14-nested')
    expect(root.parentElement).toBe(innerHost)
    expect(panel.closest('[inert]')).toBeNull()
    expect(mask.closest('[inert]')).toBeNull()
    expect(root.hasAttribute('inert')).toBe(false)
    expect(innerHost.hasAttribute('inert')).toBe(false)
    expect(app.hasAttribute('inert')).toBe(false)
    expect(panel.hasAttribute('inert')).toBe(false)
    expect(mask.hasAttribute('inert')).toBe(false)
    expect(outside.hasAttribute('inert')).toBe(true)
    expect(appBg.hasAttribute('inert')).toBe(true)
    expect(innerBg.hasAttribute('inert')).toBe(true)
    expect(appBg.hasAttribute('data-bz-inert-applied')).toBe(true)
    expect(innerBg.hasAttribute('data-bz-inert-applied')).toBe(true)

    await dialog.requestClose('programmatic')
    await settle()
    expect(outside.hasAttribute('inert')).toBe(false)
    expect(appBg.hasAttribute('inert')).toBe(false)
    expect(innerBg.hasAttribute('inert')).toBe(false)
    expect(document.querySelectorAll('[data-bz-inert-applied]')).toHaveLength(0)
  })

  it('T15 原有 inert 节点字面值保留且不记录：关闭后仍 inert="true"', async () => {
    const preset = document.createElement('div')
    preset.id = 'preset-inert'
    preset.setAttribute('inert', 'true')
    document.body.appendChild(preset)
    const presetEmpty = document.createElement('div')
    presetEmpty.id = 'preset-inert-empty'
    presetEmpty.setAttribute('inert', '')
    document.body.appendChild(presetEmpty)
    const normal = document.createElement('div')
    normal.id = 'normal-bg'
    document.body.appendChild(normal)

    const dialog = openDialog({ props: { title: 'T15' } })
    await settle()

    expect(preset.getAttribute('inert')).toBe('true')
    expect(preset.hasAttribute('data-bz-inert-applied')).toBe(false)
    expect(presetEmpty.getAttribute('inert')).toBe('')
    expect(presetEmpty.hasAttribute('data-bz-inert-applied')).toBe(false)
    expect(normal.hasAttribute('inert')).toBe(true)
    expect(normal.hasAttribute('data-bz-inert-applied')).toBe(true)
    expect(panelByTitle('T15').closest('[inert]')).toBeNull()

    await dialog.requestClose('programmatic')
    await settle()

    expect(preset.getAttribute('inert')).toBe('true')
    expect(preset.hasAttribute('data-bz-inert-applied')).toBe(false)
    expect(presetEmpty.getAttribute('inert')).toBe('')
    expect(presetEmpty.hasAttribute('data-bz-inert-applied')).toBe(false)
    expect(normal.hasAttribute('inert')).toBe(false)
    expect(normal.hasAttribute('data-bz-inert-applied')).toBe(false)
    expect(document.querySelectorAll('[data-bz-inert-applied]')).toHaveLength(0)
  })

  it('T17 TagsView 冲突模拟：外部直写 body.style.overflow 不改变 scrollLock 内部计数状态', async () => {
    const dialog = openDialog({ props: { title: 'T17' } })
    await settle()
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)
    expect(document.body.style.overflow).toBe('hidden')
    expect(document.body.getAttribute('data-bz-scroll-locked')).toBe('true')

    // 模拟 TagsView/index.vue:257 直写
    document.body.style.overflow = 'hidden'
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)
    expect(document.body.getAttribute('data-bz-scroll-locked')).toBe('true')

    // 模拟 TagsView/index.vue:269 直写
    document.body.style.overflow = ''
    expect(document.body.style.overflow).toBe('')
    expect(scrollLock.isLocked).toBe(true)
    expect(scrollLock.lockCount).toBe(1)
    expect(document.body.getAttribute('data-bz-scroll-locked')).toBe('true')

    await dialog.requestClose('programmatic')
    await settle()
    expect(scrollLock.isLocked).toBe(false)
    expect(scrollLock.lockCount).toBe(0)
    expect(document.body.getAttribute('data-bz-scroll-locked')).toBeNull()
    expect(document.body.style.overflow).toBe('')
  })
})
