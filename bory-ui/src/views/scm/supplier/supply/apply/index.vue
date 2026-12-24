<script setup lang="ts" name="ScmSupplierSupplyApply">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="供货资格申请"
    permission="supplier:supply:apply:list"
    backend-path="/scm/supplier/supply"
    description="供货资格申请、提交取消与审核启用。"
  />
</template>
