<script setup lang="ts" name="ScmSupplierStateLog">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="状态转换日志"
    permission="supplier:statelog:list"
    backend-path="/scm/supplier/governance"
    description="业务对象状态转换历史审计查询。"
  />
</template>
