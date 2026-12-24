<script setup lang="ts" name="ScmSupplierReconciliationDetail">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="对账明细"
    permission="supplier:reconciliation:detail:list"
    backend-path="/scm/supplier/governance"
    description="对账明细差异查看与处理建议记录。"
  />
</template>
