<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

defineProps<{
  title: string
  description: string
  permission: string
  backendPath: string
}>()

const route = useRoute()
const currentRoute = computed(() => route.path)
</script>

<template>
  <div class="app-container">
    <el-card shadow="never" class="scm-module-placeholder">
      <template #header>
        <div class="placeholder-header">
          <span class="placeholder-title">{{ title }}</span>
          <el-tag type="info" effect="plain">页面骨架</el-tag>
        </div>
      </template>

      <p class="placeholder-description">{{ description }}</p>

      <el-descriptions :column="2" border>
        <el-descriptions-item label="当前路由">{{ currentRoute }}</el-descriptions-item>
        <el-descriptions-item label="权限标识">{{ permission }}</el-descriptions-item>
        <el-descriptions-item label="后端接口前缀">{{ backendPath }}</el-descriptions-item>
        <el-descriptions-item label="页面状态">待接入业务功能</el-descriptions-item>
      </el-descriptions>

      <el-empty description="页面骨架已就绪，业务功能待接入" :image-size="72" />
    </el-card>
  </div>
</template>

<style scoped>
.placeholder-header {
  display: flex;
  align-items: center;
  gap: 12px;
}

.placeholder-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.placeholder-description {
  margin: 0 0 16px;
  color: var(--el-text-color-regular);
  line-height: 1.6;
}
</style>
