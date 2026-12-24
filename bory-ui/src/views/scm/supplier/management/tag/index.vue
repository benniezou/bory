<script setup lang="ts" name="ScmSupplierManagementTag">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="管理标签"
    permission="supplier:management:tag:list"
    backend-path="/scm/supplier/management"
    description="管理标签配置、分配及标签关系维护。"
  />
</template>
