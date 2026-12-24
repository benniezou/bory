<script setup lang="ts" name="ScmSupplierPortalRequest">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="门户请求"
    permission="supplier:portal:request:list"
    backend-path="/scm/supplier/portal"
    description="门户接口请求追踪与幂等校验记录。"
  />
</template>
