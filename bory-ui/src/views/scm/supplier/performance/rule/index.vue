<script setup lang="ts" name="ScmSupplierPerformanceRule">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="绩效规则"
    permission="supplier:performance:rule:list"
    backend-path="/scm/supplier/performance"
    description="供应商绩效规则与评分维度配置。"
  />
</template>
