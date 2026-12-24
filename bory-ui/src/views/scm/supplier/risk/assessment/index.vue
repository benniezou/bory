<script setup lang="ts" name="ScmSupplierRiskAssessment">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="风险评估"
    permission="supplier:risk:assessment:list"
    backend-path="/scm/supplier/risk"
    description="供应商风险评估、确认与风险等级记录。"
  />
</template>
