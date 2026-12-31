import type { ErpStatusTone } from '../ErpStatus/ErpStatus.types.ts'
import type { ErpDictOption, ErpDictValue } from './ErpDictTag.types.ts'

export interface ResolvedErpDictItem {
  key: string
  label: string
  tone: ErpStatusTone
  matched: boolean
}

function normalizeTokens(
  value: ErpDictValue | ErpDictValue[] | null | undefined,
  separator: string,
): ErpDictValue[] {
  if (value === null || value === undefined) return []
  if (Array.isArray(value)) {
    return value.filter((item) => item !== null && item !== undefined && item !== '')
  }
  if (typeof value === 'string') {
    if (value === '') return []
    if (separator === '') return [value]
    return value.split(separator).filter((item) => item !== '')
  }
  return [value]
}

export function resolveErpDictItems(
  value: ErpDictValue | ErpDictValue[] | null | undefined,
  options: ErpDictOption[],
  separator = ',',
  showValue = true,
): ResolvedErpDictItem[] {
  const tokens = normalizeTokens(value, separator)
  if (tokens.length === 0) return []

  const lookup = new Map<string, ErpDictOption>()
  for (const option of options) {
    const key = String(option.value)
    if (!lookup.has(key)) lookup.set(key, option)
  }

  const items: ResolvedErpDictItem[] = []
  const unmatched: string[] = []
  tokens.forEach((token, index) => {
    const normalized = String(token)
    const option = lookup.get(normalized)
    if (option) {
      items.push({
        key: `matched-${index}-${normalized}`,
        label: option.label,
        tone: option.tone ?? 'neutral',
        matched: true,
      })
    } else {
      unmatched.push(normalized)
    }
  })

  if (showValue && unmatched.length > 0) {
    items.push({
      key: 'unmatched',
      label: unmatched.join(separator),
      tone: 'neutral',
      matched: false,
    })
  }
  return items
}
