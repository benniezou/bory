<script setup lang="ts" name="ScmSupplierOrder">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="供应商订单"
    permission="supplier:order:list"
    backend-path="/scm/supplier/order"
    description="供应商订单协同、同步、确认与审核。"
  />
</template>
