<script setup lang="ts" name="ScmSupplierNotification">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="业务通知"
    permission="supplier:notification:list"
    backend-path="/scm/supplier/exception"
    description="供应链业务通知记录与状态查询。"
  />
</template>
