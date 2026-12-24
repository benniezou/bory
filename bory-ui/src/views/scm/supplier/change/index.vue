<script setup lang="ts" name="ScmSupplierChange">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="档案变更"
    permission="supplier:change:list"
    backend-path="/scm/supplier/change"
    description="供应商档案变更申请、审核与应用。"
  />
</template>
