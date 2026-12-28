<script setup lang="ts" name="EsopReplaySopVersion">
/**
 * FE-07-04 SOP 版本回放 —— 显示当时版本内容，不自动替换为最新版（H02/FE-T59）
 * - 数据源：GET /sop/standard/version/{versionId}（档案） + /version/{versionId}/content（内容快照，content_hash 举证）
 * - 内容取自快照 JSON（steps/medias），只读渲染；参数标准上下限即 K08「当时标准」的取数源
 * - 版本差异查看（FE-07-04 原文要求）与 FE-G07/G64 属同一件事，未裁定 → 置灰注明，不做半成品 diff
 */
import type { EsopSnapshotContent } from './types'
import { replayGetSopVersion, replayGetSopVersionContent } from '@/api/mes/esop/replay'
import GapCard from './GapCard.vue'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{ versionId: string }>()

const canReadVersion = computed(() =>
  checkPermi(['sop:standard:query', 'sop:standard:edit', 'sop:standard:approve', 'mes:esop:replay:query']),
)
const canReadContent = computed(() => checkPermi(['sop:standard:version', 'mes:esop:replay:query']))

const loading = ref(false)
const version = ref<Record<string, unknown>>()
const content = ref<EsopSnapshotContent>()

async function load() {
  if (!props.versionId) return
  if (!canReadVersion.value && !canReadContent.value) {
    version.value = undefined
    content.value = undefined
    return
  }
  loading.value = true
  try {
    const [v, c] = await Promise.all([
      canReadVersion.value ? replayGetSopVersion(props.versionId) : Promise.resolve(null),
      canReadContent.value ? replayGetSopVersionContent(props.versionId) : Promise.resolve(null),
    ])
    version.value = v?.data
    if (c) {
      const data: any = c.data || {}
      content.value = {
        version: data.version,
        steps: Array.isArray(data.steps) ? data.steps : [],
        medias: Array.isArray(data.medias) ? data.medias : [],
      }
    } else {
      content.value = undefined
    }
  } finally {
    loading.value = false
  }
}

watch(() => props.versionId, load, { immediate: true })

/** 参数标准区间文本（避免模板内多重插值歧义） */
function limitsText(row: Record<string, any>): string {
  const lo = row.lowerLimit == null ? '-' : row.lowerLimit
  const up = row.upperLimit == null ? '-' : row.upperLimit
  return `${row.paramCode}：[${lo}, ${up}] ${row.unit || ''}`
}
</script>

<template>
  <div v-loading="loading">
    <el-alert type="info" :closable="false" class="mb8">
      <template #title>本回放锁定 <b>versionId={{ versionId }}</b> 的不可变内容快照（H02）；即使该 SOP 已发新版或已废止（RETIRED 不物理删，H04 派生纪律），此处仍还原当时内容。</template>
    </el-alert>
    <el-alert v-if="!canReadVersion && !canReadContent" type="warning" :closable="false" class="mb8">
      <template #title>
        当前账号缺少 SOP 版本追溯权限（需 mes:esop:replay:query，或 sop:standard:query/edit/approve 与 sop:standard:version 组合），未发起版本与内容请求。
      </template>
    </el-alert>
    <el-alert v-else-if="!canReadVersion || !canReadContent" type="warning" :closable="false" class="mb8">
      <template #title>
        <template v-if="!canReadVersion">缺少版本档案查询权限，仅展示内容快照；</template>
        <template v-if="!canReadContent">缺少 SOP 版本内容快照权限，仅展示版本档案；</template>
      </template>
    </el-alert>

    <el-descriptions :column="4" border size="small">
      <el-descriptions-item label="版本编号">{{ (version as any)?.versionNo || (content?.version as any)?.versionNo || '-' }}</el-descriptions-item>
      <el-descriptions-item label="SOP 编号">{{ (content?.version as any)?.sopCode || (version as any)?.sopCode || '-' }}</el-descriptions-item>
      <el-descriptions-item label="版本状态">{{ (version as any)?.status || (content?.version as any)?.status || '-' }}</el-descriptions-item>
      <el-descriptions-item label="content_hash（举证）">
        <span class="hash">{{ (content as any)?.contentHash || (version as any)?.contentHash || '-' }}</span>
      </el-descriptions-item>
    </el-descriptions>

    <div class="sec-title">当时步骤内容（{{ content?.steps.length || 0 }} 步）</div>
    <el-table :data="content?.steps || []" border size="small">
      <el-table-column label="#" prop="stepNo" width="50" />
      <el-table-column label="分组" prop="stepGroup" width="110" show-overflow-tooltip />
      <el-table-column label="步骤标题" prop="stepTitle" min-width="180" show-overflow-tooltip />
      <el-table-column label="内容" prop="contentText" min-width="220" show-overflow-tooltip />
      <el-table-column label="警示" prop="warningText" min-width="140" show-overflow-tooltip>
        <template #default="scope">
          <el-text v-if="scope.row.warningText" type="danger">{{ scope.row.warningText }}</el-text>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="属性" width="210">
        <template #default="scope">
          <el-tag v-if="scope.row.safetyCriticalFlag" size="small" type="danger" effect="plain">安全关键</el-tag>
          <el-tag v-if="scope.row.requiredFlag || scope.row.confirmRequired" size="small" effect="plain" class="ml4">需确认</el-tag>
          <el-tag v-if="scope.row.evidenceRequired" size="small" effect="plain" class="ml4">需证据</el-tag>
          <el-tag v-if="scope.row.mustRead" size="small" effect="plain" class="ml4">必读</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="参数标准（当时）" width="200">
        <template #default="scope">
          <span v-if="scope.row.paramCode">{{ limitsText(scope.row) }}</span>
          <span v-else>-</span>
        </template>
      </el-table-column>
    </el-table>

    <div class="sec-title">当时资料引用（{{ content?.medias.length || 0 }} 项，DMS 引用非文件本体）</div>
    <el-table :data="content?.medias || []" border size="small">
      <el-table-column label="类型" prop="mediaKind" width="90" />
      <el-table-column label="角色" prop="mediaRole" width="110" />
      <el-table-column label="标题" prop="title" min-width="160" show-overflow-tooltip />
      <el-table-column label="fileId / fileVersionId" width="200">
        <template #default="scope">{{ scope.row.fileId }} / {{ scope.row.fileVersionId }}</template>
      </el-table-column>
      <el-table-column label="file_hash（举证）" prop="fileHash" min-width="160" show-overflow-tooltip />
    </el-table>

    <GapCard
      class="mt8"
      title="版本差异查看（当时版 vs 新版）"
      gap-no="FE-G07 / FE-G64（同一件事，统一裁定）"
      detail="原文要求保留版本差异查看；版本差异查询后端登记为二期且两页不得各写一套，当前不做半成品对比，仅在上方锁定展示当时版原文。"
      pending="FE-G07 与 FE-G64 一并裁定 + 差异端点"
    />
  </div>
</template>

<style scoped>
.mb8 {
  margin-bottom: 8px;
}
.mt8 {
  margin-top: 8px;
}
.sec-title {
  font-weight: 600;
  margin: 14px 0 8px;
}
.hash {
  font-family: monospace;
  font-size: 12px;
}
.ml4 {
  margin-left: 4px;
}
</style>
