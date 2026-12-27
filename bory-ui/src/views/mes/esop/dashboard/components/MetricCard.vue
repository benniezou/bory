<script setup lang="ts" name="EsopDashMetricCard">
/**
 * 指标卡：值 + 口径标注（BI01 时间轴类型 / BI02 分母）+ 指标字典七要素悬浮说明（FE-08 BI07/指标字典强制交付物）
 * gap=true 时数值区显示「数据缺口」而不是 0/—，防止空壳数字被当作真实统计。
 */
withDefaults(
  defineProps<{
    title: string
    value?: string | number
    unit?: string
    /** 口径标注（一行） */
    caliber?: string
    /** 指标字典七要素 */
    dict?: {
      formula: string
      scope: string
      exclude: string
      source: string
      timeAxis: string
      dictVersion: string
      effectiveRange: string
    }
    gap?: boolean
    gapNo?: string
    tone?: 'primary' | 'success' | 'warning' | 'danger'
  }>(),
  { value: undefined, unit: '', caliber: '', gap: false, gapNo: '', tone: 'primary' },
)
</script>

<template>
  <div class="m-card" :class="{ 'm-card--gap': gap }">
    <div class="m-card__head">
      <span class="m-card__title">{{ title }}</span>
      <el-tooltip v-if="dict" placement="top" effect="light">
        <template #content>
          <div class="dict-pop">
            <div><b>指标字典（七要素）</b></div>
            <div>计算公式：{{ dict.formula }}</div>
            <div>统计范围：{{ dict.scope }}</div>
            <div>排除条件：{{ dict.exclude }}</div>
            <div>数据来源：{{ dict.source }}</div>
            <div>时间轴类型：{{ dict.timeAxis }}</div>
            <div>口径版本号：{{ dict.dictVersion }}</div>
            <div>生效区间：{{ dict.effectiveRange }}</div>
          </div>
        </template>
        <el-icon class="m-card__info"><QuestionFilled /></el-icon>
      </el-tooltip>
    </div>
    <div v-if="gap" class="m-card__gap">
      <el-tag type="warning" size="small" effect="plain">数据缺口</el-tag>
      <span>{{ gapNo || '无端点支撑，不出数' }}</span>
    </div>
    <div v-else class="m-card__value" :class="`is-${tone}`">
      {{ value ?? '-' }}<span class="m-card__unit">{{ unit }}</span>
    </div>
    <div v-if="caliber" class="m-card__caliber">{{ caliber }}</div>
  </div>
</template>

<style scoped>
.m-card {
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 8px;
  padding: 12px 14px;
  background: var(--el-bg-color);
  min-height: 110px;
}
.m-card--gap {
  border-style: dashed;
  background: var(--el-fill-color-lighter);
}
.m-card__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.m-card__title {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.m-card__info {
  cursor: pointer;
  color: var(--el-text-color-placeholder);
}
.m-card__value {
  font-size: 26px;
  font-weight: 700;
  margin-top: 8px;
}
.m-card__value.is-primary { color: var(--el-color-primary); }
.m-card__value.is-success { color: var(--el-color-success); }
.m-card__value.is-warning { color: var(--el-color-warning); }
.m-card__value.is-danger { color: var(--el-color-danger); }
.m-card__unit {
  font-size: 12px;
  font-weight: 400;
  margin-left: 4px;
  color: var(--el-text-color-secondary);
}
.m-card__gap {
  margin-top: 12px;
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.m-card__caliber {
  margin-top: 8px;
  font-size: 11px;
  line-height: 1.5;
  color: var(--el-text-color-placeholder);
}
.dict-pop {
  max-width: 320px;
  font-size: 12px;
  line-height: 1.7;
}
</style>
