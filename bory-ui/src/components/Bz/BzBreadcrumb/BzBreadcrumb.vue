<!--
  BzBreadcrumb · BZ 基础组件（真实现，不包壳 Element Plus）
  对标 el-breadcrumb / el-breadcrumb-item（业务实测各 1 处 / 1 文件；
  separator="/" + v-for 项，项走 items 数组，裁决理由见 BzBreadcrumb.types.ts）。
  末项与 noRedirect 项渲染为 span（aria-current=page），其余为 a 并抛 select
  事件（BZ 层不触 vue-router，导航由调用方完成，与现网 Breadcrumb 自导航一致）。
-->
<script setup lang="ts">
import { computed, onMounted, ref, useAttrs } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzBreadcrumbEmits, BzBreadcrumbItem, BzBreadcrumbProps } from './BzBreadcrumb.types.ts'

defineOptions({ name: 'BzBreadcrumb', inheritAttrs: false })

const props = withDefaults(defineProps<BzBreadcrumbProps>(), {
  separator: '/',
  items: () => [],
  ariaLabel: '面包屑',
})

const emit = defineEmits<BzBreadcrumbEmits>()
const attrs = useAttrs()
const rootRef = ref<HTMLElement | null>(null)

const lastIndex = computed(() => props.items.length - 1)

const isPlain = (index: number): boolean => {
  const item = props.items[index]
  return index === lastIndex.value || Boolean(item?.noRedirect)
}

const onSelect = (item: BzBreadcrumbItem, index: number): void => {
  emit('select', item, index)
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <nav ref="rootRef" class="bz-breadcrumb" :aria-label="props.ariaLabel" v-bind="attrs">
    <ol class="bz-breadcrumb__list">
      <li v-for="(item, index) in props.items" :key="`${index}-${item.text}`" class="bz-breadcrumb__item">
        <span v-if="isPlain(index)" class="bz-breadcrumb__current" aria-current="page">{{ item.text }}</span>
        <a
          v-else
          class="bz-breadcrumb__link"
          :href="item.to ?? '#'"
          @click.prevent="onSelect(item, index)"
        >{{ item.text }}</a>
        <span v-if="index !== lastIndex" class="bz-breadcrumb__separator" aria-hidden="true">{{ props.separator }}</span>
      </li>
    </ol>
  </nav>
</template>

<style scoped>
.bz-breadcrumb {
  font-size: var(--bz-font-size-sm);
  line-height: 1;
}

.bz-breadcrumb__list {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  margin: 0;
  padding: 0;
  list-style: none;
}

.bz-breadcrumb__item {
  display: inline-flex;
  align-items: center;
}

.bz-breadcrumb__link {
  color: var(--bz-color-text-secondary);
  text-decoration: none;
  cursor: pointer;
}

.bz-breadcrumb__link:hover {
  color: var(--bz-color-text-primary);
}

.bz-breadcrumb__current {
  color: var(--bz-color-text-tertiary);
}

.bz-breadcrumb__separator {
  margin-inline: var(--bz-space-inline-xs);
  color: var(--bz-color-text-disabled);
}
</style>
