/**
 * BZ 原生服务适配器（BZ-COMP/message 批次）
 * ---------------------------------------------------------------------------
 * 实现 T-22 门面 `BzServiceAdapter` 的全部五方法，底层是本批次的四个原生组件
 * （BzMessage / BzNotification / BzMessageBox / BzLoading），零第三方 UI 依赖。
 *
 * 与既有桥接层（bz-service-bridge，值源 $modal）并存：
 *  - 本文件不做默认注册，切换发生在应用启动层，按批次把
 *    `registerBzServiceAdapter(bzNativeServiceAdapter)` 替换旧注册即可；
 *  - 门面语义与 bz-service.test.ts 锁定的口径一致：
 *    messageBox 取消 → resolve(false)；confirm 取消 → reject；
 *    loading 句柄的 setText 为真实同实例更新。
 *
 * 可选扩展（不进入 BzServiceAdapter 契约、待裁决后转正）：
 *  - prompt：输入框，确认 → resolve({value})，取消 → reject（对齐既有 30 处 prompt 用法）；
 *  - closeAll：关闭全部轻提示（对齐既有 closeAll 的 2 处调用）。
 * 两者以 `BzNativeServiceAdapter extends BzServiceAdapter` 出现，
 * 既有适配器不需要实现，门面既有 5 方法签名零改动。
 */
import type { BzConfirmOptions, BzLoadingHandle, BzNotifyOptions, BzServiceAdapter } from './bz-service.ts'
import { registerBzServiceAdapter } from './bz-service.ts'
import { showBzMessage, closeAllBzMessages } from '../../components/Bz/BzMessage/index.ts'
import { showBzNotification } from '../../components/Bz/BzNotification/index.ts'
import {
  openBzMessageBox,
  openBzConfirm,
  openBzPrompt,
  type BzMessageBoxPromptResult,
} from '../../components/Bz/BzMessageBox/index.ts'
import { openBzLoading } from '../../components/Bz/BzLoading/index.ts'

/** prompt 载荷：确认框字段 + 输入框字段（对齐既有业务用法集合） */
export interface BzNativePromptOptions extends BzConfirmOptions {
  inputPlaceholder?: string
  inputValue?: string
  inputType?: 'text' | 'textarea'
  inputPattern?: RegExp
  inputErrorMessage?: string
  inputValidator?: (value: string) => boolean | string
}

export type BzNativePromptResult = BzMessageBoxPromptResult

/** 原生适配器类型 = 门面契约 + 两个待转正的可选能力 */
export interface BzNativeServiceAdapter extends BzServiceAdapter {
  prompt: (options: BzNativePromptOptions) => Promise<BzNativePromptResult>
  closeAll: () => void
}

export const bzNativeServiceAdapter: BzNativeServiceAdapter = {
  message: (options: BzNotifyOptions | string): void => {
    if (typeof options === 'string') {
      showBzMessage({ message: options })
      return
    }
    showBzMessage({ message: options.message, type: options.type, duration: options.duration })
  },

  notify: (options: BzNotifyOptions): void => {
    showBzNotification({
      message: options.message,
      title: options.title,
      type: options.type,
      duration: options.duration,
    })
  },

  /** 门面 messageBox 语义：取消 → resolve(false) */
  messageBox: (options: BzConfirmOptions): Promise<boolean> =>
    openBzMessageBox({
      title: options.title,
      message: options.message,
      type: options.type,
      confirmText: options.confirmText,
      cancelText: options.cancelText,
    }),

  /** 门面 confirm 语义：取消 → reject（Error('cancel:<reason>')） */
  confirm: (options: BzConfirmOptions): Promise<boolean> =>
    openBzConfirm({
      title: options.title,
      message: options.message,
      type: options.type,
      confirmText: options.confirmText,
      cancelText: options.cancelText,
    }),

  /** 返回带真实 setText 的句柄（BzLoadingHandle 的 setText 在此为必有成员） */
  loading: (text?: string): BzLoadingHandle => openBzLoading(text),

  /** 可选能力：输入框（确认 → resolve({value})；取消 → reject） */
  prompt: (options: BzNativePromptOptions): Promise<BzNativePromptResult> => openBzPrompt(options),

  /** 可选能力：关闭全部轻提示 */
  closeAll: (): void => closeAllBzMessages(),
}

/**
 * 便捷注册（切换动作本身）：在应用启动层调用即接管门面；
 * 回滚 = 重新注册旧适配器（registerBzServiceAdapter(bridgeAdapter)）。
 */
export function registerBzNativeServiceAdapter(): void {
  registerBzServiceAdapter(bzNativeServiceAdapter)
}
