<script setup lang="ts">
/**
 * SCM 生产来源主体选择器
 *
 * - 数据来自 /scm/supplier/source/list，支持关键字远程搜索
 * - 已选来源不在当前选项时按 ID 拉取详情补齐展示，避免出现裸 ID
 */
import { getScmSupplierSource, listScmSupplierSource } from '@/api/scm/supplier/source'
import type { ScmSupplierSource } from '@/types/api/scm/supplier/source'

const model = defineModel<string | undefined>()

const props = withDefaults(
  defineProps<{
    placeholder?: string
    disabled?: boolean
    clearable?: boolean
  }>(),
  {
    placeholder: '请选择生产来源主体',
    disabled: false,
    clearable: true,
  },
)

const emit = defineEmits<{ change: [source?: ScmSupplierSource] }>()

const options = ref<ScmSupplierSource[]>([])
const loading = ref(false)
let requestSeq = 0

function sourceLabel(item: ScmSupplierSource): string {
  if (!item) return ''
  return [item.sourceCode, item.sourceName].filter(Boolean).join(' - ') || item.id || ''
}

function mergeOption(item?: ScmSupplierSource) {
  if (!item?.id) return
  const index = options.value.findIndex((row: ScmSupplierSource) => row.id === item.id)
  if (index === -1) {
    options.value = [item, ...options.value]
  } else {
    options.value.splice(index, 1, { ...options.value[index], ...item })
  }
}

function loadByKeyword(keyword = '') {
  const seq = ++requestSeq
  loading.value = true
  listScmSupplierSource({
    keyword: keyword.trim() || undefined,
    pageNum: 1,
    pageSize: 50,
  })
    .then((res) => {
      if (seq !== requestSeq) return
      const rows = res.rows || []
      const selected = options.value.find((row: ScmSupplierSource) => row.id === model.value)
      if (selected && !rows.some((row) => row.id === selected.id)) {
        rows.unshift(selected)
      }
      options.value = rows
    })
    .catch(() => {})
    .finally(() => {
      if (seq === requestSeq) {
        loading.value = false
      }
    })
}

function ensureSelected(id?: string) {
  if (!id || options.value.some((row: ScmSupplierSource) => row.id === id)) return
  getScmSupplierSource(id)
    .then((res) => {
      mergeOption(res.data)
    })
    .catch(() => {})
}

function handleChange(value?: string) {
  const selected = options.value.find((row: ScmSupplierSource) => row.id === value)
  emit('change', selected)
}

watch(
  () => model.value,
  (value: string | undefined) => ensureSelected(value),
)

onMounted(() => {
  loadByKeyword()
  ensureSelected(model.value)
})

defineExpose({ refresh: () => loadByKeyword() })
</script>

<template>
  <el-select
    v-model="model"
    :placeholder="props.placeholder"
    :disabled="props.disabled"
    :clearable="props.clearable"
    filterable
    remote
    remote-show-suffix
    reserve-keyword
    :remote-method="loadByKeyword"
    :loading="loading"
    style="width: 100%"
    @change="handleChange"
  >
    <el-option
      v-for="item in options"
      :key="item.id"
      :label="sourceLabel(item)"
      :value="item.id"
    />
  </el-select>
</template>
