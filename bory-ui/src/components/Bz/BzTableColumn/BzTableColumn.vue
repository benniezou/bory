<!--
  BzTableColumn · BZ 基础组件（Layer 1，真实现，不包壳 Element Plus）
  职责：声明列定义。自身不产出 DOM、不产出样式类、不抛事件；
  在 setup 期向父级 BzTable 注册 { 响应式 props 代理, 作用域插槽 }，卸载时注销。
  注册放在 setup（而非 mounted）以保证初始列顺序与模板书写顺序一致。
  本目录无 <style> 块：登记表中 BzTableColumn 为空集合，列相关样式全部归 BzTable.vue。
-->
<script lang="ts">
// 模块级自增 id：跨实例共享（script setup 主体是 per-instance 的，不能放下面）
let bzTableColumnUidSeed = 0
</script>

<script setup lang="ts">
import { inject, onBeforeUnmount, useSlots } from 'vue'
import { BZ_TABLE_INJECTION_KEY } from '../BzTable/BzTable.types.ts'
import type { BzTableColumnRecord } from '../BzTable/BzTable.types.ts'
import type { BzTableColumnProps } from './BzTableColumn.types.ts'

defineOptions({ name: 'BzTableColumn', inheritAttrs: false })

const props = defineProps<BzTableColumnProps>()
const host = inject(BZ_TABLE_INJECTION_KEY, null)

if (host) {
  const slots = useSlots()
  const record: BzTableColumnRecord = {
    uid: ++bzTableColumnUidSeed,
    // 直接持有响应式 props 代理：表格在 computed 中读取即可跟随 label/width 等动态变化
    props,
    slots: {
      default: slots.default as BzTableColumnRecord['slots']['default'],
      header: slots.header as BzTableColumnRecord['slots']['header'],
    },
  }
  host.register(record)
  onBeforeUnmount(() => host.unregister(record.uid))
}
</script>

<template><!-- 列定义件：不渲染任何 DOM --></template>
