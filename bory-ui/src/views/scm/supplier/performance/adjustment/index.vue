<script setup lang="ts" name="ScmSupplierPerformanceAdjustment">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="绩效调整"
    permission="supplier:performance:adjustment:list"
    backend-path="/scm/supplier/performance"
    description="绩效结果调整申请与复核。"
  />
</template>
