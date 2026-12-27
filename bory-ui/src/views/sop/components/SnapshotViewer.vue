<script setup lang="ts" name="SopSnapshotViewer">
/**
 * SOP 内容快照查看器（FE-01-04 / FE-01 验收 7）
 * 按 sop_content_snapshot（content_hash 内容寻址）还原展示，不读当前最新内容。
 * 快照 JSON 四段式：{ schema, base, steps[], media[] }（雪花ID为字符串）。
 */
import { parseContentSnapshot } from '../shared'
import type { SopContentSnapshot } from '@/api/sop/types'

const props = defineProps<{
  snapshot?: SopContentSnapshot | null
  loading?: boolean
}>()

const parsed = computed(() => parseContentSnapshot(props.snapshot?.content))

const stepTypeLabel: Record<string, string> = {
  TEXT: '文字',
  IMAGE: '图片',
  VIDEO: '视频',
  PARAMETER: '参数',
  CHECKLIST: '检查清单',
  WARNING: '警告',
  CONFIRM: '确认',
  QMS_REFERENCE: '质检引用',
}
const mediaKindLabel: Record<string, string> = { IMAGE: '图片', VIDEO: '视频', PDF: 'PDF' }
</script>

<template>
  <div v-loading="props.loading">
    <el-alert v-if="!props.snapshot" type="info" :closable="false" show-icon title="该版本尚无内容快照（提交审核时由服务端固化）。" />
    <template v-else>
      <el-descriptions :column="2" border size="small" style="margin-bottom: 12px">
        <el-descriptions-item label="内容哈希（content_hash）">
          <el-text type="primary" size="small">{{ props.snapshot.contentHash || '-' }}</el-text>
        </el-descriptions-item>
        <el-descriptions-item label="快照结构版本">{{ props.snapshot.snapshotSchemaVersion || '-' }}</el-descriptions-item>
        <el-descriptions-item label="生成来源">{{ props.snapshot.generatedBy || '-' }}</el-descriptions-item>
        <el-descriptions-item label="体积（字节）">{{ props.snapshot.byteSize ?? '-' }}</el-descriptions-item>
      </el-descriptions>
      <template v-if="parsed">
        <el-descriptions :column="2" border size="small" title="基准（base）" style="margin-bottom: 12px">
          <el-descriptions-item label="SOP 编号">{{ parsed.base?.sopCode || '-' }}</el-descriptions-item>
          <el-descriptions-item label="SOP 名称">{{ parsed.base?.sopName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="版本编号">{{ parsed.base?.versionNo || '-' }}</el-descriptions-item>
          <el-descriptions-item label="风险等级">{{ parsed.base?.riskLevel || '-' }}</el-descriptions-item>
        </el-descriptions>
        <div class="snapshot-section-title">步骤（steps，共 {{ parsed.steps?.length || 0 }} 步）</div>
        <el-table :data="parsed.steps || []" border size="small" style="margin-bottom: 12px">
          <el-table-column label="组" prop="stepGroup" width="90" show-overflow-tooltip />
          <el-table-column label="步号" prop="stepNo" width="60" align="center" />
          <el-table-column label="名称" prop="stepTitle" min-width="130" show-overflow-tooltip />
          <el-table-column label="类型" width="90" align="center">
            <template #default="scope">{{ stepTypeLabel[scope.row.stepType] || scope.row.stepType || '-' }}</template>
          </el-table-column>
          <el-table-column label="内容/要求" min-width="180" show-overflow-tooltip>
            <template #default="scope">{{ scope.row.contentText || '-' }}</template>
          </el-table-column>
          <el-table-column label="警告" min-width="120" show-overflow-tooltip>
            <template #default="scope">{{ scope.row.warningText || '-' }}</template>
          </el-table-column>
          <el-table-column label="参数区间" width="140" align="center">
            <template #default="scope">
              <span v-if="scope.row.paramName || scope.row.paramCode">
                {{ scope.row.lowerLimit }} ~ {{ scope.row.upperLimit }} {{ scope.row.unit || '' }}
              </span>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="属性" width="130" align="center">
            <template #default="scope">
              <el-tag v-if="scope.row.mustRead === 1" size="small" style="margin-right: 2px">必读</el-tag>
              <el-tag v-if="scope.row.confirmRequired === 1" size="small" type="warning" style="margin-right: 2px">确认</el-tag>
              <el-tag v-if="scope.row.evidenceRequired === 1" size="small" type="info" style="margin-right: 2px">证据</el-tag>
              <el-tag v-if="scope.row.safetyCriticalFlag === 1" size="small" type="danger">安全关键</el-tag>
            </template>
          </el-table-column>
        </el-table>
        <div class="snapshot-section-title">资料（media，共 {{ parsed.media?.length || 0 }} 项，仅存 DMS 引用）</div>
        <el-table :data="parsed.media || []" border size="small">
          <el-table-column label="序" prop="sortNo" width="50" align="center" />
          <el-table-column label="显示名" prop="title" min-width="130" show-overflow-tooltip />
          <el-table-column label="类型" width="80" align="center">
            <template #default="scope">{{ mediaKindLabel[scope.row.mediaKind] || scope.row.mediaKind || '-' }}</template>
          </el-table-column>
          <el-table-column label="角色" prop="mediaRole" width="90" align="center" />
          <el-table-column label="fileId" prop="fileId" width="150" show-overflow-tooltip />
          <el-table-column label="fileVersionId" prop="fileVersionId" width="150" show-overflow-tooltip />
          <el-table-column label="fileHash（发布断言）" prop="fileHash" min-width="160" show-overflow-tooltip>
            <template #default="scope">{{ scope.row.fileHash || '发布时点断言' }}</template>
          </el-table-column>
        </el-table>
      </template>
      <el-alert v-else type="warning" :closable="false" show-icon title="快照 JSON 解析失败，请核对 snapshotSchemaVersion。" />
    </template>
  </div>
</template>

<style scoped>
.snapshot-section-title {
  font-weight: 600;
  margin: 8px 0 6px;
}
</style>
