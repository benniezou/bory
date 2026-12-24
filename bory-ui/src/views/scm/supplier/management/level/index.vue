<script setup lang="ts" name="ScmSupplierManagementLevel">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="管理等级"
    permission="supplier:management:level:list"
    backend-path="/scm/supplier/management"
    description="供应商管理等级及等级划分查询。"
  />
</template>
