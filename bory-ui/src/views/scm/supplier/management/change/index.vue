<script setup lang="ts" name="ScmSupplierManagementChange">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="管理等级变更"
    permission="supplier:management:change:list"
    backend-path="/scm/supplier/management"
    description="管理等级变更申请与审批。"
  />
</template>
