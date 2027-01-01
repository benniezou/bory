/**
 * BzImage · 图片展示契约（vitest + jsdom）
 * ---------------------------------------------------------------------------
 * 判据来源（node_modules/element-plus/es/components/image 实测回读，非记忆）：
 *  · image.vue.mjs：根 el-image > img.el-image__inner（fit 走 inline objectFit）；
 *    load/error 事件切换 hasLoad/hasError，error 时渲染 #error 插槽兜底；
 *    preview-src-list 非空时点击触发 viewer（EP 走 ElImageViewer 独立组件），
 *    preview-teleported 控制 Teleport to=body；z-index/scroll-container/lazy 为高级项。
 *  本批为收尾最小契约（实测仅 1 处：components/ImagePreview，用到 src/fit/
 *  preview-src-list/preview-teleported）：viewer 收敛为「蒙层 + 单图 + ×/Esc/点蒙层关闭」，
 *  未移植 lazy、#loading、多图切换、缩放旋转（登记于 migration-baseline el-image.note）。
 *  Teleport 桩必须用 TeleportStub：`teleport: true` 是通用占位桩，父组件重渲染会把
 *  槽内 viewer 卸载重挂，焦点与开关态断言会被抹成假红。
 */
import { describe, it, expect, beforeEach, afterEach } from 'vitest'
import { mount, enableAutoUnmount, TeleportStub } from '@vue/test-utils'
import BzImage from '../../src/components/Bz/BzImage/BzImage.vue'
import { initBzTestAppearance } from './bz-helpers'

enableAutoUnmount(afterEach)

/** 用 TeleportStub 而非 teleport:true，见头注释 */
const globalStubs = { stubs: { Teleport: TeleportStub } }

beforeEach(() => {
  initBzTestAppearance()
})

afterEach(() => {
  document.body.innerHTML = ''
})

const SRC_A = 'https://example.com/a.png'
const SRC_B = 'https://example.com/b.png'

function mountImage(props: Record<string, unknown> = {}, slots: Record<string, string> = {}) {
  return mount(BzImage, { props, slots, global: globalStubs, attachTo: document.body })
}

describe('BzImage', () => {
  it('渲染 img.bz-image__inner，src/alt 落位，fit 走 inline object-fit（EP 同构）', () => {
    const wrapper = mountImage({ src: SRC_A, alt: '物料图', fit: 'cover' })
    const img = wrapper.find('img.bz-image__inner')
    expect(img.exists()).toBe(true)
    expect(img.attributes('src')).toBe(SRC_A)
    expect(img.attributes('alt')).toBe('物料图')
    expect(img.attributes('style') ?? '').toContain('object-fit: cover')
  })

  it('加载失败：error 事件后 img 移除、渲染 __error 兜底（默认文案），并抛 error 事件', async () => {
    const wrapper = mountImage({ src: SRC_A })
    await wrapper.find('img.bz-image__inner').trigger('error')
    expect(wrapper.find('img.bz-image__inner').exists()).toBe(false)
    const errorBox = wrapper.find('.bz-image__error')
    expect(errorBox.exists()).toBe(true)
    expect(errorBox.text()).toBe('加载失败')
    expect(wrapper.emitted('error')).toHaveLength(1)
  })

  it('#error 插槽覆盖兜底文案（EP slot 语义）', async () => {
    const wrapper = mountImage({ src: SRC_A }, { error: '图纸缺失' })
    await wrapper.find('img.bz-image__inner').trigger('error')
    expect(wrapper.find('.bz-image__error').text()).toBe('图纸缺失')
  })

  it('src 变化重置错误态（EP watch(src)）', async () => {
    const wrapper = mountImage({ src: SRC_A })
    await wrapper.find('img.bz-image__inner').trigger('error')
    expect(wrapper.find('.bz-image__error').exists()).toBe(true)
    await wrapper.setProps({ src: SRC_B })
    expect(wrapper.find('img.bz-image__inner').exists()).toBe(true)
    expect(wrapper.find('.bz-image__error').exists()).toBe(false)
  })

  it('未传 preview-src-list：点击不打开预览，根不加 previewable 类', async () => {
    const wrapper = mountImage({ src: SRC_A })
    await wrapper.find('img.bz-image__inner').trigger('click')
    expect(wrapper.find('.bz-image__viewer').exists()).toBe(false)
    expect(wrapper.classes()).not.toContain('bz-image--previewable')
  })

  it('preview-src-list：点击开最小查看器（role=dialog），viewer-img 取列表命中项，抛 open', async () => {
    const wrapper = mountImage({ src: SRC_B, previewSrcList: [SRC_A, SRC_B], previewTeleported: true })
    expect(wrapper.classes()).toContain('bz-image--previewable')
    await wrapper.find('img.bz-image__inner').trigger('click')
    const viewer = wrapper.find('.bz-image__viewer')
    expect(viewer.exists()).toBe(true)
    expect(viewer.attributes('role')).toBe('dialog')
    expect(viewer.find('img.bz-image__viewer-img').attributes('src')).toBe(SRC_B)
    expect(wrapper.emitted('open')).toHaveLength(1)
    expect(wrapper.emitted('close')).toBeUndefined()
  })

  it('关闭路径三选一：× 按钮 / Esc / 蒙层自身点击，均抛 close', async () => {
    const wrapper = mountImage({ src: SRC_A, previewSrcList: [SRC_A] })
    await wrapper.find('img.bz-image__inner').trigger('click')
    let viewer = wrapper.find('.bz-image__viewer')
    await viewer.find('button.bz-image__viewer-close').trigger('click')
    expect(wrapper.find('.bz-image__viewer').exists()).toBe(false)
    expect(wrapper.emitted('close')).toHaveLength(1)

    await wrapper.find('img.bz-image__inner').trigger('click')
    viewer = wrapper.find('.bz-image__viewer')
    await viewer.trigger('keydown', { key: 'Escape' })
    expect(wrapper.find('.bz-image__viewer').exists()).toBe(false)

    await wrapper.find('img.bz-image__inner').trigger('click')
    viewer = wrapper.find('.bz-image__viewer')
    await viewer.trigger('click') // click.self：目标即 viewer 自身
    expect(wrapper.find('.bz-image__viewer').exists()).toBe(false)
    expect(wrapper.emitted('close')).toHaveLength(3)
  })

  it('preview-src-list 不含当前 src 时回退列表首图（EP initial-viewIndex 0 的最小等价）', async () => {
    const wrapper = mountImage({ src: 'https://example.com/other.png', previewSrcList: [SRC_A, SRC_B] })
    await wrapper.find('img.bz-image__inner').trigger('click')
    expect(wrapper.find('img.bz-image__viewer-img').attributes('src')).toBe(SRC_A)
  })
})
