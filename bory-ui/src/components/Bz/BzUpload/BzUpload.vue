<script setup lang="ts">
/**
 * BzUpload · 原生上传控件（BZ-COMP3-UPLOAD · 从零落盘）
 * ============================================================================
 * 零 Element Plus、零新增 npm 依赖；传输层与项目 HTTP 完全解耦（见下「传输层」）。
 *
 * 一、EP 对齐清单（逐条读 node_modules/element-plus/es/components/upload 源码抄录）
 * ----------------------------------------------------------------------------
 * 1. Props（本件 ← ElUpload，默认值对齐）：
 *    action("#") / list-type("text") / auto-upload(true) / file-list([]) / name("file")
 *    / drag(false) / with-credentials(false) / multiple(false) / accept("")
 *    / before-upload(NOOP 语义：false 或 reject → 拦截) / before-remove
 *    / on-change / on-remove / on-success / on-error / on-progress / on-exceed
 *    / show-file-list(true) / disabled(false) / limit(undefined)
 *    / headers / method("post") / data(对象或函数，函数以 rawFile 为参)
 *    / http-request(默认内置 XHR 直传，见 request.ts) / on-preview。
 *    EP `open-file-picker` 不存在（那是 antd 的 API）；程序化入列用 expose.handleStart，
 *    打开选择器用触发区点击/键盘 Enter/Space（EP upload-content 同款）。
 * 2. 状态机（EP UploadStatus 对齐）：ready → uploading → success | fail。
 *    · handleStart 入列 = ready（percentage 0）；auto-upload 时随即 upload()。
 *    · onProgress(evt) → status uploading、percentage = Math.round(evt.percent)
 *      （percent 由 loaded/total*100 换算，EP ajax.ts 同款）。
 *    · success → status success、response 原样挂到 file.response（不解包业务结构）；
 *      另把 percentage 收口 100（EP 不显式置值、依赖末次 progress=100；注入式适配器
 *      可能少发末次进度，本件保证 success 态进度可读）。
 *    · fail → EP use-handlers.handleError：status fail → removeFile 从列表除名
 *      → onError(err, file, fileList) → nextTick change。本件同序，另把
 *      file.percentage 归位 0（避免外部继续引用该 file 时残留半截进度）。
 * 3. uid：Date.now() + 进程内递增序号（EP genFileId 同款，见 request.ts）。
 * 4. v-model:file-list：内部与 props.fileList 双向（EP useVModel passive 同款）；
 *    外部注入的既有项补 uid、缺省 status 视为 success（EP watch 同款），
 *    本件额外补 percentage ??= 0（EP 留 undefined，此处保证 number 单型）。
 * 5. 槽位契约（EP 对齐）：
 *    · #trigger：自定义触发内容；缺省回落默认插槽（EP trigger→default 优先级同款）。
 *    · #file：{ file, index } 自定义列表项主体；移除按钮仍由组件渲染。
 *    · 默认插槽：触发内容兜底；#tip：底部提示（EP tip 槽同款）。
 * 6. Expose（EP 对齐 + 一处扩展）：clearFiles(states?) / handleStart(file) / submit()
 *    / handleRemove(file) / abort(file?)。扩展点：abort 对「提供 abort() 的任意句柄」
 *    生效（EP 仅对 XMLHttpRequest 实例生效），使注入式适配器也能被取消。
 * 7. 时序细节：onChange 在 nextTick 触发（EP emitChange 同款），批量选择时回调
 *    收到的是整批入列后的最终列表。
 *
 * 二、与 EP 的有意差异（评审可见）
 * ----------------------------------------------------------------------------
 *  · 不提供 size prop（D17 单轴密度）：EP size（large/default/small）语义由根容器
 *    data-bz-density（compact/standard/comfortable）经 --bz-comp-control-height 等
 *    密度令牌整体承载；业务无需也不得给本件传尺寸档。
 *  · 不提供 directory / crossorigin / thumbnail-mode：现网普查 0 用量（硬门禁：不为
 *    凑 API 造代码）。
 *  · before-upload 拦截的文件直接除名，不经过 before-remove / on-remove
 *    （EP 会借用 onRemove 通道——对「从未真正上传的文件」触发删除回调属语义污染）。
 *  · picture-card 形态下触发块渲染在列表下方（EP 是列表内尾卡）；DOM 顺序
 *    trigger→list→tip，picture 系列表以 order:-1 上移，视觉与 DOM 同序。
 *  · limit 判定与 EP 相同：整批拦截（list.length + files.length > limit → onExceed，
 *    一个不入列），不是截断到剩余名额。
 *
 * 三、真实调用点普查（口径 `($|[ >/])`，防跨行标签漏计；证据 2027-01-02 本树实测）
 * ----------------------------------------------------------------------------
 *  · `rg -o -e '<el-upload($|[ >/])' src | wc -l` → 17 处；
 *    `rg -l` 同口径 → 15 个文件（components/Editor、ImageUpload、FileUpload、
 *    ExcelImportDialog×2、material/plm MaterialDrawingDialog、gad/upload×2、
 *    pm/plm file、MoldFileDialog、userAvatar×2、FileAdminUploadDialog）。
 *  · 属性分布（`rg -U -o '<el-upload[\s\S]*?>'` 全量归一后计数，前列为高频）：
 *    action 13 · limit 12 · auto-upload 9 · show-file-list 8 · before-upload 8 ·
 *    file-list 7 · on-success 6 · headers 6 · disabled 6 · accept 6 · on-error 5 ·
 *    on-remove 4 · on-change 4 · on-progress 2 · on-exceed 2 · multiple 2 ·
 *    http-request 2 · data 2 · on-preview 1 · name 1 · list-type 1 · before-remove 1。
 *    （ref= 7 处为模板引用，不构成 prop 面。）
 *  · 高频面（action/limit/auto-upload/show-file-list/before-upload/file-list/on-success
 *    /headers/on-error）全部一等公民覆盖；低频面（list-type/name/on-preview/
 *    before-remove/http-request/data）同样在册。
 *
 * 四、迁移兼容与待裁定（只登记，不在组件内塞兼容逻辑）
 * ----------------------------------------------------------------------------
 *  · 业务旧件 src/components/FileUpload、src/components/ImageUpload 的 modelValue
 *    是「逗号分隔 URL 字符串」（内部 split(',') 转 {name,url} 数组，emit 时再拼回）。
 *    BzUpload 只收 BzUploadFile[]，**不做字符串兼容**；迁移时需在外层适配或
 *    统一改造业务绑定 —— 已列为待裁定项交主会话（附件 B 文件锁批次再动业务件）。
 *  · FileUpload 还叠加 fileType/fileSize 校验、$modal loading、Sortable 排序等
 *    业务语义，属调用点迁移批次范围，不属本基础件。
 *
 * 五、传输层解耦
 * ----------------------------------------------------------------------------
 *  · 默认实现 = 原生 XMLHttpRequest multipart 直传（request.ts；取 xhr.upload
 *    进度通道，EP 同为 XHR）。
 *  · 业务带鉴权上传通过 props.httpRequest 注入（options 形状见 BzUploadRequestOptions），
 *    组件不 import axios / 业务 api / DMS 接口，响应结构以 unknown 原样回传。
 *
 * 六、可访问性与安全
 * ----------------------------------------------------------------------------
 *  · 触发区 role=button + tabindex，Enter/Space 打开选择器（disabled 时不可交互）；
 *    文件 input 带 aria-label；进度条 role=progressbar + aria-valuenow；
 *    移除按钮为原生 button 且 aria-label「移除 <文件名>」；焦点环用高对比令牌
 *    （focus-visible 门禁）。
 *  · 文件名一律文本插值渲染（无 v-html）；accept 仅作前端提示属性下发给 input，
 *    拖拽/多选均可绕过它，服务端必须再校验类型与大小（业务侧兜底 before-upload）。
 *
 * 七、测试边界（如实声明）
 * ----------------------------------------------------------------------------
 *  · jsdom 无真实文件选择：spec 全部走「构造 File + 派发 change / handleStart」注入
 *    路径与注入式 httpRequest；原生选择器与拖拽 dataTransfer 完整语义真机未测。
 */
import { computed, nextTick, onBeforeUnmount, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnosticOnce, reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { useBzFormItemContext } from '../_internal/formContext.ts'
import type {
  BzUploadEmits,
  BzUploadFile,
  BzUploadProgressEvent,
  BzUploadProps,
  BzUploadRequestHandle,
  BzUploadRequestOptions,
  BzUploadStatus,
} from './BzUpload.types.ts'
import { bzAjaxUpload, genBzUploadFileId } from './request.ts'

defineOptions({ name: 'BzUpload', inheritAttrs: false })

const props = withDefaults(defineProps<BzUploadProps>(), {
  action: '#',
  headers: undefined,
  method: 'post',
  data: undefined,
  name: 'file',
  multiple: false,
  drag: false,
  withCredentials: false,
  showFileList: true,
  accept: '',
  fileList: () => [],
  autoUpload: true,
  listType: 'text',
  httpRequest: undefined,
  disabled: false,
  limit: undefined,
  beforeUpload: undefined,
  beforeRemove: undefined,
  onChange: undefined,
  onRemove: undefined,
  onSuccess: undefined,
  onError: undefined,
  onProgress: undefined,
  onExceed: undefined,
  onPreview: undefined,
})

const emit = defineEmits<BzUploadEmits>()

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const inputRef = ref<HTMLInputElement | null>(null)
const dragover = ref(false)

/** 禁用继承：props.disabled 与祖先 <BzForm disabled>/<BzFormItem> 上下文取并集 */
const formItem = useBzFormItemContext()
const effectiveDisabled = computed(() => props.disabled || (formItem?.disabled.value ?? false))
/** 错误/提示文案关联：BzFormItem 派生的 aria-describedby（同 BzSwitch 口径） */
const describedBy = computed(() => formItem?.describedBy.value)

/** uid → 在飞请求句柄（EP requests 对齐；移除/clearFiles 不清句柄，abort 才清，与 EP 同） */
const requests = new Map<number, BzUploadRequestHandle>()

type FileWithUid = File & { uid?: number }

function normalizeList(list: readonly BzUploadFile[]): BzUploadFile[] {
  const out = [...list]
  for (const f of out) {
    if (f.uid == null) f.uid = genBzUploadFileId()
    if (!f.status) f.status = 'success'
    if (f.percentage == null) f.percentage = 0
  }
  return out
}

/** 引用级同列表判定：仅当逐项对象引用一致才认为「不需要回填内部态」 */
function isSameRefList(a: readonly BzUploadFile[], b: readonly BzUploadFile[]): boolean {
  return a === b || (a.length === b.length && a.every((x, i) => x === b[i]))
}

const inner = ref<BzUploadFile[]>(normalizeList(props.fileList))

function writeFiles(next: BzUploadFile[]): void {
  inner.value = next
  emit('update:fileList', next)
}

watch(
  () => props.fileList,
  (list) => {
    const incoming = list ?? []
    if (isSameRefList(incoming, inner.value)) return
    inner.value = normalizeList(incoming)
  },
)

const isPicture = computed(() => props.listType === 'picture' || props.listType === 'picture-card')

function tryCreateObjectURL(file: File): string | undefined {
  if (typeof URL === 'undefined' || typeof URL.createObjectURL !== 'function') return undefined
  try {
    return URL.createObjectURL(file)
  } catch (err) {
    if (import.meta.env.DEV) {
      reportBzDiagnosticOnce(
        'upload-object-url-failed',
        `[BZ] BzUpload: URL.createObjectURL 失败（${String(err)}），缩略图缺省；不影响上传链路。`,
      )
    }
    return undefined
  }
}

function revokeFileObjectURL(file: BzUploadFile): void {
  if (file.url?.startsWith('blob:') && typeof URL !== 'undefined' && typeof URL.revokeObjectURL === 'function') {
    URL.revokeObjectURL(file.url)
  }
}

function getFile(rawFile: FileWithUid): BzUploadFile | undefined {
  return inner.value.find((f) => f.uid === rawFile.uid)
}

function emitChange(file: BzUploadFile): void {
  // EP emitChange 时序：nextTick 后回调，批量选择时 onChange 收到整批入列后的列表
  nextTick(() => props.onChange?.(file, inner.value))
}

/** EP use-handlers.handleStart：入列 ready；picture 系尝试生成对象 URL（只入列不上传） */
function handleStart(rawFile: File): BzUploadFile {
  const raw = rawFile as FileWithUid
  if (raw.uid == null) raw.uid = genBzUploadFileId()
  const uploadFile: BzUploadFile = {
    uid: raw.uid,
    name: raw.name,
    percentage: 0,
    status: 'ready',
    size: raw.size,
    raw: raw,
  }
  if (isPicture.value) {
    const url = tryCreateObjectURL(raw)
    if (url) uploadFile.url = url
  }
  writeFiles([...inner.value, uploadFile])
  emitChange(uploadFile)
  return uploadFile
}

/** EP upload-content.uploadFiles：limit 整批拦截 → multiple 截断 → 逐个入列（auto-upload 时随即发） */
function acceptFiles(files: File[]): void {
  if (files.length === 0) return
  if (props.limit && inner.value.length + files.length > props.limit) {
    props.onExceed?.(files, inner.value)
    return
  }
  const targets = props.multiple ? files : files.slice(0, 1)
  for (const file of targets) {
    const raw = file as FileWithUid
    raw.uid = genBzUploadFileId()
    const created = handleStart(raw)
    if (props.autoUpload) void runUpload(raw, created.uid)
  }
}

/** before-upload 拦截路径：直接除名（不经过 before-remove/on-remove，见头注释差异条目） */
function dropUnuploaded(raw: FileWithUid): void {
  const file = getFile(raw)
  if (!file) return
  writeFiles(inner.value.filter((f) => f.uid !== file.uid))
}

async function runUpload(raw: FileWithUid, uid: number): Promise<void> {
  if (inputRef.value) inputRef.value.value = ''
  if (props.beforeUpload) {
    let hookResult: boolean | unknown
    try {
      hookResult = await props.beforeUpload(raw)
    } catch {
      hookResult = false
    }
    if (hookResult === false) {
      dropUnuploaded(raw)
      return
    }
  }
  let resolvedData: Record<string, unknown> | undefined
  try {
    resolvedData = typeof props.data === 'function' ? await props.data(raw) : props.data
  } catch {
    dropUnuploaded(raw)
    return
  }
  const options: BzUploadRequestOptions = {
    action: props.action,
    method: props.method,
    filename: props.name,
    file: raw,
    data: resolvedData,
    headers: { ...(props.headers ?? {}) },
    withCredentials: props.withCredentials,
    onProgress: (evt) => handleProgress(evt, raw),
    onSuccess: (response) => {
      handleSuccess(response, raw)
      requests.delete(uid)
    },
    onError: (err) => {
      handleError(err, raw)
      requests.delete(uid)
    },
  }
  const request = (props.httpRequest ?? bzAjaxUpload)(options)
  requests.set(uid, request)
  if (request instanceof Promise) {
    request.then(options.onSuccess, (err: unknown) => options.onError(toError(err)))
  }
}

function toError(err: unknown): Error {
  return err instanceof Error ? err : new Error(String(err))
}

/** EP handleProgress 顺序：先回调 onProgress，再落状态（回调里读到的是上传前快照） */
function handleProgress(evt: BzUploadProgressEvent, raw: FileWithUid): void {
  const file = getFile(raw)
  if (!file) return
  props.onProgress?.(evt, file, inner.value)
  file.status = 'uploading'
  file.percentage = Math.round(evt.percent)
}

function handleSuccess(response: unknown, raw: FileWithUid): void {
  const file = getFile(raw)
  if (!file) return
  file.status = 'success'
  file.percentage = 100
  file.response = response
  props.onSuccess?.(response, file, inner.value)
  emitChange(file)
}

/** EP handleError：置 fail → 除名 → onError → change；差异：percentage 归位 0（见头注释） */
function handleError(err: Error, raw: FileWithUid): void {
  const file = getFile(raw)
  if (!file) return
  file.status = 'fail'
  file.percentage = 0
  writeFiles(inner.value.filter((f) => f.uid !== file.uid))
  props.onError?.(err, file, inner.value)
  emitChange(file)
}

function abortRequest(handle: BzUploadRequestHandle | undefined): void {
  if (!handle) return
  if (handle instanceof XMLHttpRequest || typeof (handle as { abort?: unknown }).abort === 'function') {
    ;(handle as { abort: () => void }).abort()
  }
}

/** EP upload.abort：不传 = 取消全部在飞请求 */
function abort(file?: BzUploadFile | File): void {
  let uid: number | undefined
  if (file) {
    uid = file instanceof File ? getFile(file as FileWithUid)?.uid : file.uid
    if (uid == null) return
  }
  for (const [key, handle] of [...requests.entries()]) {
    if (uid !== undefined && key !== uid) continue
    abortRequest(handle)
    requests.delete(key)
  }
}

async function handleRemove(fileArg: BzUploadFile | File): Promise<void> {
  const file = fileArg instanceof File ? getFile(fileArg as FileWithUid) : fileArg
  if (!file) return
  const doRemove = (target: BzUploadFile): void => {
    abort(target)
    writeFiles(inner.value.filter((f) => f.uid !== target.uid))
    props.onRemove?.(target, inner.value)
    revokeFileObjectURL(target)
  }
  if (props.beforeRemove) {
    let allowed = true
    try {
      allowed = (await props.beforeRemove(file, inner.value)) !== false
    } catch {
      allowed = false
    }
    if (!allowed) return
  }
  doRemove(file)
}

/** EP submit：只补发 ready 态（auto-upload=false 主用法） */
function submit(): void {
  for (const f of [...inner.value]) {
    if (f.status === 'ready' && f.raw) void runUpload(f.raw as FileWithUid, f.uid)
  }
}

function clearFiles(states: BzUploadStatus[] = ['ready', 'uploading', 'success', 'fail']): void {
  writeFiles(inner.value.filter((f) => !states.includes(f.status)))
}

/** EP watch(listType)：切到 picture 系时为缺 url 的既有项补对象 URL */
watch(isPicture, (picture) => {
  if (!picture) return
  writeFiles(
    inner.value.map((f) => {
      if (!f.url && f.raw) {
        const url = tryCreateObjectURL(f.raw)
        if (url) f.url = url
      }
      return f
    }),
  )
})

function onInputChange(evt: Event): void {
  const input = evt.target as HTMLInputElement
  if (!input.files) return
  acceptFiles(Array.from(input.files))
}

function openPicker(): void {
  if (effectiveDisabled.value || !inputRef.value) return
  inputRef.value.value = ''
  inputRef.value.click()
}

function onTriggerKeydown(evt: KeyboardEvent): void {
  if (evt.key !== 'Enter' && evt.key !== ' ') return
  evt.preventDefault()
  openPicker()
}

function onDrop(evt: DragEvent): void {
  if (effectiveDisabled.value) return
  dragover.value = false
  evt.stopPropagation()
  const files = evt.dataTransfer ? Array.from(evt.dataTransfer.files) : []
  acceptFiles(files)
}

const statusGlyph: Record<BzUploadStatus, string> = {
  ready: '',
  uploading: '',
  success: '✓',
  fail: '✕',
}

const statusText: Record<BzUploadStatus, string> = {
  ready: '待上传',
  uploading: '上传中',
  success: '上传成功',
  fail: '上传失败',
}

function progressWidth(file: BzUploadFile): string {
  return `${Math.min(100, Math.max(0, file.percentage))}%`
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
  if (import.meta.env.DEV && !props.httpRequest && !props.action) {
    reportBzDiagnosticOnce(
      'upload-missing-transport',
      '[BZ] BzUpload: 未设置 action 也未注入 httpRequest，上传必然失败；二选一。',
    )
  }
})

onBeforeUnmount(() => {
  abort()
  inner.value.forEach(revokeFileObjectURL)
})

defineExpose({
  /** 手动把一个 File 塞进列表（ready 态；不触发上传，EP 同款） */
  handleStart,
  /** 移除文件（beforeRemove 门 + 取消在飞请求） */
  handleRemove,
  /** 上传全部 ready 态文件 */
  submit,
  /** 按状态清除列表，缺省清全部 */
  clearFiles,
  /** 取消在飞请求（不传 = 全部） */
  abort,
})
</script>

<template>
  <div
    ref="rootRef"
    class="bz-upload"
    :class="{ 'bz-upload--disabled': effectiveDisabled }"
    v-bind="attrs"
  >
    <div
      class="bz-upload__trigger"
      :class="{ 'bz-upload__trigger--drag': drag }"
      :tabindex="effectiveDisabled ? undefined : 0"
      :aria-disabled="effectiveDisabled"
      :aria-describedby="describedBy"
      role="button"
      @click="openPicker"
      @keydown="onTriggerKeydown"
    >
      <div
        v-if="drag"
        class="bz-upload__dragger"
        :class="{ 'bz-upload__dragger--dragover': dragover }"
        @dragover.prevent="!effectiveDisabled && (dragover = true)"
        @dragleave.prevent="dragover = false"
        @drop.prevent="onDrop"
      >
        <slot v-if="$slots.trigger" name="trigger" />
        <slot v-else />
      </div>
      <template v-else>
        <slot v-if="$slots.trigger" name="trigger" />
        <slot v-else />
      </template>
      <input
        ref="inputRef"
        class="bz-upload__input"
        type="file"
        :name="name"
        :disabled="effectiveDisabled"
        :multiple="multiple"
        :accept="accept"
        aria-label="选择要上传的文件"
        @click.stop
        @change="onInputChange"
      />
    </div>

    <ul
      v-if="showFileList"
      class="bz-upload__list"
      :class="`bz-upload__list--${listType}`"
    >
      <li
        v-for="(file, index) in inner"
        :key="file.uid"
        class="bz-upload__item"
        :class="`bz-upload__item--${file.status}`"
      >
        <slot name="file" :file="file" :index="index">
          <img
            v-if="isPicture && file.url"
            class="bz-upload__item-thumbnail"
            :src="file.url"
            :alt="file.name"
          />
          <div class="bz-upload__item-info">
            <a
              class="bz-upload__item-name"
              :title="file.name"
              @click.prevent="onPreview?.(file)"
            >{{ file.name }}</a>
            <span
              v-if="file.status === 'uploading'"
              class="bz-upload__item-progress"
              role="progressbar"
              :aria-valuenow="file.percentage"
              aria-valuemin="0"
              aria-valuemax="100"
              :aria-label="`${file.name} ${statusText[file.status]}`"
            >
              <span class="bz-upload__item-progress-bar" :style="{ width: progressWidth(file) }" />
            </span>
          </div>
          <span v-if="statusGlyph[file.status]" class="bz-upload__item-status" aria-hidden="true">{{
            statusGlyph[file.status]
          }}</span>
        </slot>
        <span class="bz-upload__item-state" aria-live="polite">{{
          file.status === 'uploading' ? `${file.percentage}%` : statusText[file.status]
        }}</span>
        <button
          v-if="!effectiveDisabled"
          type="button"
          class="bz-upload__item-remove"
          :aria-label="`移除 ${file.name}`"
          @click="handleRemove(file)"
        >
          ×
        </button>
      </li>
    </ul>

    <div v-if="$slots.tip" class="bz-upload__tip">
      <slot name="tip" />
    </div>
  </div>
</template>

<style scoped>
.bz-upload {
  display: flex;
  flex-direction: column;
  gap: var(--bz-space-inline-xs);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  color: var(--bz-color-text-primary);
}

.bz-upload--disabled {
  opacity: var(--bz-comp-disabled-opacity);
  cursor: var(--bz-comp-disable-cursor);
}

/* ---------- 触发区 ---------- */
.bz-upload__trigger {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
  min-height: var(--bz-comp-control-height);
  border-radius: var(--bz-comp-control-radius);
  cursor: pointer;
  outline: none;
}

.bz-upload__trigger:focus-visible {
  outline: var(--bz-focus-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-upload__trigger--drag {
  display: block;
  width: 100%;
  cursor: default;
}

.bz-upload--disabled .bz-upload__trigger {
  cursor: var(--bz-comp-disable-cursor);
  pointer-events: none;
}

.bz-upload__dragger {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--bz-space-inline-xs);
  box-sizing: border-box;
  min-height: calc(var(--bz-comp-control-height) * 2.5);
  padding: var(--bz-space-inline-sm);
  border: var(--bz-border-width) dashed var(--bz-color-border-strong);
  border-radius: var(--bz-comp-control-radius);
  background: var(--bz-color-surface-subtle);
  color: var(--bz-color-text-secondary);
  transition:
    border-color var(--bz-duration-fast) ease,
    background-color var(--bz-duration-fast) ease;
}

.bz-upload__dragger--dragover {
  border-color: var(--bz-color-action-primary);
  background: var(--bz-color-action-soft);
  color: var(--bz-color-action-primary);
}

/* 原生 input 隐藏但保留可编程点击（display:none 下 .click() 仍打开选择器） */
.bz-upload__input {
  display: none;
}

/* ---------- 列表 ---------- */
.bz-upload__list {
  display: flex;
  flex-direction: column;
  gap: var(--bz-space-inline-xs);
  margin: 0;
  padding: 0;
  list-style: none;
}

/* picture 系：列表上移到触发区之前（EP 视觉顺序；DOM 保持 trigger→list→tip） */
.bz-upload__list--picture,
.bz-upload__list--picture-card {
  order: -1;
}

.bz-upload__list--picture-card {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(calc(var(--bz-comp-control-height-lg) * 2.5), 1fr));
  gap: var(--bz-space-inline-sm);
}

.bz-upload__item {
  display: flex;
  align-items: center;
  gap: var(--bz-space-inline-xs);
  box-sizing: border-box;
  padding: var(--bz-space-inline-xs) var(--bz-space-inline-sm);
  border-radius: var(--bz-radius-chip);
  transition: background-color var(--bz-duration-fast) ease;
}

.bz-upload__item--ready {
  color: var(--bz-color-text-secondary);
}

.bz-upload__item--uploading,
.bz-upload__item--success {
  color: var(--bz-color-text-primary);
}

.bz-upload__item--ready {
  background: var(--bz-color-tone-mute-bg);
}

.bz-upload__item--uploading {
  background: var(--bz-color-surface-hover);
}

/* success/fail 文本态弱化：状态由 __item-status 字形与色彩表达 */
.bz-upload__item--success .bz-upload__item-status {
  color: var(--bz-color-status-success);
}

.bz-upload__item--fail .bz-upload__item-status {
  color: var(--bz-color-status-danger);
}

.bz-upload__item-thumbnail {
  flex: 0 0 auto;
  width: calc(var(--bz-comp-control-height) * 1.25);
  height: calc(var(--bz-comp-control-height) * 1.25);
  object-fit: cover;
  border-radius: var(--bz-radius-chip);
}

.bz-upload__item-info {
  flex: 1 1 auto;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: var(--bz-space-inline-xs);
}

.bz-upload__item-name {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  color: var(--bz-color-text-primary);
  text-decoration: none;
  cursor: pointer;
}

.bz-upload__item-name:hover {
  color: var(--bz-color-action-primary);
}

.bz-upload__item-status {
  flex: 0 0 auto;
  font-variant-numeric: tabular-nums;
}

/* 无障碍状态播报位：视觉弱化，读屏侧 aria-live 报状态 */
.bz-upload__item-state {
  flex: 0 0 auto;
  font-size: var(--bz-font-size-xs);
  color: var(--bz-color-text-tertiary);
}

.bz-upload__item-progress {
  display: block;
  height: var(--bz-comp-progress-height);
  border-radius: var(--bz-radius-pill);
  background: var(--bz-color-surface-subtle);
  overflow: hidden;
}

.bz-upload__item-progress-bar {
  display: block;
  height: 100%;
  width: 0;
  border-radius: inherit;
  background: var(--bz-color-action-primary);
  transition: width var(--bz-duration-base) ease;
}

.bz-upload__item-remove {
  flex: 0 0 auto;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: var(--bz-comp-control-height-sm);
  height: var(--bz-comp-control-height-sm);
  padding: 0;
  border: none;
  border-radius: var(--bz-radius-chip);
  background: transparent;
  color: var(--bz-color-text-tertiary);
  font-size: var(--bz-font-size-lg);
  line-height: var(--bz-line-height-tight);
  cursor: pointer;
}

.bz-upload__item-remove:hover {
  color: var(--bz-color-status-danger);
}

.bz-upload__item-remove:focus-visible {
  outline: var(--bz-focus-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-upload__tip {
  font-size: var(--bz-font-size-sm);
  color: var(--bz-color-text-secondary);
}

/* picture-card：条目呈卡片状，缩略图铺满 */
.bz-upload__list--picture-card .bz-upload__item {
  position: relative;
  flex-direction: column;
  align-items: stretch;
  gap: var(--bz-space-inline-xs);
  padding: var(--bz-space-inline-xs);
  border: var(--bz-border-width) solid var(--bz-color-border-subtle);
  border-radius: var(--bz-radius-panel);
  background: var(--bz-color-surface-card);
}

.bz-upload__list--picture-card .bz-upload__item-thumbnail {
  width: 100%;
  height: auto;
  aspect-ratio: 1;
}

.bz-upload__list--picture-card .bz-upload__item-remove {
  position: absolute;
  top: var(--bz-space-inline-xs);
  right: var(--bz-space-inline-xs);
  width: var(--bz-comp-control-height-sm);
  height: var(--bz-comp-control-height-sm);
}

@media (prefers-reduced-motion: reduce) {
  .bz-upload__dragger,
  .bz-upload__item,
  .bz-upload__item-progress-bar {
    transition: none;
  }
}
</style>
