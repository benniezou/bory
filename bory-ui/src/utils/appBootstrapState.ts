import type { BootstrapPhase } from '@/composables/useAppBootstrap'

let appBootstrapPhase: BootstrapPhase = 'loading'

export function setAppBootstrapPhase(phase: BootstrapPhase): void {
  appBootstrapPhase = phase
}

export function isAppBootstrapPending(): boolean {
  return appBootstrapPhase !== 'ready'
}
