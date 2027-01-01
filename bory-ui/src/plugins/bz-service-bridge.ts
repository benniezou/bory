/**
 * BZ 服务门面 ↔ BZ 原生实现 / 既有 `$modal` 桥接
 * ---------------------------------------------------------------------------
 * 仓内已有门面 `src/plugins/modal.ts`（挂在 app.config.globalProperties.$modal，
 * 实测 1445 次 / 355 文件在用）。本文件曾把 BZ 服务门面桥接到它（值源仍是 modal.ts）。
 *
 * 2027-01-01 批准动作②落地：默认注册切到 BZ 原生适配器（BzMessage / BzNotification /
 * BzMessageBox / BzLoading 四件套，见 design-system/services/bz-native-service-adapter.ts）。
 * 切换前提是该批组件在集成树四通道验绿（node 门禁 / vitest / vue-tsc / contract-gaps）。
 * 桥接适配器整体保留为**回滚路径**：`installBzServiceBridge('bridge')` 一行退回旧行为，
 * `$modal` 本身不受影响（1445 处存量调用仍走 modal.ts）。
 *
 * 注意：`$modal.loading()` 只保存局部 loadingInstance、未暴露实例，
 * 因此桥接不提供 `setText`（契约里是可选字段）——不做「关闭再打开」的假实现。
 */
import modal from './modal'
import { registerBzNativeServiceAdapter } from '../design-system/services/bz-native-service-adapter'
import {
  registerBzServiceAdapter,
  type BzConfirmOptions,
  type BzNotifyOptions,
  type BzNotifyType,
  type BzServiceAdapter,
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

/** 旧桥接适配器：仅作回滚用，默认注册不再使用它 */
export const bzBridgeServiceAdapter: BzServiceAdapter = {
  message: emitMessage,
  notify: emitNotify,
  messageBox: confirmToBoolean,
  confirm: confirmToReject,
  loading: (text?: string) => {
    modal.loading(text ?? '')
    return { close: () => modal.closeLoading() }
  },
}

/** 'native' = BZ 原生四件套（默认）；'bridge' = 回退到既有 $modal */
export type BzServiceBridgeMode = 'native' | 'bridge'

/**
 * 应用启动层调用一次（门面是模块级单例，重复调用以最后一次为准）。
 * 回滚 = 显式传 'bridge'，或在业务侧 registerBzServiceAdapter(bzBridgeServiceAdapter)。
 */
export function installBzServiceBridge(mode: BzServiceBridgeMode = 'native'): void {
  if (mode === 'bridge') {
    registerBzServiceAdapter(bzBridgeServiceAdapter)
    return
  }
  registerBzNativeServiceAdapter()
}
