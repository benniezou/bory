<script setup lang="ts" name="ScmSupplierRiskRule">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="风险规则"
    permission="supplier:risk:rule:list"
    backend-path="/scm/supplier/risk"
    description="供应商风险规则配置、启用与版本管理。"
  />
</template>
