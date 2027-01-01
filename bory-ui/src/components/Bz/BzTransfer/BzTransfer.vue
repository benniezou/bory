<!--
  BzTransfer · BZ 基础组件（真实现，不包壳 Element Plus）
  对标 el-transfer（业务实测 1 处 / 1 文件；v-model、:titles、:data、@change 四件套，
  未移植项登记见 BzTransfer.types.ts 头注释）。
  交互语义与 EP 一致：勾选候选 → 中间按钮整批移动；disabled 条目两侧都不可勾选/移动；
  右列表键集合即 modelValue，移动后保持「既有顺序 + 新移入」的稳定序。
  无障碍：面板 role=group + aria-labelledby 标题；列表 ul/li；原生 checkbox 承载勾选。
-->
<script setup lang="ts">
import { computed, getCurrentInstance, onMounted, ref, useAttrs, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import type { BzTransferEmits, BzTransferKey, BzTransferProps } from './BzTransfer.types.ts'

defineOptions({ name: 'BzTransfer', inheritAttrs: false })

const props = withDefaults(defineProps<BzTransferProps>(), {
  data: () => [],
  modelValue: () => [],
  titles: () => ['', ''],
})

const emit = defineEmits<BzTransferEmits>()
const attrs = useAttrs()

const rootRef = ref<HTMLElement | null>(null)
/** 面板标题 id（aria-labelledby 锚点）；组件实例 uid 保证多实例不撞 */
const uid = `bz-transfer-${getCurrentInstance()?.uid ?? 0}`
const leftChecked = ref<BzTransferKey[]>([])
const rightChecked = ref<BzTransferKey[]>([])

const rightSet = computed(() => new Set(props.modelValue))

const leftItems = computed(() => props.data.filter((item) => !rightSet.value.has(item.key)))
const rightItems = computed(() => props.data.filter((item) => rightSet.value.has(item.key)))

/** 勾选剪枝：data 变更后不再存在的键要从候选里剔除（EP 同语义） */
watch(
  () => props.data,
  (data) => {
    const keys = new Set(data.map((item) => item.key))
    leftChecked.value = leftChecked.value.filter((key) => keys.has(key))
    rightChecked.value = rightChecked.value.filter((key) => keys.has(key))
  },
)

const toggle = (side: 'left' | 'right', key: BzTransferKey, checked: boolean): void => {
  const list = side === 'left' ? leftChecked : rightChecked
  const idx = list.value.indexOf(key)
  if (checked && idx < 0) list.value = [...list.value, key]
  if (!checked && idx >= 0) list.value = list.value.filter((k) => k !== key)
}

const canMoveRight = computed(
  () => leftChecked.value.some((key) => {
    const item = props.data.find((d) => d.key === key)
    return item && !item.disabled
  }),
)
const canMoveLeft = computed(
  () => rightChecked.value.some((key) => {
    const item = props.data.find((d) => d.key === key)
    return item && !item.disabled
  }),
)

const moveTo = (direction: 'left' | 'right'): void => {
  const source = direction === 'right' ? leftChecked : rightChecked
  const movable = source.value.filter((key) => {
    const item = props.data.find((d) => d.key === key)
    return item && !item.disabled
  })
  if (movable.length === 0) return
  const moved = new Set(movable)
  const next =
    direction === 'right'
      ? [...props.modelValue, ...movable]
      : props.modelValue.filter((key) => !moved.has(key))
  if (direction === 'right') {
    leftChecked.value = leftChecked.value.filter((key) => !moved.has(key))
  } else {
    rightChecked.value = rightChecked.value.filter((key) => !moved.has(key))
  }
  emit('update:modelValue', next)
  emit('change', next, direction, movable)
}

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div ref="rootRef" class="bz-transfer" role="group" aria-label="穿梭选择" v-bind="attrs">
    <div class="bz-transfer__panel">
      <div :id="`${uid}-left-title`" class="bz-transfer__panel-header">{{ props.titles[0] }}</div>
      <ul class="bz-transfer__panel-body" :aria-labelledby="`${uid}-left-title`">
        <li
          v-for="item in leftItems"
          :key="String(item.key)"
          class="bz-transfer__item"
          :class="{ 'bz-transfer__item--disabled': item.disabled }"
        >
          <label class="bz-transfer__item-label">
            <input
              class="bz-transfer__check"
              type="checkbox"
              :disabled="item.disabled"
              :checked="leftChecked.includes(item.key)"
              @change="toggle('left', item.key, ($event.target as HTMLInputElement).checked)"
            />
            <span>{{ item.label }}</span>
          </label>
        </li>
      </ul>
    </div>
    <div class="bz-transfer__actions">
      <button
        type="button"
        class="bz-transfer__action"
        aria-label="移入右侧"
        :disabled="!canMoveRight"
        @click="moveTo('right')"
      >
        →
      </button>
      <button
        type="button"
        class="bz-transfer__action"
        aria-label="移回左侧"
        :disabled="!canMoveLeft"
        @click="moveTo('left')"
      >
        ←
      </button>
    </div>
    <div class="bz-transfer__panel">
      <div :id="`${uid}-right-title`" class="bz-transfer__panel-header">{{ props.titles[1] }}</div>
      <ul class="bz-transfer__panel-body" :aria-labelledby="`${uid}-right-title`">
        <li
          v-for="item in rightItems"
          :key="String(item.key)"
          class="bz-transfer__item"
          :class="{ 'bz-transfer__item--disabled': item.disabled }"
        >
          <label class="bz-transfer__item-label">
            <input
              class="bz-transfer__check"
              type="checkbox"
              :disabled="item.disabled"
              :checked="rightChecked.includes(item.key)"
              @change="toggle('right', item.key, ($event.target as HTMLInputElement).checked)"
            />
            <span>{{ item.label }}</span>
          </label>
        </li>
      </ul>
    </div>
  </div>
</template>

<style scoped>
.bz-transfer {
  display: flex;
  align-items: stretch;
  gap: var(--bz-space-inline-sm);
}

.bz-transfer__panel {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1 1 0;
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-radius-control);
  background: var(--bz-color-surface-card);
}

.bz-transfer__panel-header {
  padding: var(--bz-space-inline-xs) var(--bz-space-inline-sm);
  border-bottom: var(--bz-border-width) solid var(--bz-color-border-default);
  font-size: var(--bz-font-size-sm);
  color: var(--bz-color-text-secondary);
}

.bz-transfer__panel-body {
  margin: 0;
  padding: var(--bz-space-inline-xs) 0;
  list-style: none;
  overflow: auto;
}

.bz-transfer__item {
  padding: 0;
}

.bz-transfer__item-label {
  display: flex;
  align-items: center;
  gap: var(--bz-space-inline-xs);
  padding: var(--bz-space-inline-xs) var(--bz-space-inline-sm);
  font-size: var(--bz-font-size-sm);
  color: var(--bz-color-text-primary);
  cursor: pointer;
}

.bz-transfer__item--disabled .bz-transfer__item-label {
  color: var(--bz-color-text-disabled);
  cursor: not-allowed;
}

.bz-transfer__check {
  margin: 0;
}

.bz-transfer__check:focus-visible {
  /* 焦点实环用高对比令牌（focus-visible 门禁：浅环不得为唯一线索） */
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}

.bz-transfer__actions {
  display: flex;
  flex-direction: column;
  align-self: center;
  gap: var(--bz-space-inline-xs);
}

.bz-transfer__action {
  border: var(--bz-border-width) solid var(--bz-color-border-default);
  border-radius: var(--bz-radius-control);
  background: var(--bz-color-surface-card);
  color: var(--bz-color-text-secondary);
  cursor: pointer;
  padding: var(--bz-space-inline-xs) var(--bz-space-inline-sm);
}

.bz-transfer__action[disabled] {
  color: var(--bz-color-text-disabled);
  cursor: not-allowed;
}

.bz-transfer__action:focus-visible {
  outline: var(--bz-comp-focus-ring-width) solid var(--bz-comp-focus-border-color);
  outline-offset: var(--bz-comp-focus-ring-offset);
}
</style>
