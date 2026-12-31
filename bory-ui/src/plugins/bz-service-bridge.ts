/**
 * BZ 服务门面 ↔ 既有 `$modal` 桥接
 * ---------------------------------------------------------------------------
 * 仓内已有门面 `src/plugins/modal.ts`（挂在 app.config.globalProperties.$modal，
 * 实测 1445 次 / 355 文件在用）。本文件把 BZ 服务门面**桥接**到它，而不是新建第三套：
 * 值源仍是 modal.ts，BZ 侧只增加一层可替换的契约。
 *
 * 注意：`$modal.loading()` 只保存局部 loadingInstance、未暴露实例，
 * 因此桥接不提供 `setText`（契约里是可选字段）——不做「关闭再打开」的假实现。
 */
import modal from './modal'
import {
  registerBzServiceAdapter,
  type BzConfirmOptions,
  type BzNotifyOptions,
  type BzNotifyType,
} from '../design-system/services/bz-service'

function emitMessage(options: BzNotifyOptions | string): void {
  if (typeof options === 'string') {
    modal.msg(options)
    return
  }
  const type: BzNotifyType = options.type ?? 'info'
  const text = options.title ? `${options.title}：${options.message}` : options.message
  if (type === 'success') modal.msgSuccess(text)
  else if (type === 'warning') modal.msgWarning(text)
  else if (type === 'error') modal.msgError(text)
  else modal.msg(text)
}

function emitNotify(options: BzNotifyOptions): void {
  const type: BzNotifyType = options.type ?? 'info'
  const text = options.title ? `${options.title}：${options.message}` : options.message
  if (type === 'success') modal.notifySuccess(text)
  else if (type === 'warning') modal.notifyWarning(text)
  else if (type === 'error') modal.notifyError(text)
  else modal.notify(text)
}

/** 取消 → resolve(false)：供新代码使用 */
async function confirmToBoolean(options: BzConfirmOptions): Promise<boolean> {
  try {
    await modal.confirm(options.message)
    return true
  } catch {
    return false
  }
}

/** 取消 → reject：与既有 `ElMessageBox.confirm` 语义一致，供存量调用点平移 */
async function confirmToReject(options: BzConfirmOptions): Promise<boolean> {
  await modal.confirm(options.message)
  return true
}

/** 应用启动层调用一次（$modal 已是全局单例，重复调用无副作用） */
export function installBzServiceBridge(): void {
  registerBzServiceAdapter({
    message: emitMessage,
    notify: emitNotify,
    messageBox: confirmToBoolean,
    confirm: confirmToReject,
    loading: (text?: string) => {
      modal.loading(text ?? '')
      return { close: () => modal.closeLoading() }
    },
  })
}
