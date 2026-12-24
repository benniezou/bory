<script setup lang="ts" name="ScmSupplierSupply">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="供货资格"
    permission="supplier:supply:list"
    backend-path="/scm/supplier/supply"
    description="供应商供货资格档案、版本及审核记录查询。"
  />
</template>
