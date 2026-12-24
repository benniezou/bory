<script setup lang="ts" name="ScmSupplierQualificationType">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="资质类型"
    permission="supplier:qualification:type:list"
    backend-path="/scm/supplier/qualification"
    description="维护供应商资质类型及启用状态。"
  />
</template>
