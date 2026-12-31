<script setup lang="ts">
import { computed, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import BzButton from '../../Bz/BzButton/BzButton.vue'
import BzInput from '../../Bz/BzInput/BzInput.vue'
import BzSelect from '../../Bz/BzSelect/BzSelect.vue'
import { nextBzId } from '../../Bz/_internal/id.ts'
import { buildErpPageItems, normalizeErpPagination } from './pagination.ts'
import type { ErpPaginationProps, ErpPaginationEmits } from './ErpPagination.types.ts'

defineOptions({ name: 'ErpPagination', inheritAttrs: false })

const props = withDefaults(defineProps<ErpPaginationProps>(), {
  pageSizes: () => [10, 20, 50, 100],
  showTotal: true,
  showJumper: false,
  disabled: false,
  loading: false,
})

const emit = defineEmits<ErpPaginationEmits>()

const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)
const jumperValue = ref('')
const jumperInputId = nextBzId('bz-erp-pagination-jump')

const normalized = computed(() =>
  normalizeErpPagination(
    props.total,
    props.page,
    props.pageSize,
    props.pageSizes[0] ?? 10,
  ),
)
const blocked = computed(() => props.disabled || props.loading)
const prevDisabled = computed(() => blocked.value || normalized.value.page <= 1)
const nextDisabled = computed(() => blocked.value || normalized.value.page >= normalized.value.maxPage)
const pageItems = computed(() => buildErpPageItems(normalized.value.page, normalized.value.maxPage))
const pageSizeOptions = computed(() =>
  props.pageSizes
    .filter((size) => Number.isFinite(size) && size >= 1)
    .map((size) => ({ label: `${size} 条/页`, value: size })),
)

watch(
  () => normalized.value.page,
  (page) => {
    jumperValue.value = String(page)
  },
  { immediate: true },
)

function visitPage(target: number): void {
  if (blocked.value) return
  if (!Number.isFinite(target)) return
  const page = Math.min(Math.max(Math.floor(target), 1), normalized.value.maxPage)
  if (page === normalized.value.page) return
  emit('update:page', page)
  emit('change', { page, pageSize: normalized.value.pageSize })
  jumperValue.value = String(page)
}

function handlePageSizeChange(value: unknown): void {
  if (blocked.value) return
  const selected = Array.isArray(value) ? Number(value[0]) : Number(value)
  if (!Number.isFinite(selected) || selected < 1) return
  const nextSize = Math.floor(selected)
  if (nextSize === normalized.value.pageSize) return
  emit('update:pageSize', nextSize)
  emit('update:page', 1)
  emit('change', { page: 1, pageSize: nextSize })
  jumperValue.value = '1'
}

function submitJumper(): void {
  if (blocked.value) {
    jumperValue.value = String(normalized.value.page)
    return
  }
  const raw = jumperValue.value.trim()
  if (!/^\d+$/.test(raw)) {
    jumperValue.value = String(normalized.value.page)
    return
  }
  const target = Number(raw)
  if (target < 1 || target > normalized.value.maxPage) {
    jumperValue.value = String(normalized.value.page)
    return
  }
  visitPage(target)
  jumperValue.value = String(target)
}

function onJumperUpdate(value: string): void {
  jumperValue.value = value
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})

defineExpose({ normalized })
</script>

<template>
  <nav
    ref="rootRef"
    class="bz-erp-pagination"
    aria-label="分页"
    :aria-disabled="blocked ? 'true' : undefined"
    :aria-busy="loading ? 'true' : undefined"
    v-bind="attrs"
  >
    <span v-if="showTotal" class="bz-erp-pagination__total">
      共 {{ normalized.total }} 条
    </span>

    <span v-if="loading" class="bz-erp-pagination__status" role="status">加载中…</span>

    <div class="bz-erp-pagination__pages">
      <BzButton
        variant="secondary"
        
        aria-label="上一页"
        :disabled="prevDisabled"
        @click="visitPage(normalized.page - 1)"
      >
        ‹
      </BzButton>

      <template v-for="item in pageItems" :key="String(item)">
        <span
          v-if="typeof item === 'string'"
          class="bz-erp-pagination__ellipsis"
          aria-hidden="true"
        >…</span>
        <BzButton
          v-else
          :variant="item === normalized.page ? 'primary' : 'text'"
          
          :disabled="blocked"
          :aria-label="`第 ${item} 页`"
          :aria-current="item === normalized.page ? 'page' : undefined"
          @click="visitPage(item)"
        >
          {{ item }}
        </BzButton>
      </template>

      <BzButton
        variant="secondary"
        
        aria-label="下一页"
        :disabled="nextDisabled"
        @click="visitPage(normalized.page + 1)"
      >
        ›
      </BzButton>
    </div>

    <div v-if="pageSizeOptions.length > 0" class="bz-erp-pagination__size">
      <BzSelect
        :model-value="normalized.pageSize"
        :options="pageSizeOptions"
        :disabled="blocked"
        aria-label="每页条数"
        @change="handlePageSizeChange"
      />
    </div>

    <div v-if="showJumper" class="bz-erp-pagination__jumper">
      <span class="bz-erp-pagination__jumper-label">跳至</span>
      <BzInput
        :id="jumperInputId"
        :model-value="jumperValue"
        name="page"
        aria-label="跳转到页码"
        :disabled="blocked"
        @update:model-value="onJumperUpdate"
        @enter="submitJumper"
        @blur="submitJumper"
      />
      <span class="bz-erp-pagination__jumper-label">页</span>
    </div>
  </nav>
</template>

<style scoped>
.bz-erp-pagination {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--bz-space-inline-sm);
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-font-size-sm);
  color: var(--bz-color-text-secondary);
}

.bz-erp-pagination__total,
.bz-erp-pagination__status,
.bz-erp-pagination__jumper-label {
  font-size: var(--bz-font-size-sm);
  line-height: var(--bz-line-height-tight);
  white-space: nowrap;
}

.bz-erp-pagination__pages {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-space-inline-xs);
}

.bz-erp-pagination__ellipsis {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: var(--bz-comp-control-height-sm);
  padding: 0 var(--bz-comp-input-padding-x);
  color: var(--bz-color-text-tertiary);
}

.bz-erp-pagination__size {
  display: inline-flex;
  align-items: center;
  width: auto;
  min-width: var(--bz-comp-control-height-sm);
}

.bz-erp-pagination__jumper {
  display: inline-flex;
  align-items: center;
  gap: var(--bz-comp-control-gap);
}

.bz-erp-pagination__jumper :deep(.bz-input) {
  width: calc(var(--bz-comp-control-height) * 2);
}
</style>
