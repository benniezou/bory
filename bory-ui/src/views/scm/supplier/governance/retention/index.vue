<script setup lang="ts" name="ScmSupplierRetention">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="数据保留策略"
    permission="supplier:retention:list"
    backend-path="/scm/supplier/governance"
    description="数据保留策略版本与归档保留配置查询。"
  />
</template>
