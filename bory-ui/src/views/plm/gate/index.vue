<script setup lang="ts" name="ProjectGate">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * 阶段关卡检查
 *
 * - 展示项目各阶段的评审门禁状态（是否需要评审、当前结论、是否允许进入下一阶段）
 * - 登记评审会写入评审履历，并联动阶段 gateResult / allowNextPhase
 * - 阶段完成（completePhase）要求评审门禁满足，未通过时需先登记结论
 */
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import useUserStore from '@/store/modules/user'
import type { ProjectGateReview, ProjectGateReviewSaveForm } from '@/types/api/plm/phase'
import type { ProjectPhase } from '@/types/api/plm/project'
import { listPhaseGateReviews, listProjectGateReviews, submitGateReview } from '@/api/plm/gate'
import { listProjectPhases } from '@/api/plm/phase'
import ProjectSelect from '../shared/ProjectSelect.vue'
import { useUserOptions } from '../shared/useUserOptions'
import { dictLabel, todayStr } from '../shared/utils'
import { checkPermi } from '@/utils/permission'

const { proxy } = getCurrentInstance() as any
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const { users, userName } = useUserOptions()
const { erp_pm_phase_status, erp_pm_gate_result, erp_pm_gate_review_type } = useDict(
  'erp_pm_phase_status',
  'erp_pm_gate_result',
  'erp_pm_gate_review_type',
)

const projectId = ref<string>(typeof route.query.projectId === 'string' ? route.query.projectId : undefined)
const loading = ref(false)
const phases = ref<ProjectPhase[]>([])
const reviews = ref<ProjectGateReview[]>([])
const drawerVisible = ref(false)
const drawerLoading = ref(false)
const phaseReviews = ref<ProjectGateReview[]>([])
const currentPhase = ref<ProjectPhase>()

const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref()
const canConditional = checkPermi(['pm:gate:conditional'])
const form = reactive<ProjectGateReviewSaveForm>({
  reviewType: 'EXIT',
  reviewResult: 'PASS',
  reviewSummary: '',
  reviewerUserId: String(userStore.id ?? ''),
  reviewedAt: todayStr(),
  conditionItems: '',
})
const rules = {
  reviewType: [{ required: true, message: '请选择评审类型', trigger: 'change' }],
  reviewResult: [{ required: true, message: '请选择评审结论', trigger: 'change' }],
  reviewerUserId: [{ required: true, message: '请选择评审人', trigger: 'change' }],
}

/** 无 pm:gate:conditional 权限时不展示有条件通过（后端二次校验；前端隐藏仅体验） */
const gateResultOptions = computed(() => {
  const all = (erp_pm_gate_result.value || []) as Array<{ label?: string; value?: string }>
  const fallback = [
    { label: '通过', value: 'PASS' },
    { label: '有条件通过', value: 'CONDITIONAL_PASS' },
    { label: '不通过', value: 'FAIL' },
  ]
  const source = all.length > 0 ? all : fallback
  return canConditional ? source : source.filter((item) => item.value !== 'CONDITIONAL_PASS')
})

/** Q116：评审人只能为当前登录人本人（后端强校验），下拉仅展示本人且不可代选 */
const reviewerOptions = computed(() => {
  const currentId = String(userStore.id ?? '')
  const list = (users.value || []) as Array<{ userId?: string; cnName?: string; userName?: string }>
  const own = list.find((item) => String(item.userId) === currentId)
  if (own) return [own]
  return [{ userId: currentId, cnName: userName(currentId) || '当前登录人', userName: '' }]
})

/** 结构化整改项（对应 GateConditionEvaluator 期望的 JSON 数组元素） */
interface GateConditionRow {
  item: string
  category: 'GENERAL' | 'MANDATORY' | 'PROFESSIONAL_VETO'
  waivable: boolean
  satisfied: boolean
  owner: string
  dueDate: string
}
const conditionRows = ref<GateConditionRow[]>([])

function addConditionRow() {
  conditionRows.value.push({
    item: '',
    category: 'GENERAL',
    waivable: true,
    satisfied: false,
    owner: '',
    dueDate: '',
  })
}

function removeConditionRow(index: number) {
  conditionRows.value.splice(index, 1)
}

/** 提交前构造结构化 JSON 数组（禁止把旧自由文本直接提交导致后端保守阻断） */
const conditionPayload = computed(() =>
  JSON.stringify(
    conditionRows.value.map((row: GateConditionRow) => ({
      item: row.item.trim(),
      category: row.category,
      waivable: row.waivable,
      satisfied: row.satisfied,
      dueDate: row.dueDate || '',
      owner: row.owner.trim(),
    })),
  ),
)

/** 前端预演 worst-wins 判定，与后端 GateConditionEvaluator 口径一致，仅提示不替代后端判定 */
const conditionBlockingHint = computed<string | null>(() => {
  for (let index = 0; index < conditionRows.value.length; index++) {
    const row = conditionRows.value[index]
    if (row.satisfied) continue
    const label = row.item.trim() || `第${index + 1}项`
    const category = String(row.category || '').trim().toUpperCase()
    if (category === 'MANDATORY' || category === 'PROFESSIONAL_VETO' || category !== 'GENERAL' || !row.waivable) {
      return `存在未解除的${category || '未分类'}类整改项「${label}」，提交后不放行下一阶段（worst-wins）`
    }
    if (!row.owner.trim() || !row.dueDate) {
      return `一般类整改项「${label}」缺少责任人或期限，提交后不放行下一阶段`
    }
  }
  return null
})

/** 评审履历中的整改项可读化展示（解析失败原样展示，兼容存量自由文本） */
function conditionText(value?: string): string {
  if (!value) return ''
  try {
    const parsed = JSON.parse(value)
    if (!Array.isArray(parsed)) return value
    return parsed
      .map((item: any, index: number) => {
        const flags = [
          item.category || '未分类',
          item.waivable ? '可豁免' : '不可豁免',
          item.satisfied ? '已解除' : '未解除',
          item.owner ? `责任人:${item.owner}` : '',
          item.dueDate ? `期限:${item.dueDate}` : '',
        ]
          .filter(Boolean)
          .join('/')
        return `${index + 1}. ${item.item || '（未命名事项）'}（${flags}）`
      })
      .join('；')
  } catch {
    return value
  }
}

watch(projectId, (val: string | undefined) => {
  router.replace({ query: { ...route.query, projectId: val } })
  load()
})

function load() {
  if (!projectId.value) {
    phases.value = []
    reviews.value = []
    return
  }
  loading.value = true
  const pid = projectId.value
  Promise.all([
    listProjectPhases(pid).then((res) => {
      phases.value = res.data || []
    }),
    listProjectGateReviews(pid).then((res) => {
      reviews.value = res.data || []
    }),
  ]).finally(() => {
    loading.value = false
  })
}

function phaseName(id?: string): string {
  return phases.value.find((item: ProjectPhase) => item.id === id)?.phaseName || '-'
}

function openDialog(phase: ProjectPhase) {
  currentPhase.value = phase
  Object.assign(form, {
    projectId: projectId.value,
    phaseId: phase.id,
    reviewType: phase.status === 'NOT_STARTED' ? 'ENTRY' : 'EXIT',
    reviewResult: 'PASS',
    reviewSummary: '',
    reviewerUserId: String(userStore.id ?? ''),
    reviewedAt: todayStr(),
    conditionItems: '',
  })
  conditionRows.value = []
  dialogVisible.value = true
  nextTick(() => formRef.value?.clearValidate())
}

function doSubmit(conditionItems?: string) {
  submitting.value = true
  form.conditionItems = conditionItems || ''
  submitGateReview({ ...form, projectId: projectId.value, conditionItems })
    .then(() => {
      proxy?.$modal.msgSuccess('评审已登记')
      dialogVisible.value = false
      load()
    })
    .finally(() => {
      submitting.value = false
    })
}

function submit() {
  formRef.value
    .validate()
    .catch(() => false)
    .then((valid: boolean) => {
      if (!valid) return
      if (form.reviewResult === 'CONDITIONAL_PASS') {
        if (!canConditional) {
          proxy?.$modal.msgWarning('有条件通过（CONDITIONAL_PASS）需要单独授权 pm:gate:conditional，请改用通过或不通过')
          return
        }
        for (let index = 0; index < conditionRows.value.length; index++) {
          if (!conditionRows.value[index].item.trim()) {
            proxy?.$modal.msgWarning(`第 ${index + 1} 项整改事项不能为空`)
            return
          }
        }
        if (conditionRows.value.length === 0) {
          proxy?.$modal
            .confirm('未填写整改项，提交后 CONDITIONAL_PASS 将按无阻断条件放行下一阶段；是否继续？')
            .then(() => doSubmit(undefined))
            .catch(() => {})
          return
        }
        let parsed: any
        try {
          parsed = JSON.parse(conditionPayload.value)
        } catch {
          proxy?.$modal.msgWarning('整改项必须为合法 JSON 数组')
          return
        }
        if (!Array.isArray(parsed)) {
          proxy?.$modal.msgWarning('整改项必须为 JSON 数组结构')
          return
        }
        doSubmit(conditionPayload.value)
        return
      }
      doSubmit(undefined)
    })
}

function openHistory(phase: ProjectPhase) {
  currentPhase.value = phase
  drawerVisible.value = true
  drawerLoading.value = true
  listPhaseGateReviews(phase.id!)
    .then((res) => {
      phaseReviews.value = res.data || []
    })
    .finally(() => {
      drawerLoading.value = false
    })
}

load()
</script>

<template>
  <div class="app-container">
    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="阶段完成前必须满足评审门禁：需要评审的阶段，须登记评审结论为“通过”或“有条件通过”且允许进入下一阶段。"
      class="tip"
    />
    <el-alert
      type="warning"
      :closable="false"
      show-icon
      class="tip"
      title="阶段门十项交付冻结清单依赖 targetSnapshot，当前项目阶段评审表尚未落库该列（PM-G45 待业务裁决）；本页不伪造冻结快照，仅登记评审结论并回写阶段门禁。"
    />
    <div class="page-toolbar">
      <ProjectSelect v-model="projectId" style="width: 300px" placeholder="选择项目" />
    </div>

    <el-empty v-if="!projectId" description="请选择项目查看阶段关卡" :image-size="80" />
    <template v-else>
      <el-table v-loading="loading" :data="phases" size="small" border>
        <el-table-column label="顺序" prop="phaseOrder" width="70" align="center" />
        <el-table-column label="阶段编号" prop="phaseCode" width="140" show-overflow-tooltip />
        <el-table-column label="阶段名称" min-width="160" show-overflow-tooltip />
        <el-table-column label="阶段状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ dictLabel(erp_pm_phase_status, row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="需要评审" width="86" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.gateRequired === 1 ? 'warning' : 'info'" effect="plain">
              {{ row.gateRequired === 1 ? '是' : '否' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="评审结论" width="110" align="center">
          <template #default="{ row }">
            <el-tag
              v-if="row.gateResult"
              size="small"
              effect="plain"
              :type="row.gateResult === 'PASS' ? 'success' : row.gateResult === 'FAIL' ? 'danger' : 'warning'"
            >
              {{ dictLabel(erp_pm_gate_result, row.gateResult) }}
            </el-tag>
            <span v-else class="muted">未登记</span>
          </template>
        </el-table-column>
        <el-table-column label="允许下一阶段" width="110" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.allowNextPhase === 1 ? 'success' : 'danger'" effect="plain">
              {{ row.allowNextPhase === 1 ? '允许' : '不允许' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="评审备注" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">{{ row.gateRemark || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right" align="center">
          <template #default="{ row }">
            <div class="erp-table-actions">
              <BzButton variant="primary" appearance="link" @click="openDialog(row)">登记评审</BzButton>
              <BzButton variant="primary" appearance="link" @click="openHistory(row)">评审履历</BzButton>
            </div>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && phases.length === 0" description="该项目暂无阶段" :image-size="70" />

      <el-card shadow="never" class="review-card">
        <template #header><span class="card-title">本项目评审履历（{{ reviews.length }}）</span></template>
        <el-table :data="reviews" size="small" border>
          <el-table-column label="评审编号" prop="reviewNo" width="140" show-overflow-tooltip />
          <el-table-column label="阶段" width="120" show-overflow-tooltip>
            <template #default="{ row }">{{ phaseName(row.phaseId) }}</template>
          </el-table-column>
          <el-table-column label="类型" width="90" align="center">
            <template #default="{ row }">{{ dictLabel(erp_pm_gate_review_type, row.reviewType) }}</template>
          </el-table-column>
          <el-table-column label="结论" width="110" align="center">
            <template #default="{ row }">{{ dictLabel(erp_pm_gate_result, row.reviewResult) }}</template>
          </el-table-column>
          <el-table-column label="允许下一阶段" width="110" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.nextPhaseAllowed === 1 ? 'success' : 'danger'" effect="plain">
                {{ row.nextPhaseAllowed === 1 ? '允许' : '不允许' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="评审人" width="100" align="center">
            <template #default="{ row }">{{ userName(row.reviewerUserId) }}</template>
          </el-table-column>
          <el-table-column label="评审时间" prop="reviewedAt" width="160" align="center" />
          <el-table-column label="评审意见" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ row.reviewSummary || '-' }}</template>
          </el-table-column>
        </el-table>
        <el-empty v-if="reviews.length === 0" description="暂无评审履历" :image-size="60" />
      </el-card>
    </template>

    <el-dialog v-model="dialogVisible" :title="`登记评审 - ${currentPhase?.phaseName || ''}`" width="560px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="92px">
        <el-form-item label="评审类型" prop="reviewType">
          <el-select v-model="form.reviewType" style="width: 100%">
            <el-option v-for="item in erp_pm_gate_review_type" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="评审结论" prop="reviewResult">
          <el-select v-model="form.reviewResult" style="width: 100%">
            <el-option
              v-for="item in gateResultOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
          <div v-if="!canConditional" class="form-tip">
            当前账号缺少独立授权 pm:gate:conditional，未提供「有条件通过」选项（后端二次校验）。
          </div>
        </el-form-item>
        <el-form-item label="评审人" prop="reviewerUserId">
          <el-select v-model="form.reviewerUserId" disabled style="width: 100%">
            <el-option
              v-for="item in reviewerOptions"
              :key="item.userId!"
              :label="item.cnName || item.userName || '-'"
              :value="String(item.userId)"
            />
          </el-select>
          <div class="form-tip">评审人固定为当前登录人，禁止代他人登记评审（Q116 服务端强校验）。</div>
        </el-form-item>
        <el-form-item label="评审日期">
          <el-date-picker v-model="form.reviewedAt" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="评审意见">
          <el-input v-model="form.reviewSummary" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
        <template v-if="form.reviewResult === 'CONDITIONAL_PASS'">
          <el-form-item label="整改项结构">
            <el-alert type="info" :closable="false" show-icon class="mb8">
              <template #title>
                conditionItems 按结构化 JSON 数组提交：[{item, category: GENERAL|MANDATORY|PROFESSIONAL_VETO, waivable, satisfied, dueDate, owner}]；
                未解除的 MANDATORY/PROFESSIONAL_VETO、不可豁免项或缺责任人/期限的一般项均阻断放行（worst-wins）。
              </template>
            </el-alert>
            <el-button type="primary" size="small" plain icon="Plus" @click="addConditionRow">新增整改项</el-button>
            <el-table :data="conditionRows" border size="small" class="cond-table" empty-text="暂无整改项（提交将按无阻断条件放行）">
              <el-table-column label="整改事项" min-width="150">
                <template #default="{ row }">
                  <el-input v-model="row.item" placeholder="事项描述" />
                </template>
              </el-table-column>
              <el-table-column label="类别" width="160">
                <template #default="{ row }">
                  <el-select v-model="row.category" style="width: 100%">
                    <el-option label="GENERAL（一般）" value="GENERAL" />
                    <el-option label="MANDATORY（强制）" value="MANDATORY" />
                    <el-option label="PROFESSIONAL_VETO（专业否决）" value="PROFESSIONAL_VETO" />
                  </el-select>
                </template>
              </el-table-column>
              <el-table-column label="可豁免" width="80" align="center">
                <template #default="{ row }">
                  <el-switch v-model="row.waivable" />
                </template>
              </el-table-column>
              <el-table-column label="已解除" width="80" align="center">
                <template #default="{ row }">
                  <el-switch v-model="row.satisfied" />
                </template>
              </el-table-column>
              <el-table-column label="责任人" width="130">
                <template #default="{ row }">
                  <el-input v-model="row.owner" placeholder="一般项必填" />
                </template>
              </el-table-column>
              <el-table-column label="期限" width="145">
                <template #default="{ row }">
                  <el-date-picker v-model="row.dueDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
                </template>
              </el-table-column>
              <el-table-column label="操作" width="65" align="center">
                <template #default="{ $index }">
                  <BzButton variant="danger" appearance="link" @click="removeConditionRow($index)">移除</BzButton>
                </template>
              </el-table-column>
            </el-table>
            <el-alert
              v-if="conditionRows.length > 0 && conditionBlockingHint"
              type="warning"
              :closable="false"
              show-icon
              class="mb8"
            >
              <template #title>{{ conditionBlockingHint }}</template>
            </el-alert>
            <el-alert
              v-else-if="conditionRows.length > 0"
              type="success"
              :closable="false"
              show-icon
              class="mb8"
            >
              <template #title>按后端 worst-wins 预演：当前整改项无阻断，允许进入下一阶段（最终以后端校验为准）。</template>
            </el-alert>
            <details v-if="conditionRows.length > 0" class="cond-preview">
              <summary>提交 JSON 预览</summary>
              <pre>{{ conditionPayload }}</pre>
            </details>
          </el-form-item>
        </template>
      </el-form>
      <template #footer>
        <BzButton @click="dialogVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="submitting" @click="submit">提交评审</BzButton>
      </template>
    </el-dialog>

    <el-drawer v-model="drawerVisible" size="560px" append-to-body>
      <template #header>
        <span class="card-title">评审履历 - {{ currentPhase?.phaseName || '' }}</span>
      </template>
      <div v-loading="drawerLoading">
        <el-timeline>
          <el-timeline-item v-for="review in phaseReviews" :key="review.id" :timestamp="review.reviewedAt" placement="top">
            <div class="review-line">
              {{ dictLabel(erp_pm_gate_review_type, review.reviewType) }} ·
              {{ dictLabel(erp_pm_gate_result, review.reviewResult) }}
            </div>
            <div class="review-sub">评审人：{{ userName(review.reviewerUserId) }}</div>
            <div v-if="review.reviewSummary" class="review-sub">意见：{{ review.reviewSummary }}</div>
            <div v-if="review.conditionItems" class="review-sub">整改项：{{ conditionText(review.conditionItems) }}</div>
            <div v-if="review.conditionItems" class="review-sub">原始 JSON：{{ review.conditionItems }}</div>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-if="phaseReviews.length === 0" description="该阶段暂无评审记录" :image-size="60" />
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.tip {
  margin-bottom: 10px;
}

.page-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  background: #fff;
  border: 1px solid var(--el-border-color);
  margin-bottom: 10px;
}

.review-card {
  margin-top: 10px;
}

.card-title {
  font-weight: 600;
  font-size: 13px;
}

.review-line {
  font-size: 13px;
  color: #303133;
}

.review-sub {
  margin-top: 2px;
  font-size: 12px;
  color: #909399;
}

.muted {
  color: #c0c4cc;
}

.mb8 {
  margin-bottom: 8px;
}

.form-tip {
  font-size: 12px;
  color: #909399;
  line-height: 1.5;
}

.cond-table {
  margin: 8px 0;
}

.cond-preview {
  width: 100%;
  margin-top: 6px;
  font-size: 12px;
  color: #606266;
}

.cond-preview pre {
  white-space: pre-wrap;
  word-break: break-all;
  background: #f5f7fa;
  padding: 8px;
  border-radius: 4px;
  margin: 6px 0 0;
}
</style>
