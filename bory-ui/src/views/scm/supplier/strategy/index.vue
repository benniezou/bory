<script setup lang="ts" name="ScmSupplierStrategy">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="采购策略"
    permission="supplier:strategy:list"
    backend-path="/scm/supplier/strategy"
    description="供应商采购策略配置、版本发布与策略解析。"
  />
</template>
