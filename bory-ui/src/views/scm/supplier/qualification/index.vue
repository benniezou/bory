<script setup lang="ts" name="ScmSupplierQualification">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="供应商资质"
    permission="supplier:qualification:list"
    backend-path="/scm/supplier/qualification"
    description="维护供应商资质档案、提交审核与有效性应用。"
  />
</template>
