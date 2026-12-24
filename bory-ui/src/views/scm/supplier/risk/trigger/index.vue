<script setup lang="ts" name="ScmSupplierRiskTrigger">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="风险触发"
    permission="supplier:risk:trigger:list"
    backend-path="/scm/supplier/risk"
    description="硬触发条件配置及供应商风险触发记录。"
  />
</template>
