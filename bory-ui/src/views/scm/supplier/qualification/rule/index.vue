<script setup lang="ts" name="ScmSupplierQualificationRule">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="资质规则"
    permission="supplier:qualification:rule:list"
    backend-path="/scm/supplier/qualification"
    description="按业务类型配置资质要求规则及版本。"
  />
</template>
