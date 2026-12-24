export const STORAGE_KEYS = {
  LAYOUT_SETTING: 'layout-setting',
  SCREEN_LOCK: 'screen-lock',
  SCREEN_LOCK_PATH: 'screen-lock-path',
  TAGS_VIEW_VISITED: 'tags-view-visited',
  SESSION_REQUEST: 'sessionObj',
  PWR_CHRTYPE: 'pwrChrtype'
} as const

export type StorageKeyName = keyof typeof STORAGE_KEYS
