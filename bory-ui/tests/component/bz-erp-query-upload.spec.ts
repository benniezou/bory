import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import { defineComponent, h, nextTick, ref } from 'vue'
import { mount, enableAutoUnmount } from '@vue/test-utils'
import ErpQueryPanel from '../../src/components/BzErp/ErpQueryPanel/ErpQueryPanel.vue'
import ErpUpload from '../../src/components/BzErp/ErpUpload/ErpUpload.vue'
import type { ErpUploadFile, ErpUploadRequestContext } from '../../src/components/BzErp/ErpUpload/ErpUpload.types.ts'
import { initBzTestAppearance, flushUi, setFilesOnInput } from './bz-helpers'

enableAutoUnmount(afterEach)

function makeFile(name: string, type = 'text/plain', content = 'hello'): File {
  return new File([content], name, { type })
}

function inputEl(wrapper: ReturnType<typeof mount>): HTMLInputElement {
  return wrapper.find('.bz-erp-upload__input').element as HTMLInputElement
}

async function chooseFiles(wrapper: ReturnType<typeof mount>, files: File[]): Promise<void> {
  setFilesOnInput(inputEl(wrapper), files)
  await wrapper.find('.bz-erp-upload__input').trigger('change')
  await flushUi()
}

function dragEvent(type: string, files: File[] = []): { event: Event; dataTransfer: { files: File[]; dropEffect: string } } {
  const event = new Event(type, { bubbles: true, cancelable: true })
  const dataTransfer = { files, dropEffect: '' }
  Object.defineProperty(event, 'dataTransfer', { value: dataTransfer, configurable: true })
  return { event, dataTransfer }
}

function itemTexts(wrapper: ReturnType<typeof mount>): string[] {
  return wrapper.findAll('.bz-erp-upload__item').map((item) => item.text())
}

function lastModelFiles(wrapper: ReturnType<typeof mount>): ErpUploadFile[] {
  const emitted = wrapper.emitted('update:modelValue') as Array<[ErpUploadFile[]]> | undefined
  return emitted?.[emitted.length - 1]?.[0] ?? []
}

describe('ErpQueryPanel', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('默认渲染 form/title/基础条件格，advanced 插槽默认隐藏且 toggle 维护 aria-expanded/controls 与 expand-change', async () => {
    const wrapper = mount(ErpQueryPanel, {
      props: { title: '订单筛选', columns: 3 },
      slots: {
        default: () => h('div', { class: 'basic-field' }, '基础条件'),
        advanced: () => h('div', { class: 'adv-field' }, '高级条件'),
        actions: () => h('span', { class: 'action-slot' }, '导出'),
      },
    })
    const form = wrapper.find('form')
    expect(form.exists()).toBe(true)
    expect(form.attributes('novalidate')).toBeDefined()
    expect(wrapper.find('h2').text()).toBe('订单筛选')
    expect(wrapper.find('.bz-erp-query-panel__grid').classes()).toContain('bz-erp-query-panel__grid--3')
    expect(wrapper.find('.basic-field').text()).toBe('基础条件')
    expect(wrapper.find('.action-slot').text()).toBe('导出')

    const advanced = wrapper.find('.bz-erp-query-panel__advanced')
    expect(advanced.exists()).toBe(true)
    expect(advanced.attributes('data-columns')).toBe('3')
    expect(advanced.classes()).toContain('bz-erp-query-panel__grid--3')
    expect(advanced.attributes('style')).toContain('display: none')

    const toggle = wrapper.find('.bz-erp-query-panel__header button')
    expect(toggle.exists()).toBe(true)
    expect(toggle.attributes('aria-expanded')).toBe('false')
    expect(toggle.attributes('aria-controls')).toBe(advanced.attributes('id'))
    expect(toggle.text()).toContain('展开')
    expect(toggle.text()).toContain('▾')

    await toggle.trigger('click')
    expect(wrapper.emitted('expand-change')?.[0]).toEqual([true])
    expect(toggle.attributes('aria-expanded')).toBe('true')
    expect(toggle.text()).toContain('收起')
    expect(toggle.text()).toContain('▴')
    expect(advanced.attributes('style') ?? '').not.toContain('display: none')

    await toggle.trigger('click')
    expect(wrapper.emitted('expand-change')?.[1]).toEqual([false])
    expect(toggle.attributes('aria-expanded')).toBe('false')
    expect(advanced.attributes('style')).toContain('display: none')
  })

  it('defaultExpanded、自定义 advancedText、collapsible=false 与无 advanced 插槽', async () => {
    const expanded = mount(ErpQueryPanel, {
      props: { defaultExpanded: true, advancedText: '更多筛选' },
      slots: { advanced: () => h('span', '高级') },
    })
    const toggle = expanded.find('.bz-erp-query-panel__header button')
    expect(toggle.attributes('aria-expanded')).toBe('true')
    expect(toggle.text()).toContain('更多筛选')
    expect(toggle.text()).toContain('▴')
    expect(expanded.find('.bz-erp-query-panel__advanced').attributes('style') ?? '').not.toContain('display: none')
    await toggle.trigger('click')
    expect(expanded.emitted('expand-change')?.[0]).toEqual([false])
    expect(toggle.attributes('aria-expanded')).toBe('false')
    expect(toggle.text()).toContain('更多筛选')

    const notCollapsible = mount(ErpQueryPanel, {
      props: { collapsible: false, defaultExpanded: false },
      slots: { advanced: () => h('span', '始终显示') },
    })
    expect(notCollapsible.find('.bz-erp-query-panel__header button').exists()).toBe(false)
    const adv = notCollapsible.find('.bz-erp-query-panel__advanced')
    expect(adv.exists()).toBe(true)
    expect(adv.text()).toBe('始终显示')
    expect(adv.attributes('style') ?? '').not.toContain('display: none')

    const noAdvanced = mount(ErpQueryPanel, {
      slots: { default: () => h('span', '基础') },
    })
    expect(noAdvanced.find('.bz-erp-query-panel__header button').exists()).toBe(false)
    expect(noAdvanced.find('.bz-erp-query-panel__advanced').exists()).toBe(false)
  })

  it('提交/重置与 loading 防重；reset 仅 emit 不清空宿主状态，Host 监听后可清空', async () => {
    const direct = mount(ErpQueryPanel, {
      props: { title: '单据查询', searchText: '搜索', resetText: '清空', columns: 2 },
      attrs: { 'data-test': 'query-panel' },
      slots: { default: () => h('input', { class: 'plain-input', value: 'unchanged' }) },
    })
    expect(direct.find('[data-test="query-panel"]').exists()).toBe(true)
    expect(direct.find('.bz-erp-query-panel__grid').classes()).toContain('bz-erp-query-panel__grid--2')
    const buttons = direct.findAll('button')
    expect(buttons.map((button) => button.text().trim())).toEqual(['清空', '搜索'])
    expect(buttons[1].attributes('type')).toBe('submit')
    expect(buttons[1].classes()).toContain('bz-button--primary')
    expect(buttons[0].classes()).toContain('bz-button--secondary')

    await direct.find('form').trigger('submit')
    expect(direct.emitted('search')).toHaveLength(1)
    await buttons[0].trigger('click')
    expect(direct.emitted('reset')).toHaveLength(1)
    expect((direct.find('.plain-input').element as HTMLInputElement).value).toBe('unchanged')

    await direct.setProps({ loading: true })
    const loadingButtons = direct.findAll('button')
    expect(loadingButtons.every((button) => (button.element as HTMLButtonElement).disabled)).toBe(true)
    expect(loadingButtons[1].attributes('aria-busy')).toBe('true')
    expect(loadingButtons[1].attributes('aria-disabled')).toBe('true')
    await direct.find('form').trigger('submit')
    expect(direct.emitted('search')).toHaveLength(1)

    await direct.setProps({ loading: false })
    await direct.find('form').trigger('submit')
    expect(direct.emitted('search')).toHaveLength(2)

    const model = ref('ABC')
    const Host = defineComponent({
      setup() {
        return () =>
          h(
            ErpQueryPanel,
            {
              title: '条件表单',
              searchText: '查询',
              resetText: '重置',
              onReset: () => {
                model.value = ''
              },
            },
            {
              default: () =>
                h('input', {
                  class: 'host-input',
                  value: model.value,
                  onInput: (event: Event) => {
                    model.value = (event.target as HTMLInputElement).value
                  },
                }),
            },
          )
      },
    })
    const host = mount(Host)
    expect((host.find('.host-input').element as HTMLInputElement).value).toBe('ABC')
    await host.findAll('button')[0].trigger('click')
    await nextTick()
    expect((host.find('.host-input').element as HTMLInputElement).value).toBe('')
  })
})

describe('ErpUpload', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })

  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('结构、提示、点击/键盘打开文件选择、拖拽悬停与拖放、disabled 阻止交互', async () => {
    const wrapper = mount(ErpUpload, {
      props: {
        accept: '.txt,.png',
        multiple: true,
        maxCount: 3,
        maxSizeMb: 2,
        drag: true,
        autoUpload: false,
      },
      attrs: { 'data-test': 'upload-root' },
      attachTo: document.body,
    })
    expect(wrapper.attributes('data-test')).toBe('upload-root')
    const input = inputEl(wrapper)
    expect(input.type).toBe('file')
    expect(input.accept).toBe('.txt,.png')
    expect(input.multiple).toBe(true)
    expect(input.tabIndex).toBe(-1)
    expect(input.getAttribute('aria-hidden')).toBe('true')
    const dropzone = wrapper.find('.bz-erp-upload__dropzone')
    expect(dropzone.attributes('role')).toBe('button')
    expect(dropzone.attributes('tabindex')).toBe('0')
    expect(dropzone.attributes('aria-disabled')).toBe('false')
    expect(dropzone.text()).toContain('点击选择文件，或将文件拖拽到此处')
    expect(dropzone.text()).toContain('支持格式：.txt,.png；最多 3 个文件；单个文件不超过 2 MB')

    const clickSpy = vi.spyOn(input, 'click').mockImplementation(() => {})
    await dropzone.trigger('click')
    expect(clickSpy).toHaveBeenCalledTimes(1)
    const enter = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true })
    dropzone.element.dispatchEvent(enter)
    expect(enter.defaultPrevented).toBe(true)
    expect(clickSpy).toHaveBeenCalledTimes(2)
    const space = new KeyboardEvent('keydown', { key: ' ', bubbles: true, cancelable: true })
    dropzone.element.dispatchEvent(space)
    expect(space.defaultPrevented).toBe(true)
    expect(clickSpy).toHaveBeenCalledTimes(3)
    const other = new KeyboardEvent('keydown', { key: 'a', bubbles: true, cancelable: true })
    dropzone.element.dispatchEvent(other)
    expect(other.defaultPrevented).toBe(false)
    expect(clickSpy).toHaveBeenCalledTimes(3)

    const over = dragEvent('dragover')
    dropzone.element.dispatchEvent(over.event)
    await nextTick()
    expect(over.event.defaultPrevented).toBe(true)
    expect(over.dataTransfer.dropEffect).toBe('copy')
    expect(dropzone.classes()).toContain('bz-erp-upload__dropzone--dragging')
    dropzone.element.dispatchEvent(dragEvent('dragleave').event)
    await nextTick()
    expect(dropzone.classes()).not.toContain('bz-erp-upload__dropzone--dragging')

    const drop = dragEvent('drop', [makeFile('dropped.txt')])
    dropzone.element.dispatchEvent(drop.event)
    await nextTick()
    await flushUi()
    expect(drop.event.defaultPrevented).toBe(true)
    expect(wrapper.findAll('.bz-erp-upload__item')).toHaveLength(1)
    expect(itemTexts(wrapper)[0]).toContain('dropped.txt')
    expect(itemTexts(wrapper)[0]).toContain('待上传')

    await wrapper.setProps({ disabled: true })
    expect(dropzone.attributes('tabindex')).toBe('-1')
    expect(dropzone.attributes('aria-disabled')).toBe('true')
    expect(input.disabled).toBe(true)
    const disabledEnter = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true })
    dropzone.element.dispatchEvent(disabledEnter)
    expect(disabledEnter.defaultPrevented).toBe(false)
    expect(clickSpy).toHaveBeenCalledTimes(3)
    expect((wrapper.find('.bz-erp-upload__actions button').element as HTMLButtonElement).disabled).toBe(true)
  })

  it('drag=false 提示仅点击，不进入拖拽态且不处理拖放；空 drop 忽略；showFileList=false 隐藏列表', async () => {
    const wrapper = mount(ErpUpload, { props: { drag: false, autoUpload: false } })
    const dropzone = wrapper.find('.bz-erp-upload__dropzone')
    expect(dropzone.text()).toBe('点击选择文件')
    const over = dragEvent('dragover', [makeFile('a.txt')])
    dropzone.element.dispatchEvent(over.event)
    expect(over.event.defaultPrevented).toBe(false)
    expect(dropzone.classes()).not.toContain('bz-erp-upload__dropzone--dragging')
    const drop = dragEvent('drop', [makeFile('a.txt')])
    dropzone.element.dispatchEvent(drop.event)
    await flushUi()
    expect(drop.event.defaultPrevented).toBe(true)
    expect(wrapper.findAll('.bz-erp-upload__item')).toHaveLength(0)

    await chooseFiles(wrapper, [makeFile('b.txt')])
    expect(wrapper.findAll('.bz-erp-upload__item')).toHaveLength(1)
    await wrapper.setProps({ showFileList: false })
    expect(wrapper.find('.bz-erp-upload__list').exists()).toBe(false)
    await chooseFiles(wrapper, [makeFile('c.txt')])
    expect(wrapper.findAll('.bz-erp-upload__item')).toHaveLength(0)
    expect(lastModelFiles(wrapper).map((file) => file.name)).toEqual(['b.txt', 'c.txt'])
  })

  it('非 multiple 多选仅保留首个并提示；accept / maxSizeMb 拒绝项合并提示且不加入列表', async () => {
    const single = mount(ErpUpload, { props: { multiple: false, autoUpload: false } })
    await chooseFiles(single, [makeFile('a.txt'), makeFile('b.txt')])
    expect(itemTexts(single).map((text) => text.trim())).toHaveLength(1)
    expect(itemTexts(single)[0]).toContain('a.txt')
    expect(single.emitted('exceed')?.[0]?.[0]).toEqual([expect.objectContaining({ name: 'b.txt' })])
    expect(single.emitted('exceed')?.[0]?.[1]).toEqual([])
    const alert = single.find('.bz-erp-upload__alert')
    expect(alert.attributes('role')).toBe('alert')
    expect(alert.attributes('aria-live')).toBe('assertive')
    expect(alert.text()).toBe('一次只能选择一个文件')

    const multi = mount(ErpUpload, {
      props: { multiple: true, accept: '.txt', maxSizeMb: 1, autoUpload: false },
    })
    const big = makeFile('big.txt', 'text/plain', 'x'.repeat(1024 * 1024 + 1))
    const invalid = makeFile('bad.pdf', 'application/pdf')
    await chooseFiles(multi, [invalid, big, makeFile('ok.txt')])
    expect(multi.findAll('.bz-erp-upload__item')).toHaveLength(1)
    expect(itemTexts(multi)[0]).toContain('ok.txt')
    const rejectEvent = multi.emitted('exceed')?.[0]
    expect((rejectEvent?.[0] as File[]).map((file) => file.name)).toEqual(['bad.pdf', 'big.txt'])
    expect(rejectEvent?.[1]).toEqual([])
    expect(multi.find('.bz-erp-upload__alert').text()).toBe(
      '以下文件无法上传：bad.pdf、big.txt；不支持的文件类型（支持：.txt），文件大小超过 1 MB',
    )
    expect(lastModelFiles(multi).map((file) => file.name)).toEqual(['ok.txt'])
  })

  it('maxCount 超出拒绝并提示当前已有数量，不截断；多次选择追加', async () => {
    const wrapper = mount(ErpUpload, {
      props: { multiple: true, maxCount: 2, autoUpload: false },
    })
    await chooseFiles(wrapper, [makeFile('a.txt')])
    await chooseFiles(wrapper, [makeFile('b.txt'), makeFile('c.txt')])
    expect(wrapper.findAll('.bz-erp-upload__item')).toHaveLength(1)
    expect(wrapper.emitted('exceed')?.[0]?.[0]).toEqual([
      expect.objectContaining({ name: 'b.txt' }),
      expect.objectContaining({ name: 'c.txt' }),
    ])
    expect(wrapper.emitted('exceed')?.[0]?.[1]).toEqual([
      expect.objectContaining({ name: 'a.txt', status: 'ready' }),
    ])
    expect(wrapper.find('.bz-erp-upload__alert').text()).toBe('最多上传 2 个文件，当前已有 1 个')

    await chooseFiles(wrapper, [makeFile('b.txt')])
    expect(wrapper.findAll('.bz-erp-upload__item')).toHaveLength(2)
    await chooseFiles(wrapper, [makeFile('c.txt')])
    expect(wrapper.findAll('.bz-erp-upload__item')).toHaveLength(2)
    expect(wrapper.find('.bz-erp-upload__alert').text()).toBe('最多上传 2 个文件，当前已有 2 个')
    expect(lastModelFiles(wrapper).map((file) => file.name)).toEqual(['a.txt', 'b.txt'])
  })

  it('beforeUpload 异步过滤 false、Error 与字符串异常提示并继续处理其余文件', async () => {
    const calls: string[] = []
    const wrapper = mount(ErpUpload, {
      props: {
        multiple: true,
        autoUpload: false,
        beforeUpload: async (file, files) => {
          calls.push(`${file.name}:${files.length}`)
          if (file.name === 'block.txt') return false
          if (file.name === 'throw.txt') throw new Error('校验服务不可用')
          if (file.name === 'raw.txt') throw 'raw failure'
          return true
        },
      },
    })
    await chooseFiles(wrapper, [
      makeFile('ok1.txt'),
      makeFile('block.txt'),
      makeFile('throw.txt'),
      makeFile('raw.txt'),
      makeFile('ok2.txt'),
    ])
    expect(calls).toEqual([
      'ok1.txt:5',
      'block.txt:5',
      'throw.txt:5',
      'raw.txt:5',
      'ok2.txt:5',
    ])
    expect(lastModelFiles(wrapper).map((file) => file.name)).toEqual(['ok1.txt', 'ok2.txt'])
    expect(wrapper.find('.bz-erp-upload__alert').text()).toBe('上传前校验失败')
    expect(wrapper.findAll('.bz-erp-upload__item')).toHaveLength(2)

    const onlyError = mount(ErpUpload, {
      props: {
        autoUpload: false,
        beforeUpload: () => Promise.reject(new Error('禁止上传该文件')),
      },
    })
    await chooseFiles(onlyError, [makeFile('x.txt')])
    expect(onlyError.findAll('.bz-erp-upload__item')).toHaveLength(0)
    expect(onlyError.find('.bz-erp-upload__alert').text()).toBe('禁止上传该文件')
  })

  it('autoUpload 上传中展示进度、取消按钮，进度钳制 100，成功后链接与 success 事件', async () => {
    const resolvers: Array<(value: unknown) => void> = []
    const request = vi.fn((context: ErpUploadRequestContext) => {
      context.onProgress(40)
      context.onProgress(150)
      return new Promise((resolve) => resolvers.push(resolve))
    })
    const wrapper = mount(ErpUpload, {
      props: { autoUpload: true, request },
      attachTo: document.body,
    })
    await chooseFiles(wrapper, [makeFile('report.txt')])
    expect(request).toHaveBeenCalledTimes(1)
    const ctx = request.mock.calls[0][0]
    expect(ctx.file.name).toBe('report.txt')
    expect(ctx.signal.aborted).toBe(false)
    expect(typeof ctx.onProgress).toBe('function')

    let item = wrapper.find('.bz-erp-upload__item')
    expect(item.classes()).toContain('bz-erp-upload__item--uploading')
    const progress = item.find('[role="progressbar"]')
    expect(progress.attributes('aria-valuemin')).toBe('0')
    expect(progress.attributes('aria-valuemax')).toBe('100')
    expect(progress.attributes('aria-valuenow')).toBe('100')
    expect(progress.attributes('aria-label')).toBe('report.txt 上传进度')
    expect(item.find('.bz-erp-upload__progress-bar').attributes('style')).toContain('width: 100%')
    expect(item.text()).toContain('100%')
    expect(item.find('[aria-label="取消上传 report.txt"]').exists()).toBe(true)
    expect(lastModelFiles(wrapper)[0].status).toBe('uploading')
    expect(lastModelFiles(wrapper)[0].progress).toBe(100)

    const response = { url: 'https://cdn.example/report.txt', id: 'f-1' }
    resolvers[0](response)
    await flushUi()
    item = wrapper.find('.bz-erp-upload__item')
    expect(item.classes()).toContain('bz-erp-upload__item--success')
    expect(item.text()).toContain('已上传')
    expect(item.find('[role="progressbar"]').exists()).toBe(false)
    const link = item.find('.bz-erp-upload__file-link')
    expect(link.attributes('href')).toBe(response.url)
    expect(link.attributes('target')).toBe('_blank')
    expect(link.attributes('rel')).toBe('noopener noreferrer')
    expect(link.text()).toBe('report.txt')
    const success = wrapper.emitted('success')?.[0]
    expect(success?.[1]).toBe(response)
    expect(success?.[0]).toMatchObject({
      name: 'report.txt',
      status: 'success',
      progress: 100,
      url: response.url,
      response,
    })
    expect(wrapper.emitted('error')).toBeUndefined()
    expect(lastModelFiles(wrapper)[0]).toMatchObject({ status: 'success', url: response.url })
  })

  it('request 抛错/字符串拒绝/对象拒绝的 error 文案与 error 事件；无 request 时报错', async () => {
    const wrapper = mount(ErpUpload, {
      props: {
        multiple: true,
        autoUpload: true,
        errorText: '兜底错误',
        request: (context: ErpUploadRequestContext) => {
          if (context.file.name === 'throw.txt') return Promise.reject(new Error('网关超时'))
          if (context.file.name === 'str.txt') return Promise.reject('拒绝字符串')
          return Promise.reject({})
        },
      },
    })
    await chooseFiles(wrapper, [
      makeFile('throw.txt'),
      makeFile('str.txt'),
      makeFile('obj.txt'),
    ])
    const items = wrapper.findAll('.bz-erp-upload__item')
    expect(items).toHaveLength(3)
    expect(items.every((item) => item.classes().includes('bz-erp-upload__item--error'))).toBe(true)
    expect(items.map((item) => item.find('.bz-erp-upload__file-error').text())).toEqual([
      '网关超时',
      '拒绝字符串',
      '兜底错误',
    ])
    for (const item of items) {
      const errorEl = item.find('.bz-erp-upload__file-error')
      expect(errorEl.attributes('role')).toBe('alert')
      expect(errorEl.attributes('aria-live')).toBe('assertive')
      expect(item.find('[aria-label^="取消上传"]').exists()).toBe(false)
    }
    const errors = wrapper.emitted('error') ?? []
    expect(errors).toHaveLength(3)
    expect(errors.map((entry) => (entry[0] as ErpUploadFile).error)).toEqual([
      '网关超时',
      '拒绝字符串',
      '兜底错误',
    ])
    expect(lastModelFiles(wrapper).map((file) => file.status)).toEqual(['error', 'error', 'error'])

    const noRequest = mount(ErpUpload, { props: { autoUpload: true } })
    await chooseFiles(noRequest, [makeFile('a.txt')])
    expect(noRequest.find('.bz-erp-upload__file-error').text()).toBe('未配置上传请求，无法上传')
    expect(noRequest.emitted('error')).toHaveLength(1)
  })

  it('上传中点击取消或 expose.abort() 中止请求、标记已取消且后续 settle 不重复触发 success/error', async () => {
    let context: ErpUploadRequestContext | undefined
    let resolveRequest: ((value: unknown) => void) | undefined
    const request = vi.fn((ctx: ErpUploadRequestContext) => {
      context = ctx
      return new Promise((resolve) => {
        resolveRequest = resolve
      })
    })
    const wrapper = mount(ErpUpload, { props: { autoUpload: true, request } })
    await chooseFiles(wrapper, [makeFile('slow.txt')])
    expect(wrapper.find('.bz-erp-upload__item--uploading').exists()).toBe(true)

    await wrapper.find('[aria-label="取消上传 slow.txt"]').trigger('click')
    await flushUi()
    expect(context?.signal.aborted).toBe(true)
    expect(wrapper.find('.bz-erp-upload__item').classes()).toContain('bz-erp-upload__item--error')
    expect(wrapper.find('.bz-erp-upload__file-error').text()).toBe('已取消上传')
    expect(wrapper.emitted('error')).toHaveLength(1)
    const cancelError = wrapper.emitted('error')?.[0]?.[1]
    expect(cancelError).toBeInstanceOf(Error)
    expect((cancelError as Error).message).toBe('已取消上传')
    expect(lastModelFiles(wrapper)[0]).toMatchObject({ status: 'error', error: '已取消上传' })

    resolveRequest?.({ url: 'https://cdn.example/late.txt' })
    await flushUi()
    expect(wrapper.emitted('success')).toBeUndefined()
    expect(wrapper.emitted('error')).toHaveLength(1)
    expect(wrapper.find('.bz-erp-upload__item').classes()).toContain('bz-erp-upload__item--error')

    const contexts: ErpUploadRequestContext[] = []
    const multi = mount(ErpUpload, {
      props: {
        multiple: true,
        autoUpload: true,
        request: (ctx: ErpUploadRequestContext) => {
          contexts.push(ctx)
          return new Promise(() => {})
        },
      },
    })
    await chooseFiles(multi, [makeFile('a.txt'), makeFile('b.txt')])
    expect(contexts).toHaveLength(2)
    ;(multi.vm as unknown as { abort: () => void }).abort()
    await flushUi()
    expect(contexts.every((ctx) => ctx.signal.aborted)).toBe(true)
    expect(multi.emitted('error')).toHaveLength(2)
    expect(multi.findAll('.bz-erp-upload__item--error')).toHaveLength(2)
  })

  it('beforeRemove 返回 false / 抛错阻止移除并提示，允许后移除并更新 model 与 remove 事件', async () => {
    const beforeRemove = vi.fn(async (file: ErpUploadFile) => {
      if (file.name === 'keep.txt') return false
      if (file.name === 'throw.txt') throw new Error('不可删除')
      if (file.name === 'raw.txt') throw 'raw failure'
      return true
    })
    const wrapper = mount(ErpUpload, {
      props: { multiple: true, autoUpload: false, beforeRemove },
    })
    await chooseFiles(wrapper, [
      makeFile('keep.txt'),
      makeFile('throw.txt'),
      makeFile('raw.txt'),
      makeFile('gone.txt'),
    ])
    expect(wrapper.findAll('.bz-erp-upload__item')).toHaveLength(4)

    await wrapper.find('[aria-label="移除 keep.txt"]').trigger('click')
    await flushUi()
    expect(wrapper.findAll('.bz-erp-upload__item')).toHaveLength(4)
    expect(wrapper.emitted('remove')).toBeUndefined()

    await wrapper.find('[aria-label="移除 throw.txt"]').trigger('click')
    await flushUi()
    expect(wrapper.findAll('.bz-erp-upload__item')).toHaveLength(4)
    expect(wrapper.find('.bz-erp-upload__alert').text()).toBe('不可删除')
    expect(wrapper.emitted('remove')).toBeUndefined()

    await wrapper.find('[aria-label="移除 raw.txt"]').trigger('click')
    await flushUi()
    expect(wrapper.findAll('.bz-erp-upload__item')).toHaveLength(4)
    expect(wrapper.find('.bz-erp-upload__alert').text()).toBe('移除前校验失败')

    await wrapper.find('[aria-label="移除 gone.txt"]').trigger('click')
    await flushUi()
    expect(beforeRemove).toHaveBeenCalledTimes(4)
    expect(wrapper.findAll('.bz-erp-upload__item')).toHaveLength(3)
    expect(itemTexts(wrapper).some((text) => text.includes('gone.txt'))).toBe(false)
    expect(wrapper.emitted('remove')).toHaveLength(1)
    expect(wrapper.emitted('remove')?.[0]?.[0]).toMatchObject({ name: 'gone.txt', status: 'ready' })
    expect(lastModelFiles(wrapper).map((file) => file.name)).toEqual([
      'keep.txt',
      'throw.txt',
      'raw.txt',
    ])
  })

  it('受控 modelValue 初始渲染成功文件链接与状态；外部替换更新列表', async () => {
    const wrapper = mount(ErpUpload, {
      props: {
        modelValue: [
          {
            uid: 'u1',
            name: '已有文件.txt',
            status: 'success',
            progress: 100,
            url: 'https://files.example/1.txt',
          },
          {
            uid: 'u2',
            name: '旧文件.txt',
            status: 'error',
            error: '上传失败',
          },
        ],
      },
    })
    expect(wrapper.find('.bz-erp-upload__list').attributes('aria-live')).toBe('polite')
    const first = wrapper.findAll('.bz-erp-upload__item')[0]
    expect(first.find('.bz-erp-upload__file-link').attributes('href')).toBe('https://files.example/1.txt')
    expect(first.text()).toContain('已上传')
    expect(wrapper.findAll('.bz-erp-upload__item')[1].text()).toContain('上传失败')
    expect(wrapper.emitted('update:modelValue')).toBeUndefined()

    await wrapper.setProps({
      modelValue: [{ uid: 'u3', name: '替换文件.txt', status: 'ready' }],
    })
    expect(itemTexts(wrapper)).toHaveLength(1)
    expect(itemTexts(wrapper)[0]).toContain('替换文件.txt')
    expect(itemTexts(wrapper)[0]).toContain('待上传')
  })
})
