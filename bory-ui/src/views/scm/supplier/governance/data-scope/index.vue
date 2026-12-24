<script setup lang="ts" name="ScmSupplierDataScope">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="数据范围规则"
    permission="supplier:datascope:rule:list"
    backend-path="/scm/supplier/governance"
    description="数据范围规则版本、范围明细与授权撤销管理。"
  />
</template>
