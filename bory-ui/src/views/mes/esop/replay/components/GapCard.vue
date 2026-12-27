<script setup lang="ts" name="EsopReplayGapCard">
/**
 * 数据缺口占位卡：后端确无端点支撑的信息项，前端不臆造，统一以本卡呈现。
 * 上屏纪律：标注缺口编号（FE-Gxx）与恢复条件，替代值一律显式置灰。
 */
withDefaults(
  defineProps<{
    title: string
    /** 缺口/待裁编号，如 FE-G61 */
    gapNo?: string
    /** 影响的上屏信息 */
    detail?: string
    /** 恢复条件说明 */
    pending?: string
  }>(),
  { gapNo: '', detail: '', pending: '' },
)
</script>

<template>
  <div class="gap-card">
    <div class="gap-card__head">
      <el-tag type="warning" size="small" effect="plain">数据缺口</el-tag>
      <span class="gap-card__title">{{ title }}</span>
      <span v-if="gapNo" class="gap-card__no">{{ gapNo }}</span>
    </div>
    <p v-if="detail" class="gap-card__detail">{{ detail }}</p>
    <p v-if="pending" class="gap-card__pending">恢复条件：{{ pending }}</p>
  </div>
</template>

<style scoped>
.gap-card {
  border: 1px dashed var(--el-border-color);
  border-radius: 6px;
  background: var(--el-fill-color-lighter);
  padding: 10px 12px;
  color: var(--el-text-color-secondary);
}
.gap-card__head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.gap-card__title {
  font-weight: 600;
  color: var(--el-text-color-primary);
}
.gap-card__no {
  font-size: 12px;
  color: var(--el-color-warning);
}
.gap-card__detail,
.gap-card__pending {
  margin: 6px 0 0;
  font-size: 12px;
  line-height: 1.6;
}
</style>
