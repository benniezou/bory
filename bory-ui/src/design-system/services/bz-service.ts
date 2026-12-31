/**
 * BZ 统一服务门面（T-22～T-25）
 * ---------------------------------------------------------------------------
 * 设计约束（与冻结口径一致）：
 * 1. 本层**不 import element-plus**，只定义契约；真实实现由应用启动层注入
 *    （见 src/plugins/bz-service-bridge.ts，值源是既有 `$modal`，不新建第三套）。
 * 2. 全部函数为「延迟绑定」：未注册适配器时调用会抛出可诊断错误，而不是静默无操作。
 * 3. `messageBox` 与 `confirm` 语义分离：前者取消 → resolve(false)，
 *    后者取消 → reject（与既有 `ElMessageBox.confirm` 语义一致），
 *    避免迁移既有 300 处调用点时静默改掉 cancel 分支。
 * 4. 提供 `resetBzServiceAdapter()`，避免模块级单例无法复位（热更新 / 测试隔离）。
 */

export type BzNotifyType = 'info' | 'success' | 'warning' | 'error'

/** 轻提示 / 通知共用载荷 */
export interface BzNotifyOptions {
  message: string
  title?: string
  duration?: number
  type?: BzNotifyType
}

/** 确认框载荷 */
export interface BzConfirmOptions {
  title: string
  message: string
  confirmText?: string
  cancelText?: string
  type?: BzNotifyType
}

/**
 * 遮罩句柄。
 * `setText` 可选：实现方若拿不到底层实例（如 `$modal.loading` 只存局部变量），
 * 允许不提供，调用方需自行判空——不做「关闭再打开」的假实现。
 */
export interface BzLoadingHandle {
  close: () => void
  setText?: (text: string) => void
}

export interface BzServiceAdapter {
  /** 轻提示：字符串按 info 处理 */
  message: (options: BzNotifyOptions | string) => void
  /** 通知（右上角） */
  notify: (options: BzNotifyOptions) => void
  /** 确认框：取消 → resolve(false) */
  messageBox: (options: BzConfirmOptions) => Promise<boolean>
  /** 确认框：取消 → reject（EP 兼容语义） */
  confirm: (options: BzConfirmOptions) => Promise<boolean>
  /** 全屏遮罩 */
  loading: (text?: string) => BzLoadingHandle
}

let activeAdapter: BzServiceAdapter | null = null

/** 注册（应用启动层调用一次；重复调用以最后一次为准） */
export function registerBzServiceAdapter(adapter: BzServiceAdapter): void {
  activeAdapter = adapter
}

/** 复位（测试隔离 / 热更新；不在业务代码调用） */
export function resetBzServiceAdapter(): void {
  activeAdapter = null
}

/** 当前适配器（供诊断面板只读查看） */
export function getBzServiceAdapter(): BzServiceAdapter | null {
  return activeAdapter
}

function requireAdapter(caller: string): BzServiceAdapter {
  if (!activeAdapter) {
    throw new Error(
      `[BZ] 服务门面未就绪：${caller}() 在 registerBzServiceAdapter 之前被调用。` +
        '应用启动层应已执行 installBzServiceBridge()。',
    )
  }
  return activeAdapter
}

export function bzMessage(options: BzNotifyOptions | string): void {
  requireAdapter('bzMessage').message(options)
}

export function bzNotify(options: BzNotifyOptions): void {
  requireAdapter('bzNotify').notify(options)
}

export function messageBox(options: BzConfirmOptions): Promise<boolean> {
  return requireAdapter('messageBox').messageBox(options)
}

export function confirm(options: BzConfirmOptions): Promise<boolean> {
  return requireAdapter('confirm').confirm(options)
}

export function loading(text?: string): BzLoadingHandle {
  return requireAdapter('loading').loading(text)
}

/** 供体检脚本使用：列出契约面（不含实现） */
export const BZ_SERVICE_METHODS = ['message', 'notify', 'messageBox', 'confirm', 'loading'] as const
