<script setup lang="ts" name="ScmSupplierDeliveryAppointment">
import ScmModulePlaceholder from '@/views/scm/supplier/components/ScmModulePlaceholder.vue'
</script>

<template>
  <ScmModulePlaceholder
    title="送货预约"
    permission="supplier:delivery:list"
    backend-path="/scm/supplier/delivery-appointment"
    description="送货资源与送货预约创建及审核。"
  />
</template>
