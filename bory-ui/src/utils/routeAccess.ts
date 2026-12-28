const PUBLIC_PATHS = ['/login', '/register']

function normalizePath(path: string): string {
  const clean = String(path || '/').split('?')[0].split('#')[0] || '/'
  if (clean.length > 1 && clean.endsWith('/')) return clean.slice(0, -1)
  return clean
}

export function isPublicPath(path: string): boolean {
  const normalized = normalizePath(path)
  if (PUBLIC_PATHS.includes(normalized)) return true
  return import.meta.env.DEV && normalized === '/dev/erp-kit'
}

export function isRouteInitErrorPath(path: string): boolean {
  return normalizePath(path) === '/route-init-error'
}

export function isBootstrapBypassPath(path: string): boolean {
  return isPublicPath(path) || isRouteInitErrorPath(path)
}
