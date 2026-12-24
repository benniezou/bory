<script setup lang="ts" name="ScmSupplierPortalIdentity">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="门户身份"
    permission="supplier:portal:identity:list"
    backend-path="/scm/supplier/portal"
    description="外部门户身份绑定、状态与授权版本管理。"
  />
</template>
