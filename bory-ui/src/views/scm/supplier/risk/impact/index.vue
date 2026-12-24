<script setup lang="ts" name="ScmSupplierRiskImpact">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="采购影响"
    permission="supplier:risk:impact:list"
    backend-path="/scm/supplier/risk"
    description="在途采购影响识别、登记与处置决策。"
  />
</template>
