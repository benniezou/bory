export interface BzAppearanceAttributes {
  'data-bz-density'?: string
  'data-bz-theme'?: string
}

/** 读取触发元素最近的局部主题/密度容器，Teleport 到 body 的浮层需要复制这两个属性 */
export function captureBzAppearanceAttributes(host: Element | null): BzAppearanceAttributes {
  if (!host || typeof host.closest !== 'function') return {}
  const densityHost = host.closest('[data-bz-density]') as HTMLElement | null
  const themeHost = host.closest('[data-bz-theme]') as HTMLElement | null
  const attrs: BzAppearanceAttributes = {}
  const density = densityHost?.getAttribute('data-bz-density') ?? undefined
  const theme = themeHost?.getAttribute('data-bz-theme') ?? undefined
  if (density) attrs['data-bz-density'] = density
  if (theme) attrs['data-bz-theme'] = theme
  return attrs
}
