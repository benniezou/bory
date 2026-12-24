<script setup lang="ts" name="ScmSupplierExceptionRule">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="异常规则"
    permission="supplier:exception:rule:list"
    backend-path="/scm/supplier/exception"
    description="供应链异常规则版本配置与启停管理。"
  />
</template>
