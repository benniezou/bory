<script setup lang="ts" name="ScmSupplierAsn">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="供应商ASN"
    permission="supplier:delivery:list"
    backend-path="/scm/supplier/asn"
    description="供应商 ASN 创建、提交、修订与收货反馈。"
  />
</template>
