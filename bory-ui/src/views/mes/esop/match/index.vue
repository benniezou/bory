<script setup lang="ts" name="MesEsopMatch">
/**
 * FE-03 ESOP 自动匹配测试与结果展示（工作台 + 历史/详情/回放）
 *
 * - Z06/Z11 三动作拆分且分权：模拟(test，重算语义，不落正式记录)、正式(execute，requestKey 幂等落库)、
 *   回放(replay，只读快照恒等，绝不重算)。模拟权限不能触发正式匹配。
 * - Z05/FE-G21：模拟结果不产生正式匹配主记录/执行/签收/证据（服务端隔离，前端显著标注）。
 * - Z08：从订单/报工加载为只读快照，绝不回写订单；context_source 显式记录。
 * - Z07/Y04：路线版本置灰恒 ANY，缺失不判 INCOMPLETE_CONTEXT。
 * - 本页不改规则、不手工指定 SOP（FE-03-04）；修正走规则配置页。
 * - 前端不重复实现匹配算法：全部结果由后端接口返回，此处仅渲染。
 * 路由由后端 sys_menu 下发（component: mes/esop/match/index）。
 */
import {
  executeMatch,
  getMatchDetail,
  getMatchExplanation,
  listMatchHistory,
  replayMatch,
  testMatch,
  type EsopMatchHistoryQuery,
  type EsopMatchRecord,
  type EsopMatchRequest,
  type EsopMatchResult,
} from '@/api/mes/esop/esopMatch'
import { getMo, listMo } from '@/api/mes/production/order/order'
import type { ProductionOrder, ProductionWorkReport } from '@/types/api/mes/production/order/order'
import { listMaterialOptions } from '@/api/material/info'
import type { MaterialOption } from '@/types/api/material/info'
import { querySelectableSites } from '@/api/site'
import type { SiteNode } from '@/types/api/site'
import { checkPermi } from '@/utils/permission'
import MatchResultPanel from './MatchResultPanel.vue'

const { proxy } = getCurrentInstance() as any
const { mes_esop_match_status, mes_esop_match_request_mode } = useDict('mes_esop_match_status', 'mes_esop_match_request_mode')

const activeTab = ref<'workbench' | 'history'>('workbench')

// ==================== 工作台：六种加载方式（§2.2） ====================
/** ORDER=从生产订单加载 / REPORT=从历史报工加载 / MANUAL=手动输入（三者均只读或分级校验，不回写订单 Z08） */
const loadMode = ref<'ORDER' | 'REPORT' | 'MANUAL'>('MANUAL')
const orderOptions = ref<ProductionOrder[]>([])
const orderLoading = ref(false)
const selectedOrderId = ref<string>()
const loadedOrder = ref<ProductionOrder | null>(null)
const reportOptions = ref<ProductionWorkReport[]>([])
const selectedReportId = ref<string>()

/** 「指定规则行链版本重算」：EsopMatchRequestDTO.applicabilityRowId（仅 TEST 模拟生效，FORMAL 服务端忽略并提示） */

function searchOrders(keyword: string) {
  if (!keyword) return
  orderLoading.value = true
  listMo({ moNo: keyword, pageNum: 1, pageSize: 20 } as any)
    .then((res) => {
      orderOptions.value = res.rows || []
    })
    .finally(() => (orderLoading.value = false))
}

/** 从生产订单加载真实条件：读 design_snapshot 口径字段，只读填充（Z08） */
function onOrderChange(id?: string) {
  if (!id) return
  getMo(id).then((res) => {
    const order = res.data
    if (!order) return
    loadedOrder.value = order
    reportOptions.value = order.reports || []
    selectedReportId.value = undefined
    req.moId = order.id
    req.moNo = order.moNo
    req.productId = order.productId
    req.productCode = order.productCode
    req.bomId = order.bomId
    req.bomVersion = order.bomVersion
    // 工序/工位/设备等按所选报工九要素补全；未选报工时留空由用户补齐（仍走分级校验）
    req.operationSeq = undefined
    req.operationName = undefined
    req.workstationSiteId = undefined
    req.equipmentCode = undefined
    req.contextSource = 'ORDER_DESIGN'
  })
}

/** 从历史生产记录（报工单九要素）加载 */
function onReportChange(reportId?: string) {
  if (!reportId) return
  const hit = reportOptions.value.find((r: ProductionWorkReport) => r.id === reportId)
  if (!hit) return
  req.reportId = hit.id
  req.operationSeq = hit.operationSeq
  req.operationName = hit.operationName
  req.workstationSiteId = hit.workstationSiteId
  req.equipmentCode = hit.equipmentCode
  req.contextSource = 'ORDER_DESIGN'
}

function onModeChange(mode: string) {
  if (mode === 'MANUAL') {
    req.contextSource = 'MANUAL'
    req.reportId = undefined
  }
}

// ==================== 上下文输入（§2.1 分级：产品/工序/时间/来源必需，其余可空按 ANY） ====================
function emptyReq(): EsopMatchRequest {
  return {
    requestKey: undefined,
    reportId: undefined,
    moId: undefined,
    moNo: undefined,
    productId: undefined,
    productCode: undefined,
    operationSeq: undefined,
    operationName: undefined,
    workstationSiteId: undefined,
    equipmentCode: undefined,
    equipmentTypeCode: undefined,
    moldTypeCode: undefined,
    bomId: undefined,
    bomVersion: undefined,
    contextTime: undefined,
    contextSource: 'MANUAL',
    applicabilityRowId: undefined,
  }
}
const req = reactive<EsopMatchRequest>(emptyReq())

const productOptions = ref<MaterialOption[]>([])
const siteOptions = ref<SiteNode[]>([])
function loadSelects() {
  listMaterialOptions({}).then((res) => (productOptions.value = res.data || []))
  querySelectableSites({ usageCode: 'PRODUCTION' }).then((res) => (siteOptions.value = res.data || []))
}
loadSelects()

const reqFormRef = ref()
const reqRules = {
  productId: [{ required: true, message: '产品为必需上下文，缺失将判 INCOMPLETE_CONTEXT', trigger: 'change' }],
  operationSeq: [{ required: true, message: '工序序号为必需（文本锚点）', trigger: 'blur' }],
  operationName: [{ required: true, message: '工序名称为必需（文本锚点）', trigger: 'blur' }],
  contextTime: [{ required: true, message: '测试时间为必需（区间判定用）', trigger: 'change' }],
}

/** 必需项齐全性即时提示（未知 ≠ 通配：前端不把未填显示为"不限"） */
const missingRequired = computed(() => {
  const miss: string[] = []
  if (!req.productId) miss.push('产品')
  if (req.operationSeq === undefined || req.operationSeq === null) miss.push('工序序号')
  if (!req.operationName) miss.push('工序名称')
  if (!req.contextTime) miss.push('测试时间')
  return miss
})

// ==================== 三动作（Z06 核心：模拟重算 / 正式幂等 / 回放只读） ====================
const running = ref(false)
const testResult = ref<EsopMatchResult | null>(null)
const recalcNotice = ref(false)

/** requestKey 幂等管理（Z10/8.8）：同一逻辑请求（上下文字节级不变）重试复用同键；改动即换新键 */
const formalKey = ref<string>()
const formalSignature = ref<string>()
function contextSignature(): string {
  const { requestKey: _omit, ...rest } = req
  return JSON.stringify(rest)
}
function ensureFormalKey() {
  const sig = contextSignature()
  if (formalKey.value !== undefined && formalSignature.value === sig) return formalKey.value
  formalKey.value = (crypto as any).randomUUID ? crypto.randomUUID() : String(Date.now()) + '-' + Math.random().toString(36).slice(2)
  formalSignature.value = sig
  return formalKey.value
}

async function validateReq(): Promise<boolean> {
  return reqFormRef.value
    .validate()
    .then(() => true)
    .catch(() => false)
}

/** 模拟匹配（test 权限；服务端生成一次性键，结果可能与历史不同——重算语义） */
async function doTest() {
  if (!(await validateReq())) return
  running.value = true
  recalcNotice.value = true
  try {
    const { requestKey: _k, ...payload } = { ...req }
    const res = await testMatch(payload as EsopMatchRequest)
    testResult.value = res.data || null
  } finally {
    running.value = false
  }
}

/** 正式匹配（execute 权限；携幂等键落库，空结果也落主记录） */
async function doExecute() {
  if (!(await validateReq())) return
  await proxy?.$modal.confirm(
    '正式匹配将以当前 requestKey 落库（同键重试幂等零写，空结果也生成主记录），并可被执行记录引用。确认从管理端发起？',
  )
  running.value = true
  recalcNotice.value = false
  try {
    const payload: EsopMatchRequest = { ...req, requestKey: ensureFormalKey() }
    // 指定规则行重算仅 TEST 模拟生效（FORMAL 服务端忽略并提示），正式匹配不提交该字段避免误解
    delete payload.applicabilityRowId
    const res = await executeMatch(payload)
    testResult.value = res.data || null
    proxy?.$modal.msgSuccess('正式匹配完成（结果幂等：同键重复提交返回既有结果）')
    loadHistory()
  } finally {
    running.value = false
  }
}

function clearReq() {
  Object.assign(req, emptyReq())
  selectedOrderId.value = undefined
  loadedOrder.value = null
  reportOptions.value = []
  selectedReportId.value = undefined
  testResult.value = null
  recalcNotice.value = false
  formalKey.value = undefined
  nextTick(() => reqFormRef.value?.clearValidate())
}

// ==================== 保存测试案例（FE-G22：载体未定，一期仅前端本地） ====================
const CASE_STORE_KEY = 'bory-esop-match-cases-v1'
interface LocalCase {
  name: string
  savedAt: string
  payload: EsopMatchRequest
}
const localCases = ref<LocalCase[]>([])
const selectedCase = ref<string>()
function loadLocalCases() {
  try {
    localCases.value = JSON.parse(localStorage.getItem(CASE_STORE_KEY) || '[]')
  } catch {
    localCases.value = []
  }
}
loadLocalCases()

async function saveCase() {
  const input = await proxy?.$modal
    .prompt?.('请输入案例名称（仅保存在本机浏览器，不上传服务端——FE-G22 载体未定）')
    .catch(() => null)
  const name = input?.value
  if (!name) return
  const { requestKey: _k, ...payload } = { ...req }
  localCases.value = [
    { name, savedAt: new Date().toISOString(), payload: payload as EsopMatchRequest },
    ...localCases.value.filter((c: LocalCase) => c.name !== name),
  ].slice(0, 20)
  localStorage.setItem(CASE_STORE_KEY, JSON.stringify(localCases.value))
  proxy?.$modal.msgSuccess('案例已保存到本机')
}

function applyCase(name: string) {
  const hit = localCases.value.find((c: LocalCase) => c.name === name)
  if (!hit) return
  Object.assign(req, emptyReq(), hit.payload)
  proxy?.$modal.msgSuccess(`已载入本地案例「${hit.name}」（上下文来源按其快照）`)
}

function removeCase(name: string) {
  localCases.value = localCases.value.filter((c: LocalCase) => c.name !== name)
  localStorage.setItem(CASE_STORE_KEY, JSON.stringify(localCases.value))
}

// ==================== 匹配历史（只读，不 join 现行规则） ====================
/** 后端匹配历史端点权限：v1 match:history 或 FE-07/FE-08 只读别名；无权限时不自动请求避免 403 */
const canQueryHistory = checkPermi(['mes:esop:match:history', 'mes:esop:replay:query', 'mes:esop:dashboard:query'])
const historyLoading = ref(false)
const historyList = ref<EsopMatchRecord[]>([])
const historyTotal = ref(0)
const historyQuery = reactive<EsopMatchHistoryQuery>({
  pageNum: 1,
  pageSize: 10,
  moNo: undefined,
  reportId: undefined,
  matchStatus: undefined,
  matchMode: undefined,
  requestKey: undefined,
})

function loadHistory() {
  if (!canQueryHistory) return
  historyLoading.value = true
  listMatchHistory({ ...historyQuery })
    .then((res) => {
      historyList.value = res.rows || []
      historyTotal.value = res.total || 0
    })
    .finally(() => (historyLoading.value = false))
}
function handleHistoryQuery() {
  historyQuery.pageNum = 1
  loadHistory()
}
function resetHistoryQuery() {
  proxy?.resetForm('historyQueryRef')
  handleHistoryQuery()
}

// 详情 / 回放抽屉（Z06：回放只读快照恒等；详情按现存记录展示——两者均不可覆盖历史）
const drawerVisible = ref(false)
const drawerLoading = ref(false)
const drawerResult = ref<EsopMatchResult | null>(null)
const drawerLabel = ref('')
const drawerTip = ref('')

function openDetail(row: EsopMatchRecord) {
  drawerLabel.value = '结果详情（现存落库记录，只读）'
  drawerTip.value = '历史不可重算覆盖（FE-03-05）：需要重新判定时请用「按此条件重算」，其结果可能与当时不同。'
  drawerVisible.value = true
  drawerLoading.value = true
  getMatchDetail(String(row.id))
    .then((res) => (drawerResult.value = res.data || null))
    .finally(() => (drawerLoading.value = false))
}

function openReplay(row: EsopMatchRecord) {
  drawerLabel.value = '历史回放（只读 rule_snapshot / version_snapshot，结果恒等于当时，Z06）'
  drawerTip.value = '回放不 join 现行规则与 SOP 表：即使规则已改版，此处展示仍是当时的匹配现场。'
  drawerVisible.value = true
  drawerLoading.value = true
  replayMatch(String(row.id))
    .then((res) => (drawerResult.value = res.data || null))
    .finally(() => (drawerLoading.value = false))
}

/** 逐维解释：按已落库快照重渲染结构化判定（只读不重算；权限 query or replay，后端 @ss or 双码） */
function openExplanation(row: EsopMatchRecord) {
  drawerLabel.value = '逐维解释（按已落库快照重渲染，只读不重算）'
  drawerTip.value = '解释端点恒等返回当时 evaluation 段；历史行无结构化段时回落 matchReason 文本。'
  drawerVisible.value = true
  drawerLoading.value = true
  getMatchExplanation(String(row.id))
    .then((res) => (drawerResult.value = res.data || null))
    .finally(() => (drawerLoading.value = false))
}

/** 按历史条件重算：预填工作台并切到模拟（明确"重算 ≠ 回放"） */
function openRecalc(row: EsopMatchRecord) {
  Object.assign(req, emptyReq(), {
    reportId: row.reportId,
    moNo: row.moNo,
    productId: row.productId,
    productCode: row.productCode,
    operationSeq: row.operationSeq,
    workstationSiteId: row.workstationSiteId,
    equipmentCode: row.equipmentCode,
    bomVersion: row.bomVersion,
    contextTime: row.contextTime,
    contextSource: row.contextSource || 'MANUAL',
  })
  loadMode.value = row.reportId ? 'REPORT' : 'MANUAL'
  activeTab.value = 'workbench'
  testResult.value = null
  recalcNotice.value = true
  proxy?.$modal.msg('已按该记录条件预填：这是「重算」而非「回放」，结果可能与当时不同')
}

loadHistory()
</script>

<template>
  <div class="app-container">
    <el-tabs v-model="activeTab">
      <!-- ============ FE-03-01 匹配测试工作台 ============ -->
      <el-tab-pane label="匹配测试工作台" name="workbench">
        <el-alert
          type="info"
          :closable="false"
          show-icon
          title="三动作严格分离（Z06/Z11）：模拟=按指定时间用现行规则重新判定（不落正式记录、不产生执行/签收/证据，FE-T19）；正式=requestKey 幂等落库；回放=只读历史快照恒等。模拟权限与正式权限独立。"
          style="margin-bottom: 12px"
        />
        <el-row :gutter="16">
          <el-col :span="13">
            <el-card shadow="never">
              <template #header>
                <div style="display: flex; justify-content: space-between; align-items: center">
                  <span>上下文输入</span>
                  <el-radio-group v-model="loadMode" size="small" @change="onModeChange">
                    <el-radio-button value="ORDER">从生产订单加载</el-radio-button>
                    <el-radio-button value="REPORT">从历史报工加载</el-radio-button>
                    <el-radio-button value="MANUAL">手动输入</el-radio-button>
                  </el-radio-group>
                </div>
              </template>

              <div v-if="loadMode !== 'MANUAL'" style="margin-bottom: 12px">
                <el-form label-width="90px">
                  <el-form-item label="生产订单">
                    <el-select
                      v-model="selectedOrderId"
                      placeholder="输入工单号搜索（只读快照，绝不回写订单 Z08）"
                      filterable
                      remote
                      clearable
                      :remote-method="searchOrders"
                      :loading="orderLoading"
                      style="width: 100%"
                      @change="onOrderChange"
                    >
                      <el-option
                        v-for="o in orderOptions"
                        :key="o.id"
                        :label="[o.moNo, o.productCode, o.productName].filter(Boolean).join(' / ')"
                        :value="o.id!"
                      />
                    </el-select>
                  </el-form-item>
                  <el-form-item v-if="loadMode === 'REPORT'" label="报工记录">
                    <el-select
                      v-model="selectedReportId"
                      placeholder="从该订单历史报工中选择（九要素）"
                      :disabled="!loadedOrder"
                      clearable
                      style="width: 100%"
                      @change="onReportChange"
                    >
                      <el-option
                        v-for="r in reportOptions"
                        :key="r.id"
                        :label="[r.reportNo, r.operationSeq, r.operationName, r.workstationSiteName].filter(Boolean).join(' / ')"
                        :value="r.id!"
                      />
                    </el-select>
                  </el-form-item>
                </el-form>
                <div style="font-size: 12px; color: #909399; margin-bottom: 8px">
                  订单/报工加载为只读预填；工序、工位、设备以所选报工为准，其余仍可修改后提交（手动值同样走服务端分级校验）。
                </div>
              </div>

              <el-form ref="reqFormRef" :model="req" :rules="reqRules" label-width="110px">
                <el-form-item label="产品" prop="productId">
                  <el-select v-model="req.productId" placeholder="必需" filterable clearable style="width: 100%" @change="
                    (id: string) => {
                      const hit = productOptions.find((m: MaterialOption) => m.id === id)
                      req.productCode = hit?.materialCode
                    }
                  ">
                    <el-option
                      v-for="m in productOptions"
                      :key="m.id"
                      :label="[m.materialCode, m.materialName].filter(Boolean).join(' - ')"
                      :value="m.id!"
                    />
                  </el-select>
                </el-form-item>
                <el-form-item label="工序序号" prop="operationSeq">
                  <el-input-number v-model="req.operationSeq" :min="0" :controls="false" placeholder="必需，如 20" style="width: 100%" />
                </el-form-item>
                <el-form-item label="工序名称" prop="operationName">
                  <el-input v-model="req.operationName" placeholder="必需，报工单文本口径，如 冲压" maxlength="100" />
                </el-form-item>
                <el-form-item label="工艺路线版本">
                  <el-input model-value="不限（一期恒 ANY 且置灰，缺路线不判上下文不完整 Z07）" disabled />
                </el-form-item>
                <el-form-item label="指定设备">
                  <el-input v-model="req.equipmentCode" placeholder="可空（缺值按 ANY 判定）" maxlength="50" />
                </el-form-item>
                <el-form-item label="设备类型">
                  <el-input v-model="req.equipmentTypeCode" placeholder="可空，按编码" maxlength="50" />
                </el-form-item>
                <el-form-item label="模具类型">
                  <el-input v-model="req.moldTypeCode" placeholder="可空（具体模具 ID 二期置灰 Y07）" maxlength="50" />
                </el-form-item>
                <el-form-item label="工位">
                  <el-select v-model="req.workstationSiteId" placeholder="可空" filterable clearable style="width: 100%">
                    <el-option
                      v-for="s in siteOptions"
                      :key="s.id"
                      :label="[s.siteCode, s.siteName].filter(Boolean).join(' - ')"
                      :value="s.id!"
                    />
                  </el-select>
                </el-form-item>
                <el-form-item label="BOM 版本">
                  <el-input v-model="req.bomVersion" placeholder="可空" maxlength="50" />
                </el-form-item>
                <el-form-item label="测试时间" prop="contextTime">
                  <el-date-picker
                    v-model="req.contextTime"
                    type="datetime"
                    value-format="YYYY-MM-DD HH:mm:ss"
                    placeholder="必需：区间左闭右开判定基准；可指定历史时刻检查有效期（属重算）"
                    style="width: 100%"
                  />
                </el-form-item>
                <el-form-item label="上下文来源">
                  <el-select v-model="req.contextSource" style="width: 100%">
                    <el-option label="订单/报工快照（ORDER_DESIGN）" value="ORDER_DESIGN" />
                    <el-option label="手工补录（MANUAL）" value="MANUAL" />
                  </el-select>
                </el-form-item>
                <el-form-item label="指定规则行">
                  <el-input
                    v-model="req.applicabilityRowId"
                    placeholder="可空：填规则行 ID（applicabilityRowId）按该行链版本重算"
                    clearable
                    style="width: 100%"
                  />
                  <span style="font-size: 12px; color: #909399">仅测试模拟生效（候选集限定为该具体行，含非 ACTIVE 行预演）；正式匹配服务端忽略该参数并提示。</span>
                </el-form-item>
              </el-form>

              <el-alert
                v-if="missingRequired.length"
                type="warning"
                :closable="false"
                :title="`必需上下文未齐：${missingRequired.join('、')}——提交后服务端将判 INCOMPLETE_CONTEXT（未填不会按不限处理）`"
                style="margin-bottom: 12px"
              />

              <el-row :gutter="8">
                <el-col :span="8">
                  <el-button
                    v-hasPermi="['mes:esop:match:test']"
                    type="primary"
                    plain
                    icon="MagicStick"
                    :loading="running"
                    style="width: 100%"
                    @click="doTest"
                  >模拟匹配</el-button>
                </el-col>
                <el-col :span="8">
                  <el-button
                    v-hasPermi="['mes:esop:match:execute']"
                    type="danger"
                    plain
                    icon="Position"
                    :loading="running"
                    style="width: 100%"
                    @click="doExecute"
                  >正式匹配</el-button>
                </el-col>
                <el-col :span="8">
                  <el-button icon="RefreshLeft" style="width: 100%" @click="clearReq">清空</el-button>
                </el-col>
              </el-row>
              <div style="margin-top: 10px; display: flex; gap: 8px; align-items: center">
                <el-select v-model="selectedCase" placeholder="载入本机保存的测试案例" clearable filterable size="small" style="width: 220px" @change="applyCase">
                  <el-option v-for="c in localCases" :key="c.name" :label="`${c.name}（${c.savedAt.slice(0, 10)}）`" :value="c.name" />
                </el-select>
                <el-button size="small" @click="saveCase">保存案例(本机)</el-button>
                <el-button v-if="selectedCase" size="small" type="text" style="color: #f56c6c" @click="removeCase(selectedCase!)">删除当前选中案例</el-button>
                <span style="font-size: 12px; color: #909399">案例库服务端载体未定（FE-G22），一期仅本机 localStorage。</span>
              </div>
            </el-card>
          </el-col>

          <el-col :span="11">
            <el-card shadow="never">
              <template #header>
                <span>匹配结果</span>
                <el-tag v-if="testResult && recalcNotice" size="small" type="warning" style="margin-left: 8px">重算结果，可能与历史当时不同</el-tag>
              </template>
              <MatchResultPanel
                :result="testResult"
                :loading="running"
                :action-label="
                  testResult?.matchMode === 'FORMAL' || formalKey && testResult?.requestKey === formalKey
                    ? '正式匹配（已按 requestKey 幂等落库）'
                    : '模拟匹配（重算语义，不产生执行/签收/证据，FE-G21）'
                "
                :action-tip="
                  testResult?.matchMode === 'TEST' || testResult?.matchId == null
                    ? '与正式落库隔离：历史记录中不应出现本次模拟'
                    : '同键重试返回既有结果（零写）'
                "
              />
            </el-card>
          </el-col>
        </el-row>
      </el-tab-pane>

      <!-- ============ 匹配历史（FE-03-05 只读；无 match:history 等权限时隐藏且不请求） ============ -->
      <el-tab-pane v-if="canQueryHistory" label="匹配历史" name="history">
        <el-form ref="historyQueryRef" v-show="true" :model="historyQuery" inline>
          <el-form-item label="工单号" prop="moNo">
            <el-input v-model="historyQuery.moNo" placeholder="工单号" clearable style="width: 150px" @keyup.enter="handleHistoryQuery" />
          </el-form-item>
          <el-form-item label="报工ID" prop="reportId">
            <el-input v-model="historyQuery.reportId" placeholder="报工单ID" clearable style="width: 160px" @keyup.enter="handleHistoryQuery" />
          </el-form-item>
          <el-form-item label="幂等键" prop="requestKey">
            <el-input v-model="historyQuery.requestKey" placeholder="requestKey" clearable style="width: 200px" @keyup.enter="handleHistoryQuery" />
          </el-form-item>
          <el-form-item label="主状态" prop="matchStatus">
            <el-select v-model="historyQuery.matchStatus" placeholder="全部" clearable style="width: 150px">
              <el-option v-for="d in mes_esop_match_status" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="模式" prop="matchMode">
            <el-select v-model="historyQuery.matchMode" placeholder="全部" clearable style="width: 110px">
              <el-option v-for="d in mes_esop_match_request_mode" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="handleHistoryQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetHistoryQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <el-table v-loading="historyLoading" :data="historyList" border>
          <el-table-column label="匹配ID" prop="id" width="170" show-overflow-tooltip />
          <el-table-column label="模式" width="80" align="center">
            <template #default="scope">
              <dict-tag :options="mes_esop_match_request_mode" :value="scope.row.matchMode" />
            </template>
          </el-table-column>
          <el-table-column label="主状态" width="120" align="center">
            <template #default="scope">
              <dict-tag :options="mes_esop_match_status" :value="scope.row.matchStatus" />
            </template>
          </el-table-column>
          <el-table-column label="工单号" prop="moNo" width="130" show-overflow-tooltip />
          <el-table-column label="报工ID" prop="reportId" width="150" show-overflow-tooltip />
          <el-table-column label="产品" prop="productCode" width="120" show-overflow-tooltip />
          <el-table-column label="工序" width="80" align="center">
            <template #default="scope">{{ scope.row.operationSeq ?? '-' }}</template>
          </el-table-column>
          <el-table-column label="候选/选中/冲突" width="120" align="center">
            <template #default="scope">{{ scope.row.candidateCount }}/{{ scope.row.selectedCount }}/{{ scope.row.conflictCount }}</template>
          </el-table-column>
          <el-table-column label="幂等键" prop="requestKey" min-width="180" show-overflow-tooltip />
          <el-table-column label="算法版本" prop="matchRuleVersion" width="130" show-overflow-tooltip />
          <el-table-column label="上下文时刻" prop="contextTime" width="160" align="center" />
          <el-table-column label="操作" width="310" align="center" fixed="right">
            <template #default="scope">
              <el-button v-hasPermi="['mes:esop:match:query']" link type="primary" @click="openDetail(scope.row)">详情</el-button>
              <el-button v-hasPermi="['mes:esop:match:replay']" link type="warning" @click="openReplay(scope.row)">回放(快照)</el-button>
              <el-button v-hasPermi="['mes:esop:match:query', 'mes:esop:match:replay']" link type="info" @click="openExplanation(scope.row)">逐维解释</el-button>
              <el-button v-hasPermi="['mes:esop:match:test']" link type="success" @click="openRecalc(scope.row)">按此重算</el-button>
            </template>
          </el-table-column>
        </el-table>

        <pagination
          v-show="historyTotal > 0"
          v-model:page="historyQuery.pageNum"
          v-model:limit="historyQuery.pageSize"
          :total="historyTotal"
          @pagination="loadHistory"
        />
      </el-tab-pane>
    </el-tabs>

    <!-- 详情/回放抽屉（只读；历史不可重算覆盖） -->
    <el-drawer v-model="drawerVisible" size="70%" append-to-body :title="drawerLabel">
      <MatchResultPanel :result="drawerResult" :loading="drawerLoading" :action-label="drawerLabel" :action-tip="drawerTip" />
    </el-drawer>
  </div>
</template>
