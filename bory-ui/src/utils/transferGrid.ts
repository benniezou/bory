export const TRANSFER_GRID_FIELDS = [
  'material',
  'transferQty',
  'lotNo',
  'stockStatus',
  'fromZone',
  'fromLocation',
  'toZone',
  'toLocation'
] as const

export type TransferGridField = (typeof TRANSFER_GRID_FIELDS)[number]

export interface GridMoveTarget {
  rowIndex: number
  field: TransferGridField
  addRow: boolean
}

export interface MaterialMatchOption {
  id?: string | number
  materialCode?: string
  materialName?: string
}

export interface MaterialMatchResult<T extends MaterialMatchOption> {
  index: number
  code: string
  option: T | null
}

export function parseMaterialCodes(text: string): string[] {
  return String(text || '')
    .split(/[\r\n\t,，;；]+/)
    .map((item) => item.trim())
    .filter((item) => item.length > 0)
}

export function matchMaterialCodes<T extends MaterialMatchOption>(
  codes: string[],
  options: T[]
): MaterialMatchResult<T>[] {
  const byCode = new Map<string, T>()
  for (const option of options) {
    const key = String(option.materialCode || '').trim().toUpperCase()
    if (key && !byCode.has(key)) byCode.set(key, option)
  }
  return codes.map((code, index) => ({
    index,
    code,
    option: byCode.get(String(code || '').trim().toUpperCase()) || null
  }))
}

export function moveGridCell(
  rowIndex: number,
  field: TransferGridField,
  step: 1 | -1,
  rowCount: number
): GridMoveTarget {
  const current = TRANSFER_GRID_FIELDS.indexOf(field)
  let targetRow = rowIndex
  let targetField = current + step
  if (targetField >= TRANSFER_GRID_FIELDS.length) {
    targetField = 0
    targetRow += 1
  } else if (targetField < 0) {
    targetField = TRANSFER_GRID_FIELDS.length - 1
    targetRow -= 1
  }
  if (targetRow < 0) {
    return { rowIndex: 0, field: TRANSFER_GRID_FIELDS[0], addRow: false }
  }
  if (targetRow >= rowCount) {
    return { rowIndex: rowCount, field: TRANSFER_GRID_FIELDS[0], addRow: true }
  }
  return { rowIndex: targetRow, field: TRANSFER_GRID_FIELDS[targetField], addRow: false }
}
