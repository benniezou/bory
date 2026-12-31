export type BzTagTone = 'neutral' | 'primary' | 'success' | 'warning' | 'danger' | 'info'

export interface BzTagProps {
  tone?: BzTagTone
  closable?: boolean
  disabled?: boolean
  closeLabel?: string
}

export interface BzTagEmits {
  (e: 'close'): void
}
