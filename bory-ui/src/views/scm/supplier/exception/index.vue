<script setup lang="ts" name="ScmSupplierException">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="异常中心"
    permission="supplier:exception:list"
    backend-path="/scm/supplier/exception"
    description="异常登记、指派、响应动作、升级与关联。"
  />
</template>
