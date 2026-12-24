<script setup lang="ts" name="ScmSupplierAllocation">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="采购份额"
    permission="supplier:allocation:policy:list"
    backend-path="/scm/supplier/allocation"
    description="采购份额策略、策略版本及发布管理。"
  />
</template>
