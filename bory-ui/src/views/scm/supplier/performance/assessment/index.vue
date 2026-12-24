<script setup lang="ts" name="ScmSupplierPerformanceAssessment">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="绩效评价"
    permission="supplier:performance:assessment:list"
    backend-path="/scm/supplier/performance"
    description="绩效评价任务、评分结果与确认作废。"
  />
</template>
