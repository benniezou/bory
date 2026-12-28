<script setup lang="ts" name="MesEsopExecution">
/**
 * FE-04 现场 ESOP 展示工作台 + FE-05 作业步骤执行与证据（单页六区域）
 *
 * 区域一 身份与设备矩阵：工号是标识不是凭证（W02）；设备令牌链路尚未实现，本页按契约展示、
 *        不宣称认证可用（W03）；工位/设备绑定关系以服务端解析为准，前端不拼凑（W12）。
 * 区域二 生产上下文：报工单九要素只读引用；路线显示"未启用（一期）"（W07）。
 * 区域三 SOP 集合面板：展示匹配集合内【全部】SELECTED SOP，安全类常驻高亮（W01）；
 *        焦点只能在集合内切换，集合外不可选；VERSION_CONFLICT 显式提示不静默、
 *        MISSING/EMPTY 显著告警（C05 缺失≠豁免）。
 * 区域四 图文指导：内容按匹配快照指定的版本取（W08），非当前最新版；查看≠签收≠完成。
 * 区域五 步骤执行流（StepExecutionPanel）：进度轴+结果轴两轴并存（V01）；完成率只展示后端值（W13）。
 * 区域六 证据采集（EvidencePanel）与异常入口：证据五要素含 taken_at（V06）；
 *        异常落 mes_esop_issue 四值，设备异常转 EAM 只留跳转（W11）。
 *
 * 重新匹配：一律生成新 request_key 发起新记录，旧快照转历史只读，不覆盖（W09）。
 * 铁律：执行/证据任何操作不回写产量；ESOP 不算生产数量、良品数、模具冲次。
 */
import {
  ackSopVersion,
  executeEsopMatch,
  getEsopMatchDetail,
  newRequestKey,
  parseSopContent,
  reportSopView,
  getSopVersionContent,
  type EsopCandidate,
  type EsopMatchRequest,
  type EsopMatchResult,
  type SopSnapshotMedia,
  type SopVersionContent,
} from '@/api/mes/esop/site'
import StepExecutionPanel from './components/StepExecutionPanel.vue'
import EvidencePanel from './components/EvidencePanel.vue'
import SopIssueDialog from './components/SopIssueDialog.vue'
import { listEmployeeSkills, listProdEmployeeOptions, type ProdEmployeeOption, type ProdEmployeeSkill } from '@/api/mes/esop/employeeSkill'
import { checkPermi } from '@/utils/permission'
import useUserStore from '@/store/modules/user'

const { proxy } = getCurrentInstance() as any
const { mes_esop_match_status } = useDict('mes_esop_match_status')

const userStore = useUserStore()

// ---------------- 区域一：身份矩阵 ----------------
/** 作业员工：仅作业务标识（为谁记录查看、由谁开执行），不构成身份凭证（W02）；取 prod_employee.id 而非 sys_user.user_id */
const employeeId = ref<string>()
const employeeNo = ref('')
const employeeOptions = ref<ProdEmployeeOption[]>([])
const employeeLoading = ref(false)
/** 第二因素（PIN/扫码）形式服从 MES 冻结契约，FE-G29 未裁定前本页不自定义、不伪造通过 */
const secondFactorConfirmed = ref(false)

/** 资格/技能只读回显（GET /production/employee/skill/list，employeeId 为 prod_employee.id；四表分离之"资格"表，仅展示不参与身份判定） */
const skillRows = ref<ProdEmployeeSkill[]>([])
const skillsLoading = ref(false)
const skillsLoadedFor = ref<string>()

function loadSkills(id?: string) {
  if (!id) {
    skillRows.value = []
    skillsLoadedFor.value = undefined
    return
  }
  skillsLoading.value = true
  listEmployeeSkills(id)
    .then((res: any) => {
      skillRows.value = res.data || []
      skillsLoadedFor.value = id
    })
    .catch(() => {
      skillRows.value = []
    })
    .finally(() => {
      skillsLoading.value = false
    })
}

/** 是否已过期（validUntil 空=长期有效；yyyy-MM-dd 字符串可直接比日期） */
function skillExpired(row: ProdEmployeeSkill): boolean {
  if (!row.validUntil) return false
  return row.validUntil < new Date().toISOString().slice(0, 10)
}

function loadEmployees() {
  employeeLoading.value = true
  return listProdEmployeeOptions({ pageNum: 1, pageSize: 200, status: 'ENABLED' })
    .then((res: any) => {
      employeeOptions.value = res.rows || []
    })
    .catch(() => {
      employeeOptions.value = []
    })
    .finally(() => {
      employeeLoading.value = false
    })
}

function onEmployeeChange(id?: string) {
  const hit = employeeOptions.value.find((u: ProdEmployeeOption) => String(u.id) === String(id))
  employeeNo.value = hit ? hit.empCode || '' : ''
  secondFactorConfirmed.value = false
  loadSkills(id)
}

/** 追责操作前置闸：无员工标识先补选（真正的凭证校验在服务端登录态，这里只做流程提示） */
function requireEmployee(): boolean {
  if (!employeeId.value) {
    proxy?.$modal.msgWarning('请先在身份矩阵选择员工（工号仅为标识；追责操作以服务端登录态与第二因素为准）')
    return false
  }
  return true
}

// ---------------- 区域二：生产上下文与匹配 ----------------
const contextForm = reactive<EsopMatchRequest>({
  requestKey: '',
  reportId: undefined,
  moNo: undefined,
  productCode: undefined,
  operationSeq: undefined,
  workstationSiteId: undefined,
  equipmentCode: undefined,
  moldId: undefined,
})
/** 当前生效的匹配幂等键（每次匹配换新键，W09） */
const currentRequestKey = ref('')
const matching = ref(false)
const matchResult = ref<EsopMatchResult>()
/** 历史匹配（本次会话内，只读不回写；旧记录不覆盖） */
const matchHistory = ref<{ matchId?: string; requestKey: string; matchStatus?: string; time: string }[]>([])

async function doMatch(silent = false) {
  const key = newRequestKey('WS')
  currentRequestKey.value = key
  matching.value = true
  try {
    const res = await executeEsopMatch({ ...contextForm, requestKey: key })
    matchResult.value = res.data
    matchHistory.value.unshift({
      matchId: res.data?.matchId,
      requestKey: key,
      matchStatus: res.data?.matchStatus,
      time: new Date().toLocaleString(),
    })
    resetFocus()
    if (!silent) {
      if (res.data?.matchStatus === 'SUCCESS') {
        proxy?.$modal.msgSuccess(`匹配成功：入选 ${res.data?.selectedCount ?? 0} 份 SOP`)
      } else if (res.data?.matchStatus === 'EMPTY') {
        proxy?.$modal.msgWarning('匹配结果为空（EMPTY）：无适用 SOP，不得沿用旧内容继续作业')
      } else {
        proxy?.$modal.msgWarning(`匹配状态 ${res.data?.matchStatus}：${res.data?.errorMessage || '请检查上下文或联系工艺员'}`)
      }
    }
  } finally {
    matching.value = false
  }
}

/** 重新匹配：新 request_key，不覆盖旧快照（W09）；旧内容立即失效遮罩（未成功期间不得冒充有效指导） */
function handleRematch() {
  proxy?.$modal
    .confirm('重新匹配将生成新的匹配记录（新 request_key），旧快照转为历史只读。确认继续？')
    .then(() => doMatch())
}

/** 查看历史匹配快照（只读回放口径，detail 端点） */
const canViewHistory = computed(() => checkPermi(['mes:esop:match:query', 'mes:esop:replay:query']))

function viewHistory(row: { matchId?: string }) {
  if (!row.matchId || !canViewHistory.value) return
  getEsopMatchDetail(row.matchId).then((res) => {
    matchResult.value = res.data
    resetFocus()
  })
}

// ---------------- 区域三/四：SOP 集合与查看焦点 ----------------
/** 集合 = 全部 SELECTED 候选（W01：全部可见、集合内切换、集合外不可选） */
const sopSet = computed<EsopCandidate[]>(() => matchResult.value?.selectedSops || [])
/** 冲突候选：不进集合但必须显示提示，不能静默消失 */
const conflictSet = computed<EsopCandidate[]>(() => matchResult.value?.conflicts || [])
/** 缺失候选（MISSING）：显著告警 */
const missingSet = computed<EsopCandidate[]>(() => (matchResult.value?.candidates || []).filter((c: EsopCandidate) => c.candidateStatus === 'MISSING'))
/** 安全类缺失特别告警 */
const safetyMissing = computed<EsopCandidate[]>(() => missingSet.value.filter((c: EsopCandidate) => c.safetyMandatoryFlag))

const focusItemId = ref<string>()
const focusCandidate = computed<EsopCandidate | undefined>(() => sopSet.value.find((c: EsopCandidate) => c.matchItemId === focusItemId.value))
/** 匹配未成功期间遮罩内容区：禁止用旧 SOP 冒充新条件下的有效指导 */
const contentMasked = computed(() => {
  const st = matchResult.value?.matchStatus
  return !st || (st !== 'SUCCESS' && st !== 'CONFLICT')
})

const contentLoading = ref(false)
const focusContent = ref<SopVersionContent>()
const focusContentHash = ref('')
/** 快照版本标识（证明按版本快照取内容，W08/FE-T25） */
const snapshotMeta = reactive({ schemaVersion: '', loading: false })

/** 焦点切换：只换"看哪一份"，不换"匹配哪一份"（不违反 Q2）；FE-G35：切焦不等于签收 */
function setFocus(item?: EsopCandidate) {
  if (!item || !item.matchItemId) return
  focusItemId.value = item.matchItemId
  loadFocusContent(item)
}

function resetFocus() {
  focusItemId.value = undefined
  focusContent.value = undefined
  focusContentHash.value = ''
  firstReadReported.value = false
}

function loadFocusContent(item: EsopCandidate) {
  if (!item.sopVersionId) {
    focusContent.value = undefined
    return
  }
  contentLoading.value = true
  getSopVersionContent(item.sopVersionId)
    .then((res) => {
      focusContent.value = parseSopContent(res.data)
      focusContentHash.value = res.data?.contentHash || ''
      snapshotMeta.schemaVersion = res.data?.snapshotSchemaVersion || ''
    })
    .finally(() => {
      contentLoading.value = false
    })
}

// ---------------- 查看上报 / 签收（四表分离：查看≠签收≠执行完成） ----------------
const viewReporting = ref(false)
const firstReadReported = ref(false)

/** 浏览不需要身份，但查看记录（sop_read_record 日聚合）需要 employee_id（W04/FE-G30 口径待裁定） */
function handleReportView() {
  const item = focusCandidate.value
  if (!item?.sopVersionId) return
  if (!requireEmployee()) return
  viewReporting.value = true
  reportSopView({
    versionId: item.sopVersionId,
    channel: 'WORKSTATION',
    workstationSiteId: contextForm.workstationSiteId,
    operationSeq: contextForm.operationSeq,
  })
    .then(() => {
      firstReadReported.value = true
      proxy?.$modal.msgSuccess('已按日聚合上报查看记录（查看≠签收≠完成）')
    })
    .finally(() => {
      viewReporting.value = false
    })
}

const acking = ref(false)
function handleAck() {
  const item = focusCandidate.value
  if (!item?.sopVersionId) return
  if (!requireEmployee()) return
  proxy?.$modal
    .confirm(`确认对「${item.sopName || item.sopCode} ${item.versionNo || ''}」执行版本签收？签收过期按 G08 口径由后端异步分批置位。`)
    .then(() => {
      acking.value = true
      return ackSopVersion({ versionId: item.sopVersionId!, channel: 'WORKSTATION' })
    })
    .then(() => proxy?.$modal.msgSuccess('签收成功（签收记录与查看/培训/资格四表分离）'))
    .catch(() => {})
    .finally(() => {
      acking.value = false
    })
}

// ---------------- 区域五/六联动 ----------------
const issueVisible = ref(false)
/** 当前执行单（步骤区开执行后经 @execution 传入，证据区据此登记/列示） */
const executionId = ref<string>()

function onExecutionChanged() {
  // 步骤区动作留痕；证据面板通过 executionId prop 联动
}

onMounted(() => {
  loadEmployees().then(() => {
    // 默认带入当前登录人对应的人员档案（服务端登录态才是凭证，这里仅预填标识）
    const uid = String(userStore.id || '')
    const mine = employeeOptions.value.find((u: ProdEmployeeOption) => String(u.userId) === uid)
    if (!uid || uid === 'undefined' || !mine?.id) return
    employeeId.value = String(mine.id)
    employeeNo.value = mine.empCode || ''
    loadSkills(employeeId.value)
  })
})
</script>

<template>
  <div class="app-container esop-workbench">
    <!-- ============ 区域一：身份与设备矩阵 ============ -->
    <el-card shadow="never" class="panel">
      <template #header>
        <div class="panel-header">
          <span class="panel-title">① 身份与设备矩阵</span>
          <el-tag size="small" type="info">工号仅为标识，不是凭证（W02）</el-tag>
          <el-tag size="small" type="warning">设备令牌链路未实现，认证状态按契约展示（W03）</el-tag>
        </div>
      </template>
      <el-form inline label-width="80px">
        <el-form-item label="作业员工">
          <el-select
            v-model="employeeId"
            filterable
            clearable
            :loading="employeeLoading"
            placeholder="选择员工（追责操作前必须）"
            style="width: 220px"
            @change="onEmployeeChange"
          >
            <el-option
              v-for="u in employeeOptions"
              :key="String(u.id)"
              :label="[u.empName, u.empCode].filter(Boolean).join(' / ')"
              :value="String(u.id)"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="工号">
          <el-input v-model="employeeNo" readonly style="width: 120px" placeholder="-" />
        </el-form-item>
        <el-form-item label="第二因素">
          <el-tooltip content="PIN/扫码等形式服从 MES 已冻结认证契约（FE-G29 待裁定），本页不自定义认证方式；单凭工号不得通过追责操作" placement="top">
            <el-tag :type="secondFactorConfirmed ? 'success' : 'danger'" effect="plain">
              {{ secondFactorConfirmed ? '已确认' : '待 MES 契约接入' }}
            </el-tag>
          </el-tooltip>
        </el-form-item>
        <el-form-item label="设备">
          <el-input v-model="contextForm.equipmentCode" style="width: 150px" placeholder="设备编号" />
          <el-tooltip content="正式接入后设备身份取自认证上下文、工位绑定服务端解析（W12），前端不得任意提交设备 ID" placement="top">
            <el-icon class="hint-icon"><Warning /></el-icon>
          </el-tooltip>
        </el-form-item>
        <el-form-item label="工位">
          <el-input v-model="contextForm.workstationSiteId" style="width: 150px" placeholder="工位ID（服务端解析）" />
        </el-form-item>
      </el-form>

      <!-- 资格/技能只读回显（真实数据：GET /production/employee/skill/list；查看≠签收≠培训≠资格，仅展示不参与放行判定） -->
      <div v-if="employeeId" class="skill-strip" v-loading="skillsLoading">
        <div class="skill-strip__head">
          <span class="skill-strip__title">资格 / 技能回显（只读，四表分离之资格表）</span>
          <el-tag v-if="skillsLoadedFor === employeeId && !skillRows.length" size="small" type="warning">该员工无技能/资质登记</el-tag>
          <el-tag v-else-if="skillRows.length" size="small" type="success">{{ skillRows.length }} 条</el-tag>
        </div>
        <el-table v-if="skillRows.length" :data="skillRows" size="small" border>
          <el-table-column label="类型" width="90" align="center">
            <template #default="s">
              <el-tag :type="s.row.skillType === 'QUALIFICATION' ? 'primary' : 'info'" size="small">
                {{ s.row.skillType === 'QUALIFICATION' ? '资质' : s.row.skillType === 'SKILL' ? '技能' : s.row.skillType || '-' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="skillName" label="名称" min-width="160" show-overflow-tooltip />
          <el-table-column prop="certNo" label="证书编号" min-width="130">
            <template #default="s">{{ s.row.certNo || '-' }}</template>
          </el-table-column>
          <el-table-column label="有效期" width="210" align="center">
            <template #default="s">
              {{ s.row.validFrom || '?' }} ~ {{ s.row.validUntil || '长期' }}
              <el-tag v-if="skillExpired(s.row)" type="danger" size="small">已过期</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="90" align="center">
            <template #default="s">
              <el-tag :type="s.row.status === 'ENABLED' ? 'success' : 'info'" size="small">
                {{ s.row.status === 'ENABLED' ? '有效' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </el-card>

    <!-- ============ 区域二：生产上下文与匹配 ============ -->
    <el-card shadow="never" class="panel">
      <template #header>
        <div class="panel-header">
          <span class="panel-title">② 生产上下文与匹配</span>
          <el-tag size="small" type="info">路线：未启用（一期，W07）</el-tag>
          <el-tag v-if="currentRequestKey" size="small">requestKey: {{ currentRequestKey }}</el-tag>
          <template v-if="matchResult">
            <dict-tag :options="mes_esop_match_status" :value="matchResult.matchStatus" />
            <span v-if="matchResult.selectedCount != null" class="meta-text">入选 {{ matchResult.selectedCount }}</span>
            <span v-if="matchResult.conflictCount" class="meta-text danger">冲突 {{ matchResult.conflictCount }}</span>
            <span v-if="matchResult.snapshotHash" class="meta-text">快照 {{ matchResult.snapshotHash.slice(0, 12) }}…</span>
          </template>
          <el-button v-hasPermi="['mes:esop:match:execute']" type="primary" size="small" :loading="matching" @click="doMatch()">
            正式匹配
          </el-button>
          <el-button v-hasPermi="['mes:esop:match:execute']" size="small" :loading="matching" @click="handleRematch">
            重新匹配（新键）
          </el-button>
        </div>
      </template>
      <el-form inline label-width="90px">
        <el-form-item label="报工单ID">
          <el-input v-model="contextForm.reportId" style="width: 170px" placeholder="给出后服务端按九要素补全" />
        </el-form-item>
        <el-form-item label="生产订单">
          <el-input v-model="contextForm.moNo" style="width: 150px" placeholder="订单号（可手填）" />
        </el-form-item>
        <el-form-item label="产品编码">
          <el-input v-model="contextForm.productCode" style="width: 140px" placeholder="产品" />
        </el-form-item>
        <el-form-item label="工序序号">
          <el-input-number v-model="contextForm.operationSeq" :min="1" controls-position="right" style="width: 110px" />
        </el-form-item>
        <el-form-item label="模具">
          <el-input v-model="contextForm.moldId" style="width: 130px" placeholder="模具ID（可空）" />
        </el-form-item>
        <el-form-item>
          <span class="meta-text">上下文只读引用报工记录；ESOP 绝不回写产量（铁律）</span>
        </el-form-item>
      </el-form>
      <el-table v-if="matchHistory.length" :data="matchHistory" size="small" class="history-table">
        <el-table-column label="时间" prop="time" width="180" />
        <el-table-column label="request_key" prop="requestKey" min-width="220" show-overflow-tooltip />
        <el-table-column label="状态" width="140">
          <template #default="scope">
            <dict-tag :options="mes_esop_match_status" :value="scope.row.matchStatus" />
          </template>
        </el-table-column>
        <el-table-column v-if="canViewHistory" label="操作" width="110">
          <template #default="scope">
            <el-button link type="primary" @click="viewHistory(scope.row)">查看历史快照</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="matchHistory.length && !canViewHistory" class="meta-text history-table">
        当前账号缺少 mes:esop:match:query / mes:esop:replay:query 权限，历史快照查看入口已隐藏（不影响本次匹配与现场执行）。
      </div>
    </el-card>

    <el-row :gutter="12">
      <el-col :span="8">
        <!-- ============ 区域三：SOP 集合面板 ============ -->
        <el-card shadow="never" class="panel">
          <template #header>
            <div class="panel-header">
              <span class="panel-title">③ SOP 集合（全部入选）</span>
              <el-tag size="small" type="success">{{ sopSet.length }} 份</el-tag>
            </div>
          </template>
          <el-alert v-if="!sopSet.length && !contentMasked" type="warning" :closable="false" class="mb8"
            title="匹配成功但无入选 SOP（异常情况），请发起重新匹配或提报「SOP 缺失」异常" />
          <el-alert v-if="contentMasked" type="info" :closable="false" class="mb8"
            title="尚未取得有效匹配结果：集合与内容区已遮罩，不得用旧 SOP 冒充新条件下的有效指导" />
          <!-- 安全类缺失：显著告警，缺失≠豁免（C05） -->
          <el-alert v-if="safetyMissing.length" type="error" :closable="false" class="mb8"
            :title="`安全类 SOP 缺失：${safetyMissing.map((c: EsopCandidate) => c.sopName || c.sopCode).join('、')}（缺失不等于豁免，须立即处理）`" />
          <el-alert v-else-if="missingSet.length" type="warning" :closable="false" class="mb8"
            :title="`适用 SOP 缺失：${missingSet.map((c: EsopCandidate) => c.sopName || c.sopCode).join('、')}`" />
          <!-- 版本冲突：不进集合但显式提示（W01），员工不能自行替换 -->
          <el-alert v-if="conflictSet.length" type="error" :closable="false" class="mb8"
            :title="`版本冲突 ${conflictSet.length} 项，未进入集合：${conflictSet.map((c: EsopCandidate) => c.sopName || c.sopCode).join('、')}（请联系工艺员裁决）`" />

          <div v-for="item in sopSet" :key="item.matchItemId" class="sop-item" :class="{ focused: item.matchItemId === focusItemId, safety: item.safetyMandatoryFlag }"
            @click="setFocus(item)">
            <div class="sop-item-main">
              <span class="sop-name">{{ item.sopName || item.sopCode }}</span>
              <el-tag size="small" effect="plain">{{ item.versionNo || '-' }}</el-tag>
              <!-- 安全类常驻高亮（W01） -->
              <el-tag v-if="item.safetyMandatoryFlag" size="small" type="danger" effect="dark">⚠ 安全</el-tag>
              <el-tag v-if="item.fallbackFlag" size="small" type="warning" effect="plain">兜底</el-tag>
              <el-tag v-if="item.duplicateMergedFlag" size="small" type="info" effect="plain">归并</el-tag>
            </div>
            <div class="sop-item-sub">
              <span>{{ item.sopCode }}</span>
              <span>命中 {{ item.matchedRuleCount || 0 }} 条规则</span>
              <span v-if="item.matchReason" class="reason" :title="item.matchReason">{{ item.matchReason }}</span>
            </div>
          </div>
          <el-empty v-if="!sopSet.length && !contentMasked" description="集合为空" :image-size="60" />
          <div class="set-tip">集合内可切换查看焦点；集合外不可选择（员工不能自行替换 SOP）</div>
        </el-card>
      </el-col>

      <el-col :span="16">
        <!-- ============ 区域四：图文指导（焦点内容区） ============ -->
        <el-card shadow="never" class="panel">
          <template #header>
            <div class="panel-header">
              <span class="panel-title">④ 图文指导</span>
              <template v-if="focusCandidate">
                <el-tag size="small" type="primary" effect="plain">
                  {{ focusCandidate.sopName }} {{ focusCandidate.versionNo }}（快照版本）
                </el-tag>
                <span v-if="focusContentHash" class="meta-text">content {{ focusContentHash.slice(0, 12) }}…</span>
                <span v-if="snapshotMeta.schemaVersion" class="meta-text">{{ snapshotMeta.schemaVersion }}</span>
              </template>
              <el-button size="small" :disabled="!focusCandidate || contentMasked" :loading="viewReporting"
                @click="handleReportView">上报查看（日聚合）</el-button>
              <el-button v-hasPermi="['sop:read:ack']" size="small" type="warning" plain
                :disabled="!focusCandidate" :loading="acking" @click="handleAck">版本签收</el-button>
            </div>
          </template>
          <div v-loading="contentLoading" class="content-body">
            <div v-if="contentMasked || !focusCandidate" class="content-mask">
              <el-empty :description="contentMasked ? '匹配未成功，内容区已遮罩（FE-T28）' : '从左侧集合选择一份 SOP 查看（仅集合内）'" />
            </div>
            <template v-else>
              <div class="read-tip">查看过指导书 ≠ 确认过步骤 ≠ 真正完成作业（四表分离，不得互推）</div>
              <div v-for="step in focusContent?.steps || []" :key="step.id" class="step-doc">
                <div class="step-doc-title">
                  <span class="step-no">{{ step.stepNo }}</span>
                  <b>{{ step.stepTitle }}</b>
                  <el-tag v-if="step.safetyCriticalFlag" size="small" type="danger">安全关键</el-tag>
                  <el-tag v-if="step.mustRead" size="small" type="info" effect="plain">必读</el-tag>
                  <el-tag v-if="step.confirmRequired" size="small" type="warning" effect="plain">需确认</el-tag>
                  <el-tag v-if="step.evidenceRequired" size="small" type="success" effect="plain">需证据</el-tag>
                </div>
                <div v-if="step.contentText" class="step-doc-text">{{ step.contentText }}</div>
                <el-alert v-if="step.warningText" type="warning" :closable="false" class="step-warn">
                  <template #title>⚠ {{ step.warningText }}</template>
                </el-alert>
                <div v-if="step.paramCode || step.lowerLimit != null || step.upperLimit != null" class="step-param">
                  参数：{{ step.paramName || step.paramCode }}
                  范围 <b>[{{ step.lowerLimit ?? '-' }} ~ {{ step.upperLimit ?? '-' }}] {{ step.unit || '' }}</b>
                  （闭区间，最终判定由后端执行；前端只展示）
                  <span v-if="step.tolerance">允许误差 {{ step.tolerance }}</span>
                </div>
                <!-- 绑到该步骤的图片/视频（媒体绑定具体 SOP 版本，走 DMS 引用） -->
                <div v-if="(focusContent?.medias || []).filter((m: SopSnapshotMedia) => m.relatedStepId === step.id).length" class="step-media">
                  <div v-for="m in (focusContent?.medias || []).filter((x: SopSnapshotMedia) => x.relatedStepId === step.id)" :key="m.id" class="media-chip">
                    <el-tag size="small" effect="plain">{{ m.mediaKind }}</el-tag>
                    <span>{{ m.title || '资料' }}</span>
                  </div>
                </div>
              </div>
              <!-- 全局资料 -->
              <div v-if="(focusContent?.medias || []).filter((m: SopSnapshotMedia) => !m.relatedStepId).length" class="global-media">
                <div class="media-title">随版资料</div>
                <div v-for="m in (focusContent?.medias || []).filter((x: SopSnapshotMedia) => !x.relatedStepId)" :key="m.id" class="media-chip">
                  <el-tag size="small" effect="plain">{{ m.mediaKind }}</el-tag>
                  <span>{{ m.title || '资料' }}</span>
                  <el-button link type="primary" @click="proxy.$modal.msg('预览/下载统一走 DMS 文件引用（file_id=' + m.fileId + '）')">
                    查看
                  </el-button>
                </div>
              </div>
            </template>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- ============ 区域五：步骤执行流（FE-05） ============ -->
    <StepExecutionPanel
      :employee-id="employeeId"
      :focus-candidate="focusCandidate"
      :require-employee="requireEmployee"
      @changed="onExecutionChanged"
      @execution="(id?: string) => (executionId = id)"
    />

    <!-- ============ 区域六：证据采集 ============ -->
    <EvidencePanel :employee-id="employeeId" :execution-id="executionId" :require-employee="requireEmployee" />

    <!-- 异常入口（浮窗按钮 + 对话框） -->
    <div class="issue-fab">
      <el-button v-hasPermi="['mes:esop:exception:add']" type="danger" circle size="large" icon="Warning"
        title="现场异常" @click="issueVisible = true" />
    </div>
    <SopIssueDialog v-model="issueVisible" :context="{ moNo: contextForm.moNo, reportId: contextForm.reportId, operationSeq: contextForm.operationSeq }"
      :focus-candidate="focusCandidate" />
  </div>
</template>

<style scoped>
.esop-workbench .panel {
  margin-bottom: 12px;
}
.skill-strip {
  margin-top: 4px;
}
.skill-strip__head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}
.skill-strip__title {
  font-size: 12px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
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
.meta-text {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.meta-text.danger {
  color: var(--el-color-danger);
}
.history-table {
  margin-top: 4px;
}
.hint-icon {
  margin-left: 4px;
  color: var(--el-color-warning);
  vertical-align: middle;
}
.mb8 {
  margin-bottom: 8px;
}
.sop-item {
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
  padding: 8px 10px;
  margin-bottom: 8px;
  cursor: pointer;
}
.sop-item:hover {
  border-color: var(--el-color-primary-light-5);
}
.sop-item.focused {
  border-color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
}
.sop-item.safety {
  border-left: 4px solid var(--el-color-danger);
  background: var(--el-color-danger-light-9);
}
.sop-item-main {
  display: flex;
  align-items: center;
  gap: 6px;
}
.sop-name {
  font-weight: 600;
}
.sop-item-sub {
  display: flex;
  gap: 10px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-top: 2px;
}
.sop-item-sub .reason {
  max-width: 160px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.set-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.content-body {
  min-height: 200px;
}
.read-tip {
  font-size: 12px;
  color: var(--el-color-warning);
  margin-bottom: 8px;
}
.step-doc {
  border-bottom: 1px dashed var(--el-border-color-lighter);
  padding: 8px 0;
}
.step-doc-title {
  display: flex;
  align-items: center;
  gap: 6px;
}
.step-no {
  display: inline-block;
  width: 22px;
  height: 22px;
  line-height: 22px;
  text-align: center;
  border-radius: 50%;
  background: var(--el-color-primary);
  color: #fff;
  font-size: 12px;
}
.step-doc-text {
  white-space: pre-wrap;
  margin: 4px 0;
  color: var(--el-text-color-regular);
}
.step-warn {
  margin: 4px 0;
}
.step-param {
  font-size: 13px;
  color: var(--el-color-info);
}
.step-media,
.global-media {
  margin-top: 4px;
}
.media-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-right: 12px;
  font-size: 12px;
}
.media-title {
  font-weight: 600;
  margin: 6px 0 2px;
}
.issue-fab {
  position: fixed;
  right: 24px;
  bottom: 80px;
  z-index: 2000;
}
</style>
