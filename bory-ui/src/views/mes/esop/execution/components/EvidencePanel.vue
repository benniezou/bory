<script setup lang="ts" name="EsopEvidencePanel">
/**
 * 区域六：证据采集（FE-05 §三）
 *
 * - 文件本体唯一走 DMS：先经统一上传接口 uploadFile（businessType=ESOP_EVIDENCE）拿 fileId，
 *   再 register 完成业务绑定；不另建 ESOP 文件存储、不绕开 DMS（V07/铁律）。
 * - 五要素：employee_id / mo_id / operation_seq / sop_version_id / taken_at——服务端从执行链补全前三项，
 *   前端必采 taken_at（拍摄/采集时间≠上传时间，断网补传两者可差数小时，V06）。
 * - 绑定失败置 FAILED 提示重采，绝不遗留"已上传未绑定"孤儿（A03-30 / FE-G45）；
 *   上传成功 ≠ 绑定成功 ≠ 步骤完成。
 * - 上传权限 evidence:upload 与复核权限 evidence:review 分权。
 */
import { listEvidenceByExecution, registerEvidence, type EsopEvidenceRegister, type MesEsopEvidence } from '@/api/mes/esop/evidence'
import { uploadFile } from '@/api/common/file/fileUploadApi'

const props = defineProps<{
  employeeId?: string
  executionId?: string
  requireEmployee: () => boolean
}>()

const { proxy } = getCurrentInstance() as any
const { mes_esop_evidence_source, mes_esop_evidence_bind_status, mes_esop_evidence_review_status } = useDict(
  'mes_esop_evidence_source',
  'mes_esop_evidence_bind_status',
  'mes_esop_evidence_review_status',
)

const list = ref<MesEsopEvidence[]>([])
const loading = ref(false)
const uploading = ref(false)
const fileInputRef = ref<HTMLInputElement>()

/** 采集表单：takenAt 默认当前时刻，允许手工改为实际拍摄时间（补传场景） */
const form = reactive<{ takenAt: string; evidenceSource: string; description: string }>({
  takenAt: nowStr(),
  evidenceSource: 'SITE_PHOTO',
  description: '',
})

function nowStr(): string {
  const d = new Date()
  const p = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

watch(
  () => props.executionId,
  (id: string | undefined) => {
    list.value = []
    if (id) loadList()
  },
)

function loadList() {
  if (!props.executionId) return
  loading.value = true
  listEvidenceByExecution(props.executionId)
    .then((res) => {
      list.value = res.data || []
    })
    .finally(() => {
      loading.value = false
    })
}

/** 选择文件 → 上传 DMS → register 绑定（同一次操作闭环，失败即提示重采） */
async function onPick(e: Event) {
  const file = (e.target as HTMLInputElement).files?.[0]
  if (e.target) (e.target as HTMLInputElement).value = ''
  if (!file) return
  if (!props.executionId) {
    proxy?.$modal.msgWarning('请先在步骤执行区打开执行单（证据必须绑定执行记录）')
    return
  }
  if (!props.requireEmployee()) return
  if (!form.takenAt) {
    proxy?.$modal.msgWarning('拍摄/采集时间（taken_at）必填，不能用上传时间代替')
    return
  }
  uploading.value = true
  try {
    // 1) 上传 DMS（仅入 TEMPORARY，必须马上绑定，不留孤儿，A03-30）
    const uploaded = await uploadFile(file, {
      businessType: 'ESOP_EVIDENCE',
      uploadPurpose: 'ESOP 现场证据',
    })
    // 2) 业务登记绑定（五要素由服务端从执行链校验补全）
    const payload: EsopEvidenceRegister = {
      executionId: props.executionId,
      fileId: uploaded.fileId,
      takenAt: form.takenAt,
      evidenceSource: form.evidenceSource,
      description: form.description || undefined,
    }
    const res = await registerEvidence(payload)
    if (res.data?.bindStatus === 'FAILED') {
      proxy?.$modal.msgError('证据绑定失败：已置 FAILED，请重新采集上传（不得遗留已上传未绑定文件）')
    } else {
      proxy?.$modal.msgSuccess('证据已上传并完成业务绑定（file_id 引用 DMS）')
      form.description = ''
    }
    loadList()
  } catch (err: any) {
    proxy?.$modal.msgError('证据采集失败：' + (err?.message || '请检查网络后重采；断网期间不得伪装成已提交'))
  } finally {
    uploading.value = false
  }
}

function evidenceTypeTag(kind: string) {
  if (kind === 'VIDEO') return 'warning'
  if (kind === 'MEASURE_REPORT') return 'info'
  return 'success'
}
</script>

<template>
  <el-card shadow="never" class="panel">
    <template #header>
      <div class="panel-header">
        <span class="panel-title">⑥ 证据采集（五要素含 taken_at）</span>
        <el-tag v-if="executionId" size="small" type="primary" effect="plain">执行单 {{ executionId }}</el-tag>
        <el-tag v-else size="small" type="info">待打开执行单</el-tag>
        <el-button size="small" :disabled="!executionId" @click="loadList">刷新</el-button>
      </div>
    </template>

    <el-alert type="info" :closable="false" class="mb8"
      title="上传成功 ≠ 绑定成功 ≠ 步骤完成；文件本体唯一走 DMS，仅存 file_id 引用；taken_at 为拍摄时间，补传时不等于上传时间" />

    <el-form inline label-width="90px">
      <el-form-item label="证据类型">
        <el-select v-model="form.evidenceSource" style="width: 150px">
          <el-option v-for="d in mes_esop_evidence_source" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="拍摄时间" required>
        <el-date-picker v-model="form.takenAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" style="width: 190px"
          placeholder="采集时刻（必填）" />
      </el-form-item>
      <el-form-item label="说明">
        <el-input v-model="form.description" style="width: 240px" maxlength="200" placeholder="简要说明（可选）" />
      </el-form-item>
      <el-form-item>
        <el-button v-hasPermi="['mes:esop:evidence:upload']" type="primary" :loading="uploading"
          :disabled="!executionId" icon="Upload" @click="fileInputRef?.click()">
          采集并绑定
        </el-button>
        <input ref="fileInputRef" type="file" accept="image/*,video/*,.pdf" style="display: none" @change="onPick" />
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="list" size="small" border>
      <el-table-column label="类型" width="120">
        <template #default="scope">
          <el-tag size="small" :type="evidenceTypeTag(scope.row.evidenceSource)">{{ scope.row.evidenceSource }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="DMS 文件引用" min-width="150" show-overflow-tooltip>
        <template #default="scope">
          <span class="mono">file_id={{ scope.row.fileId }}</span>
          <span v-if="scope.row.fileHash" class="meta-text"> hash {{ (scope.row.fileHash || '').slice(0, 8) }}…</span>
        </template>
      </el-table-column>
      <el-table-column label="拍摄时间 taken_at" prop="takenAt" width="160" />
      <el-table-column label="上传" width="160">
        <template #default="scope">
          <span class="meta-text">{{ scope.row.uploadedBy }} · {{ scope.row.uploadedAt }}</span>
        </template>
      </el-table-column>
      <el-table-column label="绑定态" width="100" align="center">
        <template #default="scope">
          <dict-tag :options="mes_esop_evidence_bind_status" :value="scope.row.bindStatus" />
        </template>
      </el-table-column>
      <el-table-column label="复核" width="110" align="center">
        <template #default="scope">
          <dict-tag :options="mes_esop_evidence_review_status" :value="scope.row.reviewStatus" />
        </template>
      </el-table-column>
      <el-table-column label="作废" width="120">
        <template #default="scope">
          <el-tag v-if="scope.row.voidedFlag" size="small" type="danger">{{ scope.row.voidReason }}</el-tag>
          <span v-else class="meta-text">-</span>
        </template>
      </el-table-column>
      <el-table-column label="说明" prop="description" min-width="120" show-overflow-tooltip />
    </el-table>
    <div class="foot-tip">
      主管复核（CONFIRMED/REJECTED）与作废走 /mes/esop/evidence/{id}/review、/void 接口（evidence:review 分权，管理侧使用）；
      证据缺失时必需证据步骤不得置 PASS。
    </div>
  </el-card>
</template>

<style scoped>
.panel {
  margin-bottom: 12px;
}
.panel-header {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.panel-title {
  font-weight: 600;
}
.mb8 {
  margin-bottom: 8px;
}
.meta-text {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.mono {
  font-family: monospace;
  font-size: 12px;
}
.foot-tip {
  margin-top: 8px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
