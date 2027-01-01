<script setup lang="ts">
/**
 * BzIconButton · T-14
 * 薄壳：所有按钮行为（loading / disabled / icon-only 尺寸 / aria 校验 / spinner）
 * 全部由 BzButton 承担，本层只负责「图标位」与 label 落地。
 */
import BzButton from '../BzButton/BzButton.vue'
import BzIcon from '../BzIcon/BzIcon.vue'
import type { BzIconButtonProps } from './BzIconButton.types.ts'

defineOptions({ name: 'BzIconButton', inheritAttrs: false })

withDefaults(defineProps<BzIconButtonProps>(), {
  name: undefined,
  size: undefined,
  variant: 'secondary',
  shape: 'rounded',
  loading: false,
  disabled: false,
  nativeType: 'button',
})
</script>

<template>
  <BzButton
    icon-only
    :variant="variant"
    :shape="shape"
    :loading="loading"
    :disabled="disabled"
    :native-type="nativeType"
    :aria-label="label"
    v-bind="$attrs"
  >
    <template #icon>
      <slot name="icon">
        <BzIcon :name="name" :size="size" decorative />
      </slot>
    </template>
  </BzButton>
</template>
