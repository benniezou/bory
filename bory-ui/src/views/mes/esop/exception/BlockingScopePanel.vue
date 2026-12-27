<script setup lang="ts" name="EsopBlockingScopePanel">
/**
 * 阻断范围视图（§五：四级 × 三族分策）
 *
 * - 四级：L1 步骤 / L2 作业 / L3 设备模具 / L4 生产范围；一期仅 L1/L2 有载体
 * - L3/L4 跨域门禁无载体（FE-G49）：本视图为只读展示 + 占位说明，
 *   待阻断对象表 / 授权人 / 解除条件 / 影响面快照落地后接 GET /{id}/blocking-scope
 * - 硬约束：阻断范围必须有业务依据，不能由前端自行决定；扩大/缩小只能由专业规则与授权人员确定
 */
import type { MesEsopIssue } from '@/api/mes/esop/issue'
import { BLOCKING_LEVELS, FAMILY_POLICIES } from './constants'

const props = defineProps<{ issue?: MesEsopIssue }>()

/** 三族归属（展示口径；实际阻断行为由后端规则决定，不由前端判断，FE-G50） */
const familyOf = computed(() => {
  const t = props.issue?.issueType
  if (!t) return null
  return { label: 'SOP / 执行族', policy: '按门禁规则阻断该步骤或作业（L1/L2）', tag: 'warning' as const }
})
</script>

<template>
  <div>
    <el-table :data="BLOCKING_LEVELS" size="small" border>
      <el-table-column prop="level" label="级别" width="70" align="center">
        <template #default="s">
          <el-tag :type="issue?.blockingLevel === s.row.level ? 'danger' : 'info'" size="small">{{ s.row.level }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="scope" label="阻断范围" width="130" />
      <el-table-column prop="example" label="示例" min-width="150" />
      <el-table-column prop="impact" label="影响面" min-width="150" />
      <el-table-column label="载体状态" width="120" align="center">
        <template #default="s">
          <el-tag v-if="s.row.supported" type="success" size="small">一期支持</el-tag>
          <el-tooltip v-else content="L3/L4 属跨域门禁：影响其他工单，须专业授权 + 影响面清单 + 解除条件；基线无此模型（FE-G49/D27），登记接口拒绝非 L1/L2" placement="top">
            <el-tag type="info" size="small">无载体·占位</el-tag>
          </el-tooltip>
        </template>
      </el-table-column>
    </el-table>

    <div v-if="issue" class="cur">
      本异常阻断级别：
      <template v-if="issue.blockingLevel">
        <el-tag type="danger" size="small">{{ issue.blockingLevel }}</el-tag>
        <span v-if="familyOf">（{{ familyOf.label }}：{{ familyOf.policy }}）</span>
      </template>
      <el-tag v-else type="info" size="small">未设阻断</el-tag>
      <span class="tip">当前行阻断解除（resume）后执行单 SUSPENDED→IN_PROGRESS 须重新校验上下文（FE-G56，联动载体待 MES 侧落地）。</span>
    </div>

    <el-divider content-position="left">三族分策（U06：OBSERVE 只约束匹配类，安全类立即阻断不受豁免）</el-divider>
    <el-table :data="FAMILY_POLICIES" size="small" border>
      <el-table-column prop="family" label="异常族" min-width="220" />
      <el-table-column prop="policy" label="首期策略" min-width="220" />
      <el-table-column prop="basis" label="依据" width="180" />
    </el-table>

    <el-alert type="info" :closable="false" show-icon style="margin-top: 8px">
      <template #title>影响面查询占位</template>
      L3/L4 的跨工单/跨设备影响面清单依赖 GET /mes/esop/exception/{id}/blocking-scope（后端未提供，FE-G49 裁定后接入）；
      生产协调无权扩大或缩小阻断范围，阻断范围必须有明确业务依据。
    </el-alert>
  </div>
</template>

<style scoped>
.cur {
  margin-top: 8px;
  font-size: 13px;
}
.tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-left: 8px;
}
</style>
