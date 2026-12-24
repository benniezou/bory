<script setup lang="ts" name="ScmSupplierImprovement">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="改善计划"
    permission="supplier:improvement:plan:list"
    backend-path="/scm/supplier/improvement"
    description="供应商改善计划、行动项、验证与关闭。"
  />
</template>
