/**
 * BzUpload · 原生上传控件契约（BZ-COMP3-UPLOAD · 从零落盘，零 Element Plus / 零新增依赖）
 * ---------------------------------------------------------------------------
 * EP 对齐清单的完整叙述（props 逐项 / 状态机 / 槽位 / expose）见 BzUpload.vue 头注释；
 * 本文件是 Props / Emits / 传输适配器形状的唯一契约源（public-api 门禁 A/B/D 依赖）。
 */

/** 列表形态（EP uploadListTypes 对齐；EP 3.0 起废弃 thumbnail-mode，本件不提供） */
export type BzUploadListType = 'text' | 'picture' | 'picture-card'

/** 文件状态机（EP UploadStatus 对齐：ready → uploading → success | fail） */
export type BzUploadStatus = 'ready' | 'uploading' | 'success' | 'fail'

/** 列表项（EP UploadFile 对齐；uid 由组件生成或用外部值，number 单型） */
export interface BzUploadFile {
  uid: number
  name: string
  status: BzUploadStatus
  /** 0..100 整数；ready/success 初始 0，uploading 由 onProgress 驱动 */
  percentage: number
  size?: number
  raw?: File
  url?: string
  response?: unknown
}

/** 进度事件（EP ProgressEvent 语义面：percent 为换算后的百分比） */
export interface BzUploadProgressEvent {
  percent: number
  loaded?: number
  total?: number
}

/** 附加表单数据：静态对象或以原始文件为参的（异步）工厂 */
export type BzUploadData =
  | Record<string, unknown>
  | ((file: File) => Record<string, unknown> | Promise<Record<string, unknown>>)

/**
 * 传输适配器入参（EP UploadRequestOptions 对齐）。
 * 组件与项目 HTTP 层解耦的关键切分：业务侧通过 httpRequest 注入带鉴权/进度的实现，
 * 组件本体不 import axios、不感知 DMS/后端响应结构（响应作为 unknown 原样回传）。
 */
export interface BzUploadRequestOptions {
  action: string
  method: string
  /** multipart 中文件字段名（props.name） */
  filename: string
  file: File
  data?: Record<string, unknown>
  headers?: Record<string, string>
  withCredentials?: boolean
  onProgress: (evt: BzUploadProgressEvent) => void
  onSuccess: (response: unknown) => void
  onError: (error: Error) => void
}

/**
 * 适配器返回句柄：
 *  · Promise → resolve 视为成功、reject 视为失败（EP 同款接线）；
 *  · 提供 abort() 的任意对象（含 XMLHttpRequest）→ 移除文件/显式 abort 时调用；
 *  · void → 不参与取消。
 */
export type BzUploadRequestHandle =
  | XMLHttpRequest
  | Promise<unknown>
  | { abort: () => void }
  | void

export type BzUploadRequest = (options: BzUploadRequestOptions) => BzUploadRequestHandle

/**
 * Props（命名走 EP 驼峰口径，模板内 kebab 自动映射）。
 * 注意：不提供 size prop（D17 单轴密度）——EP size 语义由 data-bz-density 三档承载。
 */
export interface BzUploadProps {
  /** 默认适配器直传地址；注入 httpRequest 时可仅作透传参数（EP 默认 "#"） */
  action?: string
  /** 默认适配器请求头（业务鉴权建议走 httpRequest 注入，而非在此拼 token） */
  headers?: Record<string, string>
  /** 默认适配器方法（EP 默认 post） */
  method?: string
  /** 随文件附带的表单字段 */
  data?: BzUploadData
  /** multipart 文件字段名（EP 默认 "file"） */
  name?: string
  /** 允许多选（默认只取首个） */
  multiple?: boolean
  /** 启用拖拽投放区 */
  drag?: boolean
  /** 默认适配器是否携带 cookie */
  withCredentials?: boolean
  /** 是否渲染文件列表 */
  showFileList?: boolean
  /** 原生 accept，仅前端提示；服务端必须再校验（见 BzUpload.vue 安全注释） */
  accept?: string
  /** v-model:file-list 双向列表 */
  fileList?: BzUploadFile[]
  /** 选择后是否立即上传（false 时停留 ready，submit() 手动发） */
  autoUpload?: boolean
  /** 列表形态 */
  listType?: BzUploadListType
  /** 注入的上传适配器；缺省用内置 XMLHttpRequest 直传（request.ts） */
  httpRequest?: BzUploadRequest
  /** 禁用（与祖先 BzForm/BzFormItem disabled 取并集） */
  disabled?: boolean
  /** 数量上限；超限整批触发 onExceed 且一个都不入列 */
  limit?: number
  /** 上传前钩子：false / reject 拦截（该文件不入列、不发请求） */
  beforeUpload?: (file: File) => boolean | Promise<boolean>
  /** 移除前钩子：false / reject 取消删除 */
  beforeRemove?: (file: BzUploadFile, fileList: BzUploadFile[]) => boolean | Promise<boolean>
  /** 入列/成功/失败后触发（EP：nextTick 时序对齐） */
  onChange?: (file: BzUploadFile, fileList: BzUploadFile[]) => void
  /** 移除成功后触发 */
  onRemove?: (file: BzUploadFile, fileList: BzUploadFile[]) => void
  /** 上传成功 */
  onSuccess?: (response: unknown, file: BzUploadFile, fileList: BzUploadFile[]) => void
  /** 上传失败（file.status 已置 fail 且 percentage 归位 0；EP 对齐：随后从列表除名） */
  onError?: (error: Error, file: BzUploadFile, fileList: BzUploadFile[]) => void
  /** 上传进度 */
  onProgress?: (evt: BzUploadProgressEvent, file: BzUploadFile, fileList: BzUploadFile[]) => void
  /** 超出 limit */
  onExceed?: (files: File[], fileList: BzUploadFile[]) => void
  /** 点击列表项文件名（EP on-preview 对齐；本件不做任何预览行为，纯回调） */
  onPreview?: (file: BzUploadFile) => void
}

/**
 * 事件契约（唯一出口）：仅 v-model:file-list 一条双向事件。
 * 其余交互刻意走 EP 同款 on-* props 回调而非 emits，保证迁移期
 * `<el-upload :on-success=...>` 与 `<BzUpload :on-success=...>` 一字之差可切换。
 */
export interface BzUploadEmits {
  (e: 'update:fileList', fileList: BzUploadFile[]): void
}

/** expose 面（EP ElUpload 实例方法对齐 + 句柄式 abort 扩展） */
export interface BzUploadExpose {
  /** 手动把一个 File 塞进列表（只入列不上传；EP 同款） */
  handleStart: (file: File) => BzUploadFile
  /** 移除文件（走 beforeRemove 门 + abort 在飞请求） */
  handleRemove: (file: BzUploadFile | File) => Promise<void>
  /** 上传全部 ready 态文件（auto-upload=false 的主用法） */
  submit: () => void
  /** 按状态清除列表，缺省清全部 */
  clearFiles: (states?: BzUploadStatus[]) => void
  /** 取消在飞请求（不传 = 全部） */
  abort: (file?: BzUploadFile | File) => void
}
