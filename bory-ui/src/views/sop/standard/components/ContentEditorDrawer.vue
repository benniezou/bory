<script setup lang="ts" name="SopContentEditorDrawer">
/**
 * SOP 内容编辑器（FE-01-03，步骤式）
 *
 * - 形态：左侧步骤列表（按工步分组、可上下调序），右侧当前步骤编辑区；不用超长富文本框。
 * - 仅 DRAFT 可编辑（服务端守卫）；REVIEWING 起内容冻结，发布后整行内容列不可改，
 *   修改一律「基于历史版本创建新版本」。
 * - 保存 = 全量替换（PUT /sop/standard/version/{versionId}/steps，uk(version_id, step_no)，序号 10 步进）。
 * - 媒体三型 IMAGE/VIDEO/PDF，只存 DMS 引用（fileId/fileVersionId/fileHash 断言，X06）；
 *   DMS 目录/版本链路 P0 未修复前上传不可用，本页只做引用登记。
 * - 保存草稿后由服务端在提交审核时生成内容寻址快照（content_hash）；页面提供最近快照只读回显。
 */
import type { SopMedia, SopStep, SopVersionDetailVO } from '@/api/sop/types'
import { getVersionContent, getVersionDetail, saveMedias, saveSteps } from '@/api/sop/standard'
import SnapshotViewer from '../../components/SnapshotViewer.vue'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{
  modelValue: boolean
  versionId?: string
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', v: boolean): void
  (e: 'changed'): void
}>()

const { proxy } = getCurrentInstance() as any
const { sop_step_type, sop_media_kind, sop_media_role } = useDict('sop_step_type', 'sop_media_kind', 'sop_media_role')

const activeTab = ref('steps')
const canViewSnapshot = computed(() => checkPermi(['sop:standard:version', 'mes:esop:replay:query']))
const loading = ref(false)
const saving = ref(false)
const detail = ref<SopVersionDetailVO>({})
const steps = ref<SopStep[]>([])
const medias = ref<SopMedia[]>([])
const currentIdx = ref(-1)
const dirtySteps = ref(false)
const dirtyMedias = ref(false)

/** 已有快照（草稿轮次可能为空；提交审核时服务端固化） */
const snapshot = ref<any>(null)
const snapshotLoading = ref(false)

const currentStep = computed(() => steps.value[currentIdx.value])

/** 按分组序 + stepNo 展示（编辑仍保存原始数组全量替换） */
const groupedSteps = computed(() => {
  const groups: Record<string, Array<{ step: SopStep; idx: number }>> = {}
  steps.value.forEach((step: SopStep, idx: number) => {
    const key = step.stepGroup || '未分组'
    ;(groups[key] = groups[key] || []).push({ step, idx })
  })
  return Object.entries(groups).map(([group, items]) => ({
    group,
    items: items.sort((a, b) => (a.step.stepNo || 0) - (b.step.stepNo || 0)),
  }))
})

async function load() {
  if (!props.versionId) return
  loading.value = true
  try {
    const res = await getVersionDetail(props.versionId)
    detail.value = res.data || {}
    steps.value = [...(detail.value.steps || [])].sort((a, b) => (a.stepNo || 0) - (b.stepNo || 0))
    medias.value = [...(detail.value.media || [])].sort((a, b) => (a.sortNo || 0) - (b.sortNo || 0))
    currentIdx.value = steps.value.length ? 0 : -1
    dirtySteps.value = false
    dirtyMedias.value = false
    if (detail.value.version?.versionStatus && detail.value.version.versionStatus !== 'DRAFT') {
      proxy?.$modal.msgWarning('该版本非草稿（' + detail.value.version.versionStatus + '），内容已冻结，仅可查看。')
    }
  } finally {
    loading.value = false
  }
}

async function loadSnapshot() {
  if (!props.versionId || snapshot.value || !canViewSnapshot.value) return
  snapshotLoading.value = true
  try {
    const res = await getVersionContent(props.versionId).catch(() => null)
    snapshot.value = res?.data || null
  } finally {
    snapshotLoading.value = false
  }
}

const editable = computed(() => detail.value.version?.versionStatus === 'DRAFT')

function nextStepNo(): number {
  const max = steps.value.reduce((acc: number, s: SopStep) => Math.max(acc, s.stepNo || 0), 0)
  return max ? max + 10 : 10
}

function addStep() {
  steps.value.push({
    stepNo: nextStepNo(),
    stepGroup: currentStep.value?.stepGroup,
    stepTitle: '',
    stepType: 'TEXT',
    contentText: '',
    mustRead: 1,
    confirmRequired: 0,
    evidenceRequired: 0,
    safetyCriticalFlag: 0,
  })
  dirtySteps.value = true
  currentIdx.value = steps.value.length - 1
}

function removeStep(idx: number) {
  proxy?.$modal
    .confirm(`删除步骤「${steps.value[idx]?.stepTitle || steps.value[idx]?.stepNo}」？保存后生效（全量替换）。`)
    .then(() => {
      steps.value.splice(idx, 1)
      dirtySteps.value = true
      currentIdx.value = Math.min(currentIdx.value, steps.value.length - 1)
    })
    .catch(() => {})
}

/** 组内上移/下移：交换 stepNo（序号即排序） */
function moveStep(idx: number, delta: number) {
  const target = idx + delta
  if (target < 0 || target >= steps.value.length) return
  const a = steps.value[idx]
  const b = steps.value[target]
  if (a.stepGroup === b.stepGroup && a.stepNo != null && b.stepNo != null) {
    const tmp = a.stepNo
    a.stepNo = b.stepNo
    b.stepNo = tmp
  } else {
    steps.value.splice(idx, 1)
    steps.value.splice(target, 0, a)
  }
  dirtySteps.value = true
  currentIdx.value = target
}

async function persistSteps() {
  if (!props.versionId) return
  const invalid = steps.value.find((s: SopStep) => !s.stepNo || s.stepTitle === undefined)
  if (invalid) {
    proxy?.$modal.msgWarning('每个步骤必须包含序号与名称')
    return false
  }
  const dup = new Set<number>()
  for (const s of steps.value) {
    if (dup.has(s.stepNo!)) {
      proxy?.$modal.msgWarning(`步骤序号重复：${s.stepNo}`)
      return false
    }
    dup.add(s.stepNo!)
  }
  await saveSteps(
    props.versionId,
    steps.value.map((s: SopStep) => ({ ...s, id: undefined, versionId: props.versionId, version: undefined })),
  )
  dirtySteps.value = false
  return true
}

async function persistMedias() {
  if (!props.versionId) return
  const bad = medias.value.find((m: SopMedia) => !m.fileId)
  if (bad) {
    proxy?.$modal.msgWarning('资料必须挂接 DMS fileId（文件本体走 DMS，SOP 只存引用）')
    return false
  }
  await saveMedias(
    props.versionId,
    medias.value.map((m: SopMedia) => ({ ...m, id: undefined, versionId: props.versionId, version: undefined })),
  )
  dirtyMedias.value = false
  return true
}

async function handleSave() {
  if (!dirtySteps.value && !dirtyMedias.value) {
    proxy?.$modal.msg('无未保存修改')
    return
  }
  saving.value = true
  try {
    if (dirtySteps.value && !(await persistSteps())) return
    if (dirtyMedias.value && !(await persistMedias())) return
    proxy?.$modal.msgSuccess('草稿已保存')
    snapshot.value = null
    await load()
    emit('changed')
  } finally {
    saving.value = false
  }
}

// ===== 资料编辑（引用登记） =====
const mediaVisible = ref(false)
const mediaForm = reactive<SopMedia>({})
function addMedia() {
  Object.assign(mediaForm, {
    fileId: undefined,
    fileVersionId: undefined,
    mediaKind: 'IMAGE',
    mediaRole: 'STEP',
    title: '',
    sortNo: (medias.value.reduce((acc: number, m: SopMedia) => Math.max(acc, m.sortNo || 0), 0) || 0) + 1,
    relatedStepId: currentStep.value?.id,
  })
  mediaVisible.value = true
}
function confirmMedia() {
  if (!mediaForm.fileId) {
    proxy?.$modal.msgWarning('fileId 必填（DMS 文件本体ID）')
    return
  }
  medias.value = [...medias.value, { ...mediaForm }]
  dirtyMedias.value = true
  mediaVisible.value = false
}
function removeMedia(idx: number) {
  medias.value.splice(idx, 1)
  dirtyMedias.value = true
}

watch(
  () => props.modelValue,
  (v: boolean) => {
    if (v) {
      activeTab.value = 'steps'
      snapshot.value = null
      load()
    }
  },
)
watch(activeTab, (tab: string) => {
  if (tab === 'snapshot' && canViewSnapshot.value) loadSnapshot()
})
</script>

<template>
  <el-drawer
    :model-value="props.modelValue"
    title="SOP 内容编辑器（步骤式）"
    size="82%"
    append-to-body
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div v-loading="loading">
      <el-alert
        v-if="!editable"
        type="warning"
        :closable="false"
        show-icon
        title="非 DRAFT 版本内容冻结（REVIEWING 起不可改；发布后整行内容列不可改），修改请「基于此版新建」。"
        style="margin-bottom: 10px"
      />
      <el-alert
        v-else-if="detail.version"
        type="info"
        :closable="false"
        show-icon
        :title="`草稿 ${detail.version.versionNo || ''}：保存为全量替换；提交审核时服务端按 content_hash 生成内容寻址快照。`"
        style="margin-bottom: 10px"
      />
      <el-tabs v-model="activeTab">
        <el-tab-pane label="步骤编辑" name="steps">
          <div class="step-layout">
            <div class="step-list">
              <div class="step-list-head">
                <span>步骤列表</span>
                <el-button v-if="editable" link type="primary" icon="Plus" @click="addStep">添加步骤</el-button>
              </div>
              <template v-for="grp in groupedSteps" :key="grp.group">
                <div class="step-group-title">{{ grp.group }}</div>
                <div
                  v-for="item in grp.items"
                  :key="item.idx"
                  class="step-item"
                  :class="{ active: item.idx === currentIdx }"
                  @click="currentIdx = item.idx"
                >
                  <span class="step-no">{{ item.step.stepNo }}</span>
                  <span class="step-name">{{ item.step.stepTitle || '(未命名)' }}</span>
                  <span v-if="item.step.safetyCriticalFlag === 1" class="step-flag">安</span>
                  <el-tooltip v-if="editable" content="上移">
                    <el-button link icon="Top" @click.stop="moveStep(item.idx, -1)" />
                  </el-tooltip>
                  <el-tooltip v-if="editable" content="下移">
                    <el-button link icon="Bottom" @click.stop="moveStep(item.idx, 1)" />
                  </el-tooltip>
                  <el-tooltip v-if="editable" content="删除">
                    <el-button link type="danger" icon="Delete" @click.stop="removeStep(item.idx)" />
                  </el-tooltip>
                </div>
              </template>
              <el-empty v-if="!steps.length" description="暂无步骤（提交审核前至少一步）" :image-size="60" />
            </div>
            <div class="step-form">
              <template v-if="currentStep">
                <el-form label-width="110px" :disabled="!editable">
                  <el-row :gutter="12">
                    <el-col :span="8">
                      <el-form-item label="步骤序号">
                        <el-input-number v-model="currentStep.stepNo" :min="1" :step="10" style="width: 100%" @change="dirtySteps = true" />
                      </el-form-item>
                    </el-col>
                    <el-col :span="8">
                      <el-form-item label="工步分组">
                        <el-input v-model="currentStep.stepGroup" placeholder="现场分页用" @input="dirtySteps = true" />
                      </el-form-item>
                    </el-col>
                    <el-col :span="8">
                      <el-form-item label="步骤类型">
                        <el-select v-model="currentStep.stepType" style="width: 100%" @change="dirtySteps = true">
                          <el-option v-for="d in sop_step_type" :key="d.value" :label="d.label" :value="d.value" />
                        </el-select>
                      </el-form-item>
                    </el-col>
                  </el-row>
                  <el-form-item label="步骤名称">
                    <el-input v-model="currentStep.stepTitle" maxlength="200" @input="dirtySteps = true" />
                  </el-form-item>
                  <el-form-item label="图文内容">
                    <el-input v-model="currentStep.contentText" type="textarea" :rows="6" placeholder="操作要求/文字说明（发布后不可改）" @input="dirtySteps = true" />
                  </el-form-item>
                  <el-row :gutter="12">
                    <el-col :span="12">
                      <el-form-item label="注意事项">
                        <el-input v-model="currentStep.warningText" type="textarea" :rows="3" placeholder="注意事项/安全警告（现场页高亮）" @input="dirtySteps = true" />
                      </el-form-item>
                    </el-col>
                    <el-col :span="12">
                      <el-form-item label="步骤属性">
                        <div>
                          <el-checkbox v-model="currentStep.mustRead" :true-value="1" :false-value="0" @change="dirtySteps = true">必读</el-checkbox>
                          <el-checkbox v-model="currentStep.confirmRequired" :true-value="1" :false-value="0" @change="dirtySteps = true">需员工确认</el-checkbox>
                          <el-checkbox v-model="currentStep.evidenceRequired" :true-value="1" :false-value="0" @change="dirtySteps = true">需上传证据</el-checkbox>
                        </div>
                        <div>
                          <el-checkbox v-model="currentStep.safetyCriticalFlag" :true-value="1" :false-value="0" @change="dirtySteps = true">安全关键（不得跳过）</el-checkbox>
                        </div>
                        <div class="field-tip">步骤确认 ≠ 版本签收；执行态枚举由 FE-06 统一（X07），本页只定义模板属性。</div>
                      </el-form-item>
                    </el-col>
                  </el-row>
                  <template v-if="currentStep.stepType === 'PARAMETER'">
                    <el-divider content-position="left">作业参数（判定闭区间 L≤x≤U，进内容快照）</el-divider>
                    <el-row :gutter="12">
                      <el-col :span="8"><el-form-item label="参数编码"><el-input v-model="currentStep.paramCode" @input="dirtySteps = true" /></el-form-item></el-col>
                      <el-col :span="8"><el-form-item label="参数名称"><el-input v-model="currentStep.paramName" @input="dirtySteps = true" /></el-form-item></el-col>
                      <el-col :span="8"><el-form-item label="单位"><el-input v-model="currentStep.unit" @input="dirtySteps = true" /></el-form-item></el-col>
                      <el-col :span="8"><el-form-item label="标准下限"><el-input v-model="currentStep.lowerLimit" @input="dirtySteps = true" /></el-form-item></el-col>
                      <el-col :span="8"><el-form-item label="标准上限"><el-input v-model="currentStep.upperLimit" @input="dirtySteps = true" /></el-form-item></el-col>
                      <el-col :span="8"><el-form-item label="小数精度"><el-input-number v-model="currentStep.precisionScale" :min="0" :max="6" style="width: 100%" @change="dirtySteps = true" /></el-form-item></el-col>
                      <el-col :span="8"><el-form-item label="允许误差"><el-input v-model="currentStep.tolerance" @input="dirtySteps = true" /></el-form-item></el-col>
                    </el-row>
                  </template>
                  <template v-if="currentStep.stepType === 'QMS_REFERENCE'">
                    <el-divider content-position="left">QMS 检验计划引用（只引用不复制）</el-divider>
                    <el-row :gutter="12">
                      <el-col :span="12"><el-form-item label="检验计划ID"><el-input v-model="currentStep.qmsPlanId" placeholder="正整数ID（字符串）" @input="dirtySteps = true" /></el-form-item></el-col>
                      <el-col :span="12"><el-form-item label="引用时点版本"><el-input v-model="currentStep.qmsPlanVersion" @input="dirtySteps = true" /></el-form-item></el-col>
                    </el-row>
                  </template>
                </el-form>
              </template>
              <el-empty v-else description="选择或添加左侧步骤" />
            </div>
          </div>
        </el-tab-pane>

        <el-tab-pane :label="`资料登记（${medias.length}）`" name="media">
          <div style="margin-bottom: 8px">
            <el-button v-if="editable" type="primary" plain icon="Plus" @click="addMedia">添加 DMS 引用</el-button>
            <span class="field-tip" style="margin-left: 10px">媒体只存 DMS 引用（X06）；上传链路（DMS 目录/版本 P0）修复前请手工登记 fileId。</span>
          </div>
          <el-table :data="medias" border size="small">
            <el-table-column label="序" prop="sortNo" width="60" align="center" />
            <el-table-column label="显示名" prop="title" min-width="140" show-overflow-tooltip />
            <el-table-column label="类型" width="110">
              <template #default="scope">
                <el-select v-model="scope.row.mediaKind" :disabled="!editable" size="small" @change="dirtyMedias = true">
                  <el-option v-for="d in sop_media_kind" :key="d.value" :label="d.label" :value="d.value" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="角色" width="120">
              <template #default="scope">
                <el-select v-model="scope.row.mediaRole" :disabled="!editable" size="small" @change="dirtyMedias = true">
                  <el-option v-for="d in sop_media_role" :key="d.value" :label="d.label" :value="d.value" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="fileId" min-width="150">
              <template #default="scope"><el-input v-model="scope.row.fileId" :disabled="!editable" size="small" @input="dirtyMedias = true" /></template>
            </el-table-column>
            <el-table-column label="fileVersionId" min-width="150">
              <template #default="scope"><el-input v-model="scope.row.fileVersionId" :disabled="!editable" size="small" @input="dirtyMedias = true" /></template>
            </el-table-column>
            <el-table-column label="fileHash" width="120" align="center">
              <template #default="scope">{{ scope.row.fileHash || '发布断言' }}</template>
            </el-table-column>
            <el-table-column v-if="editable" label="操作" width="70" align="center">
              <template #default="scope"><el-button link type="danger" @click="removeMedia(scope.$index)">移除</el-button></template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane v-if="canViewSnapshot" label="内容快照" name="snapshot">
          <SnapshotViewer :snapshot="snapshot" :loading="snapshotLoading" />
        </el-tab-pane>
      </el-tabs>

      <div class="editor-footer">
        <el-button @click="emit('update:modelValue', false)">关闭</el-button>
        <el-button type="primary" :disabled="!editable || (!dirtySteps && !dirtyMedias)" :loading="saving" @click="handleSave">
          保存草稿
        </el-button>
      </div>
    </div>

    <el-dialog v-model="mediaVisible" title="登记 DMS 文件引用" width="520px" append-to-body>
      <el-form label-width="120px">
        <el-form-item label="DMS fileId" required>
          <el-input v-model="mediaForm.fileId" placeholder="文件本体ID（必填）" />
        </el-form-item>
        <el-form-item label="fileVersionId">
          <el-input v-model="mediaForm.fileVersionId" placeholder="可选；发布时点断言" />
        </el-form-item>
        <el-form-item label="媒体类型">
          <el-select v-model="mediaForm.mediaKind" style="width: 100%">
            <el-option v-for="d in sop_media_kind" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="用途角色">
          <el-select v-model="mediaForm.mediaRole" style="width: 100%">
            <el-option v-for="d in sop_media_role" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="显示名">
          <el-input v-model="mediaForm.title" />
        </el-form-item>
        <el-form-item label="显示顺序">
          <el-input-number v-model="mediaForm.sortNo" :min="1" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="mediaVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmMedia">加入列表</el-button>
      </template>
    </el-dialog>
  </el-drawer>
</template>

<style scoped>
.step-layout {
  display: flex;
  gap: 12px;
}
.step-list {
  width: 300px;
  flex-shrink: 0;
  border: 1px solid var(--el-border-color-light);
  border-radius: 4px;
  padding: 8px;
  max-height: calc(100vh - 260px);
  overflow: auto;
}
.step-list-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-weight: 600;
  margin-bottom: 6px;
}
.step-group-title {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin: 8px 0 4px;
}
.step-item {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 4px 6px;
  border-radius: 4px;
  cursor: pointer;
}
.step-item.active {
  background: var(--el-fill-color-light);
  outline: 1px solid var(--el-color-primary-light-5);
}
.step-no {
  width: 34px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.step-name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.step-flag {
  color: var(--el-color-danger);
  font-size: 12px;
}
.step-form {
  flex: 1;
  min-width: 0;
}
.field-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.editor-footer {
  margin-top: 12px;
  text-align: right;
}
</style>
