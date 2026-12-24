<template>
  <el-select
    v-model="innerValue"
    class="insp-remote-select"
    filterable
    remote
    :remote-method="onSearch"
    :loading="loading"
    :placeholder="placeholder"
    :disabled="disabled"
    :clearable="clearable"
    @change="onSelectChange"
    @clear="onClear"
  >
    <el-option
      v-for="option in displayOptions"
      :key="option.value"
      :label="option.label"
      :value="option.value"
    />
  </el-select>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { listEquipment } from '@/api/gad/eam/equipment/equipment'
import {
  listInspApiConfigs,
  listInspItems,
  listInspPlans,
  listInspTemplates,
  listMaintStandards
} from '@/api/gad/insp'
import { querySelectableSites } from '@/api/gad/site'
import type { EquipmentQuery } from '@/types/api/gad/eam/equipment/equipment'
import type { SiteNode, SiteSelectableQuery } from '@/types/api/gad/site'

type RemoteSelectKind = 'ITEM' | 'TEMPLATE' | 'API_CONFIG' | 'STANDARD' | 'SITE' | 'EQUIPMENT' | 'PLAN'

interface RemoteOption {
  value: string
  label: string
}

const props = withDefaults(
  defineProps<{
    kind: RemoteSelectKind
    params?: Record<string, any>
    placeholder?: string
    disabled?: boolean
    clearable?: boolean
    fallbackLabel?: string
  }>(),
  {
    params: () => ({}),
    placeholder: '请选择',
    disabled: false,
    clearable: true,
    fallbackLabel: ''
  }
)

const model = defineModel<string | null | undefined>()

const options = ref<RemoteOption[]>([])
const loading = ref(false)
const selected = ref<RemoteOption | null>(null)
let searchSeq = 0

const innerValue = computed<string | undefined>({
  get() {
    const value = model.value
    return value === null || value === undefined || value === '' ? undefined : String(value)
  },
  set(value: string | undefined) {
    model.value = value === null || value === undefined || value === '' ? null : String(value)
  }
})

const currentValue = computed(() => {
  const value = model.value
  return value === null || value === undefined || value === '' ? '' : String(value)
})

const cleanParams = computed<Record<string, unknown>>(() => {
  const result: Record<string, unknown> = {}
  Object.entries(props.params || {}).forEach(([key, value]) => {
    if (value === undefined || value === null) return
    if (typeof value === 'string' && value.trim() === '') return
    result[key] = value
  })
  return result
})

const paramsKey = computed(() => JSON.stringify(cleanParams.value))

const displayOptions = computed<RemoteOption[]>(() => {
  const value = currentValue.value
  if (!value) return options.value
  if (options.value.some((option: RemoteOption) => option.value === value)) return options.value
  let label = ''
  if (selected.value && selected.value.value === value) {
    label = selected.value.label
  } else if (props.fallbackLabel) {
    label = props.fallbackLabel
  } else {
    label = value
  }
  return [{ value, label }, ...options.value]
})

function text(value: unknown): string {
  if (value === null || value === undefined) return ''
  return String(value).trim()
}

function pairLabel(code: unknown, name: unknown): string {
  const parts = [text(code), text(name)].filter((part) => part !== '')
  return parts.length > 0 ? parts.join(' - ') : '-'
}

function flattenSites(nodes: SiteNode[]): RemoteOption[] {
  const result: RemoteOption[] = []
  const walk = (list: SiteNode[]): void => {
    list.forEach((node) => {
      if (node.id) {
        result.push({ value: String(node.id), label: pairLabel(node.siteCode, node.siteName) })
      }
      if (Array.isArray(node.children) && node.children.length > 0) walk(node.children)
    })
  }
  walk(nodes)
  return result
}

async function fetchOptions(keyword: string): Promise<RemoteOption[]> {
  const params = cleanParams.value
  if (props.kind === 'SITE') {
    const query = {
      onlyEnabled: true,
      ...params,
      keyword: keyword || undefined
    } as SiteSelectableQuery
    const res = await querySelectableSites(query)
    return flattenSites(Array.isArray(res.data) ? res.data : [])
  }
  if (props.kind === 'EQUIPMENT') {
    const query = {
      pageNum: 1,
      pageSize: 100,
      ...params,
      equipCode: keyword || (params.equipCode as string | undefined) || undefined
    } as EquipmentQuery
    const res = await listEquipment(query)
    const rows = Array.isArray(res.rows) ? res.rows : []
    return rows
      .filter((row) => row.id)
      .map((row) => ({
        value: String(row.id),
        label: pairLabel(row.equipCode || row.assetCode, row.assetName)
      }))
  }
  const query: Record<string, any> = { pageNum: 1, pageSize: 200, ...params }
  if (keyword) query.keyword = keyword
  if (props.kind === 'ITEM') {
    const res = await listInspItems(query)
    return (res.rows || [])
      .filter((row: any) => row.id)
      .map((row: any) => ({ value: String(row.id), label: pairLabel(row.itemCode, row.itemName) }))
  }
  if (props.kind === 'TEMPLATE') {
    const res = await listInspTemplates(query)
    return (res.rows || [])
      .filter((row: any) => row.id)
      .map((row: any) => ({ value: String(row.id), label: pairLabel(row.templateCode, row.templateName) }))
  }
  if (props.kind === 'API_CONFIG') {
    const res = await listInspApiConfigs(query)
    return (res.rows || [])
      .filter((row: any) => row.id)
      .map((row: any) => ({ value: String(row.id), label: pairLabel(row.apiCode, row.apiName) }))
  }
  if (props.kind === 'PLAN') {
    const res = await listInspPlans(query)
    return (res.rows || [])
      .filter((row: any) => row.id)
      .map((row: any) => ({ value: String(row.id), label: pairLabel(row.planCode, row.planName) }))
  }
  const res = await listMaintStandards(query)
  return (res.rows || [])
    .filter((row: any) => row.id)
    .map((row: any) => ({ value: String(row.id), label: pairLabel(row.standardCode, row.standardName) }))
}

async function loadOptions(keyword = ''): Promise<void> {
  const seq = ++searchSeq
  loading.value = true
  try {
    const list = await fetchOptions(keyword.trim())
    if (seq !== searchSeq) return
    options.value = list
  } catch {
    if (seq === searchSeq) options.value = []
  } finally {
    if (seq === searchSeq) loading.value = false
  }
}

function onSearch(query: string): void {
  void loadOptions(query || '')
}

function onSelectChange(value: unknown): void {
  const normalized = value === null || value === undefined || value === '' ? '' : String(value)
  if (!normalized) {
    selected.value = null
    return
  }
  const matched = displayOptions.value.find((option: RemoteOption) => option.value === normalized)
  selected.value = matched
    ? { value: matched.value, label: matched.label }
    : { value: normalized, label: props.fallbackLabel || normalized }
}

function onClear(): void {
  selected.value = null
  model.value = null
}

watch(
  () => [props.kind, paramsKey.value],
  () => {
    selected.value = null
    void loadOptions('')
  },
  { immediate: true }
)

watch(currentValue, (value: string) => {
  if (!value) {
    selected.value = null
    return
  }
  if (selected.value && selected.value.value !== value) {
    selected.value = null
  }
})
</script>

<style scoped>
.insp-remote-select {
  width: 100%;
}
</style>
