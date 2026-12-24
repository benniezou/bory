<script setup lang="ts" name="ScmSupplierAdmissionRule">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="准入规则"
    permission="supplier:admission:rule:list"
    backend-path="/scm/supplier/admission/rule"
    description="准入规则版本配置、启用与停用管理。"
  />
</template>
