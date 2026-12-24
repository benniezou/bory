<template>
  <el-alert
    v-if="raw"
    class="insp-legacy-notice"
    type="warning"
    :closable="false"
    show-icon
  >
    <template #title>
      <span class="legacy-text">旧格式配置已原样保留：{{ raw }}</span>
    </template>
    <el-button link type="primary" size="small" @click="emit('clear')">清空旧格式配置</el-button>
  </el-alert>
</template>

<script setup lang="ts">
defineProps<{
  raw?: string
}>()

const emit = defineEmits<{
  (e: 'clear'): void
}>()
</script>

<style scoped>
.insp-legacy-notice {
  margin-bottom: 8px;
}

.legacy-text {
  word-break: break-all;
}
</style>
