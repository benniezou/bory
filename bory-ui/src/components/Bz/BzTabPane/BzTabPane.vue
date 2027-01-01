<!--
  BzTabPane · BZ 基础组件（真实现，不包壳 Element Plus）
  对标 el-tab-pane（业务实测 272 处）：经 provide/inject（_internal/tabsContext.ts）
  向 BzTabs 注册元数据；标题按钮由 BzTabs 的 tablist 统一渲染。
  lazy（实测 46/272 ≈ 16.9%）：首次激活前不渲染内容 DOM；激活后保留（keep-alive 语义），
  未激活仅 v-show 隐藏 —— 与 EP 默认「全量渲染 + 隐藏」兼容且默认行为不变。
-->
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, useAttrs, useSlots, watch } from 'vue'
import { reportBzDiagnostics } from '../../../design-system/runtime/diagnostics.ts'
import { useBzTabsContext, type BzTabPaneRegistration } from '../_internal/tabsContext.ts'
import { nextBzId } from '../_internal/id.ts'
import type { BzTabPaneProps } from './BzTabPane.types.ts'

defineOptions({ name: 'BzTabPane', inheritAttrs: false })

const props = withDefaults(defineProps<BzTabPaneProps>(), {
  label: undefined,
  name: undefined,
  disabled: false,
  closable: undefined,
  lazy: false,
})

const attrs = useAttrs()
const slots = useSlots()
const rootRef = ref<HTMLElement | null>(null)
const ctx = useBzTabsContext()

/** 内部稳定 id：tab / tabpanel 双向 aria 关联用 */
const panelId = nextBzId('bz-tab-pane')
const tabId = `${panelId}-tab`

/** 注册名在挂载时定格（与 EP 同口径）；name 缺省回落 label，再回落内部 id */
const resolvedName = props.name ?? props.label ?? panelId

const label = computed(() => props.label ?? String(props.name ?? ''))
const disabled = computed(() => props.disabled === true)
const closable = computed(() => props.closable === true || ctx?.closable.value === true)
const active = computed(() => ctx?.activeName.value === resolvedName)

/** 注册先于渲染判定：activeName 解析需要包含本 pane */
const registration: BzTabPaneRegistration = {
  name: resolvedName,
  label,
  disabled,
  closable,
  tabId,
  panelId,
}

if (ctx) {
  ctx.register(registration)
  onBeforeUnmount(() => {
    ctx.unregister(registration)
  })
}

/** lazy 语义：未激活不渲染；一旦渲染过就保留 DOM（keep-alive） */
const rendered = ref(ctx ? !props.lazy || active.value : true)
if (ctx && props.lazy) {
  watch(active, (isActive) => {
    if (isActive && !rendered.value) rendered.value = true
  })
}

/** 独立使用（无 BzTabs 上下文）时退化为普通分组容器，不隐藏内容 */
const visible = computed(() => (ctx ? active.value : true))
const role = computed(() => (ctx ? 'tabpanel' : undefined))

onMounted(() => {
  reportBzDiagnostics({ host: rootRef.value })
})
</script>

<template>
  <div
    v-if="rendered"
    ref="rootRef"
    class="bz-tab-pane"
    v-show="visible"
    :role="role"
    :id="ctx ? panelId : undefined"
    :aria-labelledby="ctx ? tabId : undefined"
    v-bind="attrs"
  >
    <slot />
  </div>
</template>

<style scoped>
.bz-tab-pane {
  font-family: var(--bz-font-family-sans);
  font-size: var(--bz-comp-control-font-size);
  color: var(--bz-color-text-primary);
}
</style>
