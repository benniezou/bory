<script setup lang="ts" name="ScmSupplierQuality">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="质量协同"
    permission="supplier:quality:list"
    backend-path="/scm/supplier/quality-issue"
    description="供应商质量问题登记、响应与整改动作跟踪。"
  />
</template>
