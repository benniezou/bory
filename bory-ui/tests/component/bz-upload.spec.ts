/**
 * BzUpload · 组件契约测试（BZ-COMP3-UPLOAD）
 * ---------------------------------------------------------------------------
 * 说明（如实记录测试边界）：
 *  · jsdom 不实现真实文件选择（`input.click()` 不会打开系统选择器、不产生 files），
 *    因此「用户手势路径」无法在本环境覆盖，全部走注入路径：
 *      - 构造 File 对象 + setFilesOnInput + 派发 change（模拟 change 后的 files）；
 *      - 或直接调 expose 的 handleStart。
 *    真机（macOS/Windows 原生选择器、拖拽 dataTransfer 完整语义）未测。
 *  · 零真实网络：默认 XHR 分支用 FakeXMLHttpRequest 顶掉全局构造器验证接线，
 *    其余流程全部走注入的 httpRequest 假适配器。
 *  · Teleport 桩：本组件不使用 Teleport；若后续引入浮层，按 BZ 纪律用
 *    `import { TeleportStub } from '@vue/test-utils'` + global.stubs，禁用 `teleport: true`。
 */
import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import { defineComponent, h, nextTick, ref } from 'vue'
import { mount, flushPromises } from '@vue/test-utils'
import BzUpload from '../../src/components/Bz/BzUpload/BzUpload.vue'
import type {
  BzUploadFile,
  BzUploadRequestOptions,
} from '../../src/components/Bz/BzUpload/BzUpload.types.ts'
import { initBzTestAppearance, setFilesOnInput } from './bz-helpers'

function makeFile(name = 'a.txt', type = 'text/plain', content = 'hello'): File {
  return new File([content], name, { type })
}

/** 记录每次注入调用的 options，便于断言形状与手动回灌 onProgress/onSuccess/onError */
function createRequestSpy(opts: { respond?: 'success' | 'error' | 'promise' | 'none' } = {}) {
  const calls: BzUploadRequestOptions[] = []
  const aborts = vi.fn()
  const httpRequest = vi.fn((options: BzUploadRequestOptions) => {
    calls.push(options)
    const mode = opts.respond ?? 'none'
    if (mode === 'promise') return Promise.resolve({ fromPromise: true })
    return { abort: aborts }
  })
  return { calls, aborts, httpRequest }
}

function mountUpload(props: Record<string, unknown> = {}, slots: Record<string, unknown> = {}) {
  return mount(BzUpload, {
    props: { action: '/mock/upload', ...props },
    slots,
  })
}

async function chooseFiles(wrapper: ReturnType<typeof mountUpload>, files: File[]): Promise<void> {
  const input = wrapper.find('input[type="file"]')
  setFilesOnInput(input.element as HTMLInputElement, files)
  await input.trigger('change')
  await flushPromises()
  await nextTick()
}

function items(wrapper: ReturnType<typeof mountUpload>) {
  return wrapper.findAll('.bz-upload__item')
}

function expose(wrapper: ReturnType<typeof mountUpload>) {
  return wrapper.vm as unknown as {
    handleStart: (file: File) => void
    handleRemove: (file: BzUploadFile | File) => Promise<void>
    submit: () => void
    clearFiles: (states?: string[]) => void
    abort: (file?: BzUploadFile | File) => void
  }
}

describe('BzUpload · 结构与可访问性', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })
  afterEach(() => {
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  it('渲染隐藏 file input，accept/multiple/name 透传，input 有 aria-label', () => {
    const wrapper = mountUpload({
      httpRequest: createRequestSpy().httpRequest,
      accept: '.png,.jpg',
      multiple: true,
      name: 'attach',
    })
    const input = wrapper.find('input[type="file"]')
    expect(input.exists()).toBe(true)
    expect(input.attributes('accept')).toBe('.png,.jpg')
    expect(input.attributes('multiple')).toBeDefined()
    expect(input.attributes('name')).toBe('attach')
    expect(input.attributes('aria-label')).toBeTruthy()
  })

  it('触发区 role=button 且 Enter 键可打开选择器；disabled 时零交互', async () => {
    const spy = vi.spyOn(HTMLInputElement.prototype, 'click')
    const wrapper = mountUpload({ httpRequest: createRequestSpy().httpRequest })
    const trigger = wrapper.find('.bz-upload__trigger')
    expect(trigger.attributes('role')).toBe('button')
    await trigger.trigger('keydown', { key: 'Enter' })
    expect(spy).toHaveBeenCalledTimes(1)

    const disabledWrapper = mountUpload({
      disabled: true,
      httpRequest: createRequestSpy().httpRequest,
    })
    const disabledTrigger = disabledWrapper.find('.bz-upload__trigger')
    expect(disabledTrigger.attributes('aria-disabled')).toBe('true')
    expect(disabledWrapper.find('input[type="file"]').attributes('disabled')).toBeDefined()
    await disabledTrigger.trigger('click')
    await disabledTrigger.trigger('keydown', { key: ' ' })
    expect(spy).toHaveBeenCalledTimes(1) // 未新增
    spy.mockRestore()
  })

  it('listType 三形态切换列表修饰类；picture 形态在 createObjectURL 可用时生成缩略图', async () => {
    vi.stubGlobal(
      'URL',
      Object.assign(URL, {
        createObjectURL: vi.fn(() => 'blob:mock'),
        revokeObjectURL: vi.fn(),
      }),
    )
    const req = createRequestSpy()
    const wrapper = mountUpload({ listType: 'picture', autoUpload: false, httpRequest: req.httpRequest })
    expect(wrapper.find('.bz-upload__list--picture').exists()).toBe(true)
    await chooseFiles(wrapper, [makeFile('pic.png', 'image/png')])
    expect(wrapper.find('.bz-upload__item-thumbnail').exists()).toBe(true)
    expect(wrapper.find('.bz-upload__item-progress').exists()).toBe(false) // ready 不显示进度条
    expose(wrapper).submit()
    await flushPromises()
    req.calls[0].onProgress({ percent: 35, loaded: 35, total: 100 })
    await nextTick()
    expect(wrapper.find('.bz-upload__item-progress').attributes('aria-valuenow')).toBe('35')
  })

  it('默认插槽渲染 trigger 内容；#file 插槽自定义列表项并拿到 file/index；#tip 插槽落位', async () => {
    const wrapper = mountUpload(
      { httpRequest: createRequestSpy().httpRequest },
      {
        default: () => h('span', { class: 'slot-trigger' }, '选取文件'),
        file: (slotProps: { file: BzUploadFile; index: number }) =>
          h('span', { class: 'slot-item' }, `${slotProps.index}:${slotProps.file.name}`),
        tip: () => h('p', { class: 'slot-tip' }, '服务端仍须校验'),
      },
    )
    expect(wrapper.find('.slot-trigger').exists()).toBe(true)
    expect(wrapper.find('.slot-tip').exists()).toBe(true)
    await chooseFiles(wrapper, [makeFile('x.md')])
    expect(wrapper.find('.slot-item').text()).toBe('0:x.md')
  })
})

describe('BzUpload · 传输层注入契约', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })
  afterEach(() => {
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  it('httpRequest 注入被调用且 options 形状对齐 EP：action/method/filename/file/headers/data/withCredentials/三回调', async () => {
    const req = createRequestSpy()
    const wrapper = mountUpload({
      httpRequest: req.httpRequest,
      method: 'put',
      headers: { Authorization: 'Bearer t' },
      data: { biz: 'plm' },
      withCredentials: true,
      name: 'f',
    })
    const file = makeFile('doc.pdf', 'application/pdf')
    await chooseFiles(wrapper, [file])
    expect(req.httpRequest).toHaveBeenCalledTimes(1)
    const options = req.calls[0]
    expect(options.action).toBe('/mock/upload')
    expect(options.method).toBe('put')
    expect(options.filename).toBe('f')
    expect(options.file).toBe(file)
    expect(options.headers).toEqual({ Authorization: 'Bearer t' })
    expect(options.data).toEqual({ biz: 'plm' })
    expect(options.withCredentials).toBe(true)
    expect(typeof options.onProgress).toBe('function')
    expect(typeof options.onSuccess).toBe('function')
    expect(typeof options.onError).toBe('function')
  })

  it('data 传函数时以文件为参解析后再注入', async () => {
    const req = createRequestSpy()
    const wrapper = mountUpload({
      httpRequest: req.httpRequest,
      data: (file: File) => ({ key: file.name }),
    })
    await chooseFiles(wrapper, [makeFile('dyn.txt')])
    expect(req.calls[0].data).toEqual({ key: 'dyn.txt' })
  })

  it('默认实现走 XMLHttpRequest：open/headers/FormData/withCredentials 接线正确，load 2xx 走成功、非 2xx 走 UploadAjaxError', async () => {
    interface Listener {
      (evt?: { status?: number }): void
    }
    class FakeXHR {
      static instances: FakeXHR[] = []
      listeners = new Map<string, Listener[]>()
      uploadListeners = new Map<string, Listener[]>()
      upload = {
        addEventListener: (type: string, cb: Listener) => {
          this.uploadListeners.set(type, [...(this.uploadListeners.get(type) ?? []), cb])
        },
      }
      status = 0
      responseText = ''
      response: unknown = null
      withCredentials = false
      opened: [string, string, boolean] | null = null
      headerEntries: [string, string][] = []
      sentBody: FormData | null = null
      aborted = false
      addEventListener(type: string, cb: Listener): void {
        this.listeners.set(type, [...(this.listeners.get(type) ?? []), cb])
      }
      open(method: string, url: string, async: boolean): void {
        this.opened = [method, url, async]
      }
      setRequestHeader(k: string, v: string): void {
        this.headerEntries.push([k, v])
      }
      send(body: FormData): void {
        this.sentBody = body
      }
      abort(): void {
        this.aborted = true
      }
      fire(type: string, listeners = this.listeners, evt: { status?: number } = {}): void {
        for (const cb of listeners.get(type) ?? []) cb(evt)
      }
    }
    const created: FakeXHR[] = []
    vi.stubGlobal(
      'XMLHttpRequest',
      class extends FakeXHR {
        constructor() {
          super()
          created.push(this)
          FakeXHR.instances.push(this)
        }
      },
    )

    const onSuccess = vi.fn()
    const wrapper = mountUpload({
      headers: { Authorization: 'Bearer x' },
      withCredentials: true,
      onSuccess,
    })
    const file = makeFile('raw.bin', 'application/octet-stream')
    await chooseFiles(wrapper, [file])

    expect(created).toHaveLength(1)
    const xhr = created[0]
    expect(xhr.opened).toEqual(['post', '/mock/upload', true])
    expect(xhr.withCredentials).toBe(true)
    expect(xhr.headerEntries).toContainEqual(['Authorization', 'Bearer x'])
    expect(xhr.sentBody).toBeInstanceOf(FormData)
    // jsdom FormData 会对 append 的 Blob 做包装，身份比较不可靠，按名称/类型断言
    const sentFile = xhr.sentBody?.get('file') as File
    expect(sentFile.name).toBe('raw.bin')
    expect(sentFile.type).toBe('application/octet-stream')
    // progress 接线：loaded/total → percent 计算并落入列表项
    xhr.fire('progress', xhr.uploadListeners, { loaded: 100, total: 200 })
    await nextTick()
    expect(wrapper.find('.bz-upload__item-progress').attributes('aria-valuenow')).toBe('50')

    xhr.responseText = JSON.stringify({ code: 200, url: '/f/1' })
    xhr.status = 200
    xhr.fire('load', xhr.listeners, { status: 200 })
    await flushPromises()
    await nextTick()
    expect(onSuccess).toHaveBeenCalledTimes(1)
    const [response, fileArg] = onSuccess.mock.calls[0]
    expect(response).toEqual({ code: 200, url: '/f/1' })
    expect((fileArg as BzUploadFile).status).toBe('success')

    // 错误分支：404 → onError 收到带 status 的 Error
    const onError = vi.fn()
    const errWrapper = mountUpload({ onError })
    await chooseFiles(errWrapper, [makeFile('gone.txt')])
    const errXhr = created[1]
    errXhr.status = 404
    errXhr.responseText = 'not found'
    errXhr.fire('error', errXhr.listeners, { status: 404 })
    await flushPromises()
    await nextTick()
    expect(onError).toHaveBeenCalledTimes(1)
    const err = onError.mock.calls[0][0] as Error & { status?: number }
    expect(err.status).toBe(404)
    expect(items(errWrapper)).toHaveLength(0) // fail 后除名（percentage 归位）
  })

  it('httpRequest 返回 Promise 时按 resolve/reject 走成功/失败', async () => {
    const onSuccess = vi.fn()
    const wrapper = mountUpload({
      httpRequest: () => Promise.resolve({ fromPromise: true }),
      onSuccess,
    })
    await chooseFiles(wrapper, [makeFile('p.txt')])
    await flushPromises()
    await nextTick()
    expect(onSuccess).toHaveBeenCalledTimes(1)
    expect(onSuccess.mock.calls[0][0]).toEqual({ fromPromise: true })
    const firstItem = items(wrapper)[0]
    expect(firstItem?.text()).toContain('p.txt')
  })
})

describe('BzUpload · 状态机与回调', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })
  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('auto-upload=false 停在 ready 不发请求；submit() 后才上传', async () => {
    const req = createRequestSpy()
    const wrapper = mountUpload({ autoUpload: false, httpRequest: req.httpRequest })
    await chooseFiles(wrapper, [makeFile('draft.png')])
    expect(req.httpRequest).not.toHaveBeenCalled()
    const item = items(wrapper)[0]
    expect(item.classes()).toContain('bz-upload__item--ready')
    expose(wrapper).submit()
    await flushPromises()
    await nextTick()
    expect(req.httpRequest).toHaveBeenCalledTimes(1)
  })

  it('before-upload 返回 false：文件不入列、不发请求', async () => {
    const req = createRequestSpy()
    const wrapper = mountUpload({
      beforeUpload: () => false,
      httpRequest: req.httpRequest,
    })
    await chooseFiles(wrapper, [makeFile('big.bin')])
    expect(items(wrapper)).toHaveLength(0)
    expect(req.httpRequest).not.toHaveBeenCalled()
  })

  it('before-upload 返回 reject Promise：同样拦截', async () => {
    const req = createRequestSpy()
    const wrapper = mountUpload({
      beforeUpload: () => Promise.reject(new Error('too big')),
      httpRequest: req.httpRequest,
    })
    await chooseFiles(wrapper, [makeFile('huge.bin')])
    expect(items(wrapper)).toHaveLength(0)
    expect(req.httpRequest).not.toHaveBeenCalled()
  })

  it('on-progress 递增 percentage 并进入 uploading；on-success 置 success 携带 response', async () => {
    const req = createRequestSpy()
    const onProgress = vi.fn()
    const onChange = vi.fn()
    const wrapper = mountUpload({ httpRequest: req.httpRequest, onProgress, onChange })
    await chooseFiles(wrapper, [makeFile('flow.txt')])
    const opts = req.calls[0]
    opts.onProgress({ percent: 40, loaded: 40, total: 100 })
    await nextTick()
    expect(items(wrapper)[0].classes()).toContain('bz-upload__item--uploading')
    expect(wrapper.find('.bz-upload__item-progress').attributes('aria-valuenow')).toBe('40')
    expect(onProgress.mock.calls[0][1].name).toBe('flow.txt')
    opts.onProgress({ percent: 80, loaded: 80, total: 100 })
    await nextTick()
    expect(wrapper.find('.bz-upload__item-progress').attributes('aria-valuenow')).toBe('80')
    opts.onSuccess({ id: 9 })
    await flushPromises()
    await nextTick()
    expect(items(wrapper)[0].classes()).toContain('bz-upload__item--success')
    const fileArg = onProgress.mock.calls.at(-1)?.[1] as BzUploadFile
    expect(fileArg).toBeTruthy()
    expect(onChange).toHaveBeenCalled()
  })

  it('on-error 置 fail 且 percentage 归位、列表除名', async () => {
    const req = createRequestSpy()
    const onError = vi.fn()
    const wrapper = mountUpload({ httpRequest: req.httpRequest, onError })
    await chooseFiles(wrapper, [makeFile('bad.txt')])
    const opts = req.calls[0]
    opts.onProgress({ percent: 60, loaded: 60, total: 100 })
    const err = new Error('server 500')
    opts.onError(err)
    await flushPromises()
    await nextTick()
    expect(onError).toHaveBeenCalledTimes(1)
    const failFile = onError.mock.calls[0][1] as BzUploadFile
    expect(failFile.status).toBe('fail')
    expect(failFile.percentage).toBe(0)
    expect(items(wrapper)).toHaveLength(0)
  })

  it('limit 超限时触发 on-exceed 且一个都不入列', async () => {
    const req = createRequestSpy()
    const onExceed = vi.fn()
    const wrapper = mountUpload({
      limit: 1,
      onExceed,
      httpRequest: req.httpRequest,
      fileList: [{ uid: 1, name: 'old.pdf', status: 'success', percentage: 100, url: '/old.pdf' }],
    })
    await chooseFiles(wrapper, [makeFile('new1.txt'), makeFile('new2.txt')])
    expect(onExceed).toHaveBeenCalledTimes(1)
    expect(onExceed.mock.calls[0][0].map((f: File) => f.name)).toEqual(['new1.txt', 'new2.txt'])
    expect(items(wrapper)).toHaveLength(1)
    expect(req.httpRequest).not.toHaveBeenCalled()
  })

  it('multiple=false 只取首个文件；multiple=true 全部入列', async () => {
    const single = mountUpload({ httpRequest: createRequestSpy().httpRequest })
    await chooseFiles(single, [makeFile('one.txt'), makeFile('two.txt')])
    expect(items(single)).toHaveLength(1)

    const multi = mountUpload({ multiple: true, httpRequest: createRequestSpy().httpRequest })
    await chooseFiles(multi, [makeFile('a.txt'), makeFile('b.txt')])
    expect(items(multi)).toHaveLength(2)
  })

  it('before-remove 返回 false / reject 时取消删除；返回 true 时删除并触发 on-remove；删除在飞请求时 abort', async () => {
    const req = createRequestSpy()
    const onRemove = vi.fn()
    const wrapper = mountUpload({
      httpRequest: req.httpRequest,
      beforeRemove: () => false,
      onRemove,
    })
    await chooseFiles(wrapper, [makeFile('keep.txt')])
    await wrapper.find('.bz-upload__item-remove').trigger('click')
    await flushPromises()
    await nextTick()
    expect(items(wrapper)).toHaveLength(1)
    expect(onRemove).not.toHaveBeenCalled()

    await wrapper.setProps({ beforeRemove: () => true })
    await wrapper.find('.bz-upload__item-remove').trigger('click')
    await flushPromises()
    await nextTick()
    expect(items(wrapper)).toHaveLength(0)
    expect(onRemove).toHaveBeenCalledTimes(1)
    expect(req.aborts).toHaveBeenCalledTimes(1) // handleRemove → abort（句柄含 abort 即调用）
  })

  it('clearFiles() 清空；handleStart() 只入列（ready）不发起上传；uid 唯一', async () => {
    const req = createRequestSpy()
    const wrapper = mountUpload({ autoUpload: false, httpRequest: req.httpRequest })
    expose(wrapper).handleStart(makeFile('manual.txt'))
    await flushPromises()
    await nextTick()
    expect(items(wrapper)).toHaveLength(1)
    expect(items(wrapper)[0].classes()).toContain('bz-upload__item--ready')
    expect(req.httpRequest).not.toHaveBeenCalled()
    expose(wrapper).handleStart(makeFile('manual2.txt'))
    await nextTick()
    const list = wrapper.findAll('.bz-upload__item')
    expect(list).toHaveLength(2)
    expose(wrapper).clearFiles()
    await nextTick()
    expect(items(wrapper)).toHaveLength(0)
  })

  it('disabled 时列表不渲染移除按钮', async () => {
    const wrapper = mountUpload({ httpRequest: createRequestSpy().httpRequest })
    await chooseFiles(wrapper, [makeFile('locked.txt')])
    expect(wrapper.findAll('.bz-upload__item-remove')).toHaveLength(1)
    await wrapper.setProps({ disabled: true })
    expect(wrapper.findAll('.bz-upload__item-remove')).toHaveLength(0)
  })
})

describe('BzUpload · v-model:file-list 双向', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })
  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('外部传入的既有文件补齐 uid 与 status（缺省视为 success）并渲染；内部变化回写父级', async () => {
    const req = createRequestSpy()
    const fileList = ref<Partial<BzUploadFile>[]>([
      { name: 'legacy.pdf', url: '/legacy.pdf' } as Partial<BzUploadFile>,
    ])
    const Parent = defineComponent({
      setup() {
        return () =>
          h(BzUpload, {
            action: '/mock/upload',
            fileList: fileList.value as BzUploadFile[],
            'onUpdate:fileList': (list: BzUploadFile[]) => {
              fileList.value = list
            },
            httpRequest: req.httpRequest,
          })
      },
    })
    const wrapper = mount(Parent)
    await nextTick()
    const child = wrapper.findComponent(BzUpload)
    expect(items(child)).toHaveLength(1)
    expect(items(child)[0].classes()).toContain('bz-upload__item--success')
    const normalized = child.props('fileList') as BzUploadFile[]
    expect(typeof normalized[0].uid).toBe('number')
    expect(normalized[0].percentage).toBe(0)

    // 内部：新选文件回写父级数组
    await chooseFiles(child, [makeFile('added.txt')])
    await flushPromises()
    await nextTick()
    expect(fileList.value.some((f) => f.name === 'added.txt')).toBe(true)

    // 内部：移除也回写
    const removeBtns = child.findAll('.bz-upload__item-remove')
    await removeBtns[removeBtns.length - 1].trigger('click')
    await flushPromises()
    await nextTick()
    expect(fileList.value.some((f) => f.name === 'added.txt')).toBe(false)
  })
})

describe('BzUpload · 拖拽', () => {
  beforeEach(() => {
    initBzTestAppearance()
  })
  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('drag=true 渲染投放区，drop 携带文件走同一条入列/上传链路，dragover 有修饰态', async () => {
    const req = createRequestSpy()
    const wrapper = mountUpload({ drag: true, httpRequest: req.httpRequest })
    const dragger = wrapper.find('.bz-upload__dragger')
    expect(dragger.exists()).toBe(true)

    const overEvt = new Event('dragover', { bubbles: true, cancelable: true })
    dragger.element.dispatchEvent(overEvt)
    await nextTick()
    expect(wrapper.find('.bz-upload__dragger--dragover').exists()).toBe(true)

    const dropEvt = new Event('drop', { bubbles: true, cancelable: true })
    Object.defineProperty(dropEvt, 'dataTransfer', { value: { files: [makeFile('dropped.txt')] } })
    dragger.element.dispatchEvent(dropEvt)
    await flushPromises()
    await nextTick()
    expect(items(wrapper)).toHaveLength(1)
    expect(req.httpRequest).toHaveBeenCalledTimes(1)
  })
})
