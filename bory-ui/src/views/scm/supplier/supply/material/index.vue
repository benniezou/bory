<script setup lang="ts" name="ScmSupplierMaterial">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="物料合作"
    permission="supplier:material:list"
    backend-path="/scm/supplier/supply"
    description="维护供应商物料合作关系、启停与终止状态。"
  />
</template>
