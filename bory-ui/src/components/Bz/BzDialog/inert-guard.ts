/**
 * BZ · 背景 inert 隔离
 * 与 scroll-lock 同构但无累加状态：栈顶变化即全量重算，避免漂移。
 * 只处理"本管理器新建的 inert"，业务页原有 :inert 不动。
 */
const applied = new Map<HTMLElement, string | null>() // null = 原本没有该属性
const roots = new Map<number, HTMLElement>()
const MARKER = 'data-bz-inert-applied'

export function registerDialogRoot(id: number, root: HTMLElement): void {
  roots.set(id, root)
}

export function unregisterDialogRoot(id: number): void {
  roots.delete(id)
}

export function clearDialogRoots(): void {
  roots.clear()
}

/** 栈顶变化时调用：先还原旧集合，再按新栈顶重新隔离 */
export function syncInert(topId: number | null): void {
  restoreAllInert()
  if (topId == null) return
  const root = roots.get(topId)
  if (!root || !root.isConnected) return

  // 先确认 root 挂在 document.body 下；to 指向未挂到 body 的容器时跳过
  let probe: HTMLElement | null = root
  while (probe && probe !== document.body) {
    probe = probe.parentElement
  }
  if (probe !== document.body) return

  // chain[0] 必须是 .bz-dialog-root（含 mask + panel）；取 panel 会把 mask 一起 inert
  let keep: HTMLElement = root
  while (keep && keep !== document.body) {
    const level = keep.parentElement
    if (!level) return
    for (const child of Array.from(level.children) as unknown as HTMLElement[]) {
      if (child === keep || !child.isConnected) continue
      if (child.hasAttribute('inert')) continue // 业务页自带 inert：不动、不记
      applied.set(child, null)
      child.setAttribute('inert', '') // 必须走属性，jsdom 无 el.inert 属性反射
      child.setAttribute(MARKER, '')
    }
    keep = level
  }
}

export function restoreAllInert(): void {
  for (const [el, prev] of applied) {
    if (!el.isConnected) continue
    if (prev === null) el.removeAttribute('inert')
    else el.setAttribute('inert', prev)
    el.removeAttribute(MARKER)
  }
  applied.clear()
}

/** 测试只读快照 */
export function getInertSnapshot(): Array<{ el: HTMLElement; prev: string | null }> {
  return Array.from(applied, ([el, prev]) => ({ el, prev }))
}
