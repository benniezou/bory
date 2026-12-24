<script setup lang="ts" name="ScmSupplierOutsourcing">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="委外协同"
    permission="supplier:outsourcing:list"
    backend-path="/scm/supplier/outsourcing"
    description="委外订单同步、进度上报与委外物料任务。"
  />
</template>
