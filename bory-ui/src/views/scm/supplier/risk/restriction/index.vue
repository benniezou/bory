<script setup lang="ts" name="ScmSupplierRiskRestriction">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="业务限制"
    permission="supplier:risk:restriction:list"
    backend-path="/scm/supplier/risk"
    description="供应商业务限制、发布解除与到期管理。"
  />
</template>
