import { inject, provide, type InjectionKey } from 'vue'
import type { ErpStatusProvider } from './ErpStatus.types.ts'

export const BZ_STATUS_PROVIDER_KEY: InjectionKey<ErpStatusProvider> = Symbol('bz-status-provider')

export function provideBzStatusProvider(provider: ErpStatusProvider): void {
  provide(BZ_STATUS_PROVIDER_KEY, provider)
}

export function useBzStatusProvider(): ErpStatusProvider | null {
  return inject(BZ_STATUS_PROVIDER_KEY, null)
}
