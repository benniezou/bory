import cache from '@/plugins/cache'
import { STORAGE_KEYS } from '@/utils/storage'

export interface DictCacheItem {
  label: string
  value: any
  elTagType?: any
  elTagClass?: any
  [key: string]: any
}

interface DictCacheEntry {
  ts: number
  items: DictCacheItem[]
}

interface DictCacheSnapshot {
  version: number
  entries: Record<string, DictCacheEntry>
}

const DICT_CACHE_VERSION = 1
const DICT_CACHE_TTL_MS = 7 * 24 * 60 * 60 * 1000
const DICT_CACHE_MAX_ENTRIES = 300

function isPlainObject(value: unknown): value is Record<string, any> {
  return Object.prototype.toString.call(value) === '[object Object]'
}

function readSnapshot(): DictCacheSnapshot {
  const raw = cache.local.getJSON(STORAGE_KEYS.DICT_CACHE)
  if (!isPlainObject(raw) || raw.version !== DICT_CACHE_VERSION || !isPlainObject(raw.entries)) {
    return { version: DICT_CACHE_VERSION, entries: {} }
  }
  return raw as DictCacheSnapshot
}

function writeSnapshot(entries: Record<string, DictCacheEntry>): void {
  cache.local.setJSON(STORAGE_KEYS.DICT_CACHE, { version: DICT_CACHE_VERSION, entries })
}

function pruneEntries(entries: Record<string, DictCacheEntry>, now: number): Record<string, DictCacheEntry> {
  const valid: Array<[string, DictCacheEntry]> = []
  Object.keys(entries).forEach((key) => {
    const entry = entries[key]
    if (!entry || !Array.isArray(entry.items) || typeof entry.ts !== 'number') return
    if (now - entry.ts > DICT_CACHE_TTL_MS) return
    valid.push([key, entry])
  })
  valid.sort((a, b) => b[1].ts - a[1].ts)
  const next: Record<string, DictCacheEntry> = {}
  valid.slice(0, DICT_CACHE_MAX_ENTRIES).forEach(([key, entry]) => {
    next[key] = entry
  })
  return next
}

export function readDictCache(dictType: string): DictCacheItem[] | null {
  if (!dictType) return null
  const snapshot = readSnapshot()
  const entry = snapshot.entries[dictType]
  if (!entry || !Array.isArray(entry.items)) return null
  if (Date.now() - entry.ts > DICT_CACHE_TTL_MS) return null
  return entry.items.map((item) => ({ ...item }))
}

export function writeDictCache(dictType: string, items: DictCacheItem[]): void {
  if (!dictType || !Array.isArray(items)) return
  const now = Date.now()
  const snapshot = readSnapshot()
  const entries = pruneEntries(snapshot.entries, now)
  entries[dictType] = { ts: now, items: items.map((item) => ({ ...item })) }
  writeSnapshot(entries)
}

export function removeDictCache(dictType: string): void {
  if (!dictType) return
  const snapshot = readSnapshot()
  if (!snapshot.entries[dictType]) return
  delete snapshot.entries[dictType]
  writeSnapshot(snapshot.entries)
}

export function clearDictCache(): void {
  cache.local.remove(STORAGE_KEYS.DICT_CACHE)
}
