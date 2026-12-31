import { nextTick } from 'vue'
import { flushPromises } from '@vue/test-utils'
import { setBzDensity, setBzTheme } from '../../src/design-system/runtime/index.ts'

export function initBzTestAppearance(): void {
  setBzTheme('light')
  setBzDensity('standard')
}

export async function flushUi(): Promise<void> {
  await flushPromises()
  await nextTick()
}

export function setFilesOnInput(input: HTMLInputElement, files: File[]): void {
  Object.defineProperty(input, 'files', {
    value: files,
    configurable: true,
  })
}

export function setNativeChecked(input: HTMLInputElement, checked: boolean): void {
  input.checked = checked
  input.dispatchEvent(new Event('change', { bubbles: true }))
}
