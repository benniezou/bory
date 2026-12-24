<script setup lang="ts" name="ScmSupplierRiskSuspension">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="供应商暂停"
    permission="supplier:risk:suspension:list"
    backend-path="/scm/supplier/risk"
    description="供应商暂停申请、审批、取消与恢复流程。"
  />
</template>
