<script setup lang="ts" name="ScmSupplierDeliveryPlan">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="交付计划"
    permission="supplier:delivery:list"
    backend-path="/scm/supplier/delivery-plan"
    description="供应商交付计划创建与计划版本管理。"
  />
</template>
