let bzIdCounter = 0

export function nextBzId(prefix: string): string {
  bzIdCounter += 1
  return `${prefix}-${bzIdCounter}`
}

let bzNumericUid = 0

export function nextBzUid(): number {
  bzNumericUid += 1
  return bzNumericUid
}
