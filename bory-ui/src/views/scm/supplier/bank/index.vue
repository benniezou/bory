<script setup lang="ts" name="ScmSupplierBank">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="银行账户变更"
    permission="supplier:bank:change:list"
    backend-path="/scm/supplier/bank"
    description="供应商银行账户查询与银行账户变更申请审核。"
  />
</template>
