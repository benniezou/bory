<script setup lang="ts" name="ScmSupplierReconciliationTask">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="对账任务"
    permission="supplier:reconciliation:task:list"
    backend-path="/scm/supplier/governance"
    description="供应链数据对账任务配置与执行轮次管理。"
  />
</template>
