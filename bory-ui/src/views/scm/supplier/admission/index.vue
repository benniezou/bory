<script setup lang="ts" name="ScmSupplierAdmission">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="准入申请"
    permission="supplier:admission:list"
    backend-path="/scm/supplier/admission"
    description="供应商准入申请、提交撤回与审核处理。"
  />
</template>
