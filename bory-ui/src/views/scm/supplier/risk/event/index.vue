<script setup lang="ts" name="ScmSupplierRiskEvent">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="风险事件"
    permission="supplier:risk:event:list"
    backend-path="/scm/supplier/risk"
    description="风险事件登记、处置动作与状态跟踪。"
  />
</template>
