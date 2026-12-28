<template>
  <div v-if="guidance" class="request-guidance" :data-kind="guidance.kind">
    <el-alert :type="alertType" :closable="false" show-icon>
      <template #title>
        <span class="request-guidance__title">{{ guidance.title }}</span>
        <el-tag v-if="guidance.currentStatusLabel" size="small" type="warning" effect="plain" class="request-guidance__status">
          当前状态：{{ guidance.currentStatusLabel }}
        </el-tag>
      </template>
      <div class="request-guidance__reason">{{ guidance.reason }}</div>
      <div v-if="guidance.traceId" class="request-guidance__trace">
        追踪号：<code>{{ guidance.traceId }}</code>
      </div>
      <div v-if="guidance.actions.length > 0" class="request-guidance__actions">
        <el-button
          v-for="action in guidance.actions"
          :key="action.key"
          size="small"
          @click="emit('action', action)"
        >
          {{ action.label }}
        </el-button>
      </div>
    </el-alert>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { RequestErrorGuidance, RequestGuidanceAction } from '@/utils/requestGuidance'

const props = defineProps<{
  guidance: RequestErrorGuidance | null
}>()

const emit = defineEmits<{
  (event: 'action', action: RequestGuidanceAction): void
}>()

const alertType = computed<'error' | 'warning' | 'info'>(() => {
  const kind = props.guidance?.kind
  if (kind === 'STATUS_CONFLICT' || kind === 'NOT_FOUND') return 'warning'
  if (kind === 'SESSION_EXPIRED') return 'info'
  return 'error'
})
</script>

<style scoped>
.request-guidance {
  margin-bottom: 12px;
}

.request-guidance__title {
  font-weight: 600;
}

.request-guidance__status {
  margin-left: 8px;
}

.request-guidance__reason {
  margin-top: 4px;
  line-height: 1.6;
}

.request-guidance__trace {
  margin-top: 6px;
  color: var(--text-muted);
  font-size: 12px;
}

.request-guidance__trace code {
  font-family: var(--font-mono, monospace);
}

.request-guidance__actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 8px;
}
</style>
