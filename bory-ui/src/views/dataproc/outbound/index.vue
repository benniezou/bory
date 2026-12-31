<template>
  <div class="app-container">
    <!-- 双轨里的「对内运维」一轨：任务台账与出网白名单同页两 Tab，机器接入层 /api/v1/outbound 不在本页面暴露 -->
    <el-tabs v-model="activeTab">
      <el-tab-pane label="任务台账" name="task">
    <!-- 状态分布卡片：点击即按该状态过滤 -->
    <el-row :gutter="12" class="mb8">
      <el-col v-for="card in statCards" :key="card.key" :xs="12" :sm="8" :md="6" :lg="4">
        <el-card shadow="hover" class="stat-card" :class="{ active: queryParams.status === card.status }"
          @click="handleStatCard(card.status)">
          <div class="stat-label">{{ card.label }}</div>
          <div class="stat-value" :style="{ color: card.color }">{{ stats[card.key] ?? 0 }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px">
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="全部状态" clearable style="width: 160px">
          <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="租户" prop="tenantId">
        <el-input v-model="queryParams.tenantId" placeholder="请输入租户标识" clearable style="width: 160px"
          @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="业务类型" prop="bizType">
        <el-input v-model="queryParams.bizType" placeholder="WEBHOOK/WORKFLOW/MANUAL" clearable style="width: 170px"
          @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="业务单号" prop="bizTraceId">
        <el-input v-model="queryParams.bizTraceId" placeholder="请输入业务单据号" clearable style="width: 180px"
          @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="目标域名" prop="targetHost">
        <el-input v-model="queryParams.targetHost" placeholder="请输入目标 host" clearable style="width: 180px"
          @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Promotion" @click="handleOpenSubmit"
          v-hasPermi="['system:outbound:submit']">手工投递</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button icon="Refresh" @click="refreshAll">刷新</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table v-loading="loading" :data="taskList">
      <el-table-column label="任务号" align="center" prop="taskId" width="180" show-overflow-tooltip />
      <el-table-column label="状态" align="center" prop="status" width="110">
        <template #default="scope">
          <el-tag :type="statusMeta(scope.row.status).tag">{{ statusMeta(scope.row.status).label }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="业务类型" align="center" prop="bizType" width="100" show-overflow-tooltip />
      <el-table-column label="租户" align="center" prop="tenantId" width="120" show-overflow-tooltip />
      <el-table-column label="目标" align="center" min-width="240" show-overflow-tooltip>
        <template #default="scope">
          <span class="mono">{{ scope.row.httpMethod }} {{ scope.row.targetScheme }}://{{ scope.row.targetHost
          }}{{ scope.row.targetPath }}</span>
        </template>
      </el-table-column>
      <el-table-column label="尝试" align="center" width="90">
        <template #default="scope">{{ scope.row.attemptNo ?? 0 }} / {{ scope.row.maxAttempts ?? '-' }}</template>
      </el-table-column>
      <el-table-column label="最近结局" align="center" width="150" show-overflow-tooltip>
        <template #default="scope">
          <span>{{ scope.row.lastOutcome || '-' }}</span>
          <span v-if="scope.row.lastStatusCode" class="mono"> ({{ scope.row.lastStatusCode }})</span>
        </template>
      </el-table-column>
      <el-table-column label="错误信息" align="center" prop="lastErrorMsg" min-width="180" show-overflow-tooltip>
        <template #default="scope">{{ scope.row.lastErrorMsg || '-' }}</template>
      </el-table-column>
      <el-table-column label="下次重试" align="center" prop="nextRetryTime" width="160" show-overflow-tooltip>
        <template #default="scope">{{ scope.row.nextRetryTime || '-' }}</template>
      </el-table-column>
      <el-table-column label="创建时间" align="center" prop="createTime" width="160" show-overflow-tooltip />
      <el-table-column label="操作" align="center" width="240" fixed="right" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="View" @click="handleDetail(scope.row)"
            v-hasPermi="['system:outbound:list']">详情</el-button>
          <el-button link type="primary" icon="VideoPlay" :disabled="!canExecute(scope.row)"
            @click="handleExecute(scope.row)" v-hasPermi="['system:outbound:execute']">立即执行</el-button>
          <el-button link type="warning" icon="RefreshRight" :disabled="!canReplay(scope.row)"
            @click="handleReplay(scope.row)" v-hasPermi="['system:outbound:replay']">重推</el-button>
          <el-button link type="danger" icon="CircleClose" :disabled="!canCancel(scope.row)"
            @click="handleCancel(scope.row)" v-hasPermi="['system:outbound:cancel']">取消</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum"
      v-model:limit="queryParams.pageSize" @pagination="getList" />

    <!-- 详情抽屉：任务全字段 + 尝试轨迹 -->
    <el-drawer v-model="detailOpen" title="外呼任务详情" size="60%" append-to-body>
      <div v-loading="detailLoading">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="任务号">{{ detail.taskId }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="statusMeta(detail.status).tag">{{ statusMeta(detail.status).label }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="业务类型">{{ detail.bizType || '-' }}</el-descriptions-item>
          <el-descriptions-item label="业务单号">{{ detail.bizTraceId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="租户">{{ detail.tenantId || '-' }}</el-descriptions-item>
          <el-descriptions-item label="幂等键">{{ detail.idempotencyKey || '-' }}</el-descriptions-item>
          <el-descriptions-item label="目标" :span="2">
            <span class="mono">{{ detail.httpMethod }} {{ detail.targetScheme }}://{{ detail.targetHost
            }}{{ detail.targetPath }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="认证类型">{{ detail.authType || '-' }}</el-descriptions-item>
          <el-descriptions-item label="凭据引用">{{ detail.credentialKey || '-' }}</el-descriptions-item>
          <el-descriptions-item label="超时/次数">{{ detail.timeoutMs }} ms / {{ detail.maxAttempts }} 次</el-descriptions-item>
          <el-descriptions-item label="已尝试">{{ detail.attemptNo }} 次</el-descriptions-item>
          <el-descriptions-item label="最近状态码">{{ detail.lastStatusCode ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="最近耗时">{{ detail.durationMs ?? '-' }} ms</el-descriptions-item>
          <el-descriptions-item label="错误码">{{ detail.lastErrorCode || '-' }}</el-descriptions-item>
          <el-descriptions-item label="错误信息">{{ detail.lastErrorMsg || '-' }}</el-descriptions-item>
          <el-descriptions-item label="响应字节">{{ detail.responseBytes ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="响应截断">{{ detail.responseTruncated ? "是" : "否" }}</el-descriptions-item>
          <el-descriptions-item label="租约持有者">{{ detail.lockOwner || '-' }}</el-descriptions-item>
          <el-descriptions-item label="租约到期">{{ detail.lockUntil || '-' }}</el-descriptions-item>
          <el-descriptions-item label="下次重试">{{ detail.nextRetryTime || '-' }}</el-descriptions-item>
          <el-descriptions-item label="报文摘要">{{ detail.bodySha256 || '-' }}</el-descriptions-item>
        </el-descriptions>

        <div class="section-title">请求头</div>
        <pre class="json-block">{{ prettyJson(detail.requestHeaders) }}</pre>
        <div class="section-title">Query 参数</div>
        <pre class="json-block">{{ prettyJson(detail.queryParams) }}</pre>
        <div class="section-title">请求体（{{ detail.bodyContentType || "未记录" }}）</div>
        <pre class="json-block">{{ detail.requestBody || "(空)" }}</pre>

        <div class="section-title">尝试轨迹</div>
        <el-table :data="attemptList" size="small" border>
          <el-table-column label="#" align="center" prop="attemptNo" width="50" />
          <el-table-column label="开始" align="center" prop="startedTime" width="160" show-overflow-tooltip />
          <el-table-column label="结束" align="center" prop="finishedTime" width="160" show-overflow-tooltip />
          <el-table-column label="状态码" align="center" prop="statusCode" width="80" />
          <el-table-column label="结局" align="center" prop="outcome" width="120" show-overflow-tooltip />
          <el-table-column label="错误码" align="center" prop="errorCode" width="120" show-overflow-tooltip />
          <el-table-column label="耗时" align="center" width="80">
            <template #default="scope">{{ scope.row.durationMs ?? '-' }} ms</template>
          </el-table-column>
          <el-table-column label="执行实例" align="center" prop="workerId" width="110" show-overflow-tooltip />
        </el-table>
      </div>
    </el-drawer>

    <!-- 手工投递（运维补发） -->
    <el-dialog title="手工投递外呼" v-model="submitOpen" width="620px" append-to-body>
      <el-alert type="warning" :closable="false" class="mb8"
        title="投递后由服务端向该地址发起请求，请确认目标在允许清单内；请求体与头部会原样落库，严禁填写明文凭据。" />
      <el-form ref="submitRef" :model="submitForm" :rules="submitRules" label-width="100px">
        <el-form-item label="目标 URL" prop="url">
          <el-input v-model="submitForm.url" placeholder="https://example.com/callback" />
        </el-form-item>
        <el-row>
          <el-col :span="12">
            <el-form-item label="请求方法" prop="method">
              <el-select v-model="submitForm.method" style="width: 100%">
                <el-option v-for="m in ['POST', 'PUT', 'PATCH', 'DELETE', 'GET']" :key="m" :label="m" :value="m" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="租户" prop="tenantId">
              <el-input v-model="submitForm.tenantId" placeholder="留空按默认租户" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="业务类型" prop="bizType">
              <el-input v-model="submitForm.bizType" placeholder="默认 MANUAL" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="业务单号" prop="bizTraceId">
              <el-input v-model="submitForm.bizTraceId" placeholder="留空取当前登录名" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="幂等键" prop="idempotencyKey">
          <el-input v-model="submitForm.idempotencyKey" placeholder="单据号+动作，窗口内重复投递返回原任务" />
        </el-form-item>
        <el-row>
          <el-col :span="12">
            <el-form-item label="超时(ms)" prop="timeoutMs">
              <el-input-number v-model="submitForm.timeoutMs" :min="200" :max="30000" :step="500"
                style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="最大次数" prop="maxAttempts">
              <el-input-number v-model="submitForm.maxAttempts" :min="1" :max="10" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="认证类型" prop="authType">
              <el-select v-model="submitForm.authType" clearable placeholder="NONE" style="width: 100%">
                <el-option v-for="a in ['NONE', 'BEARER', 'HMAC_SHA256']" :key="a" :label="a" :value="a" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="凭据引用" prop="credentialKey">
              <el-input v-model="submitForm.credentialKey" placeholder="凭据键名，非明文" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="请求头" prop="headersText">
          <el-input v-model="headersText" type="textarea" :rows="2" placeholder='{"X-Source":"bory"}' />
        </el-form-item>
        <el-form-item label="请求体" prop="bodyText">
          <el-input v-model="bodyText" type="textarea" :rows="4" placeholder='{"orderId":"SO20261224001"}' />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <BzButton variant="primary" :loading="submitting" @click="handleSubmit">确 定</BzButton>
          <BzButton @click="submitOpen = false">取 消</BzButton>
        </div>
      </template>
    </el-dialog>
      </el-tab-pane>

      <el-tab-pane v-if="hasAllowlistPermi" label="出网白名单" name="allowlist" lazy>
        <OutboundAllowlist />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts" name="OutboundTask">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import type { AjaxResult } from '@/types'
import OutboundAllowlist from './allowlist.vue'
import type {
  OutboundAttempt,
  OutboundExecuteResult,
  OutboundStats,
  OutboundSubmitForm,
  OutboundTask,
  OutboundTaskQueryParams
} from '@/types/api/dataproc/outbound/task'
import {
  cancelTask,
  executeTask,
  getStats,
  getTask,
  listAttempt,
  listTask,
  replayTask,
  submitTask
} from '@/api/dataproc/outbound/task'

const { proxy } = getCurrentInstance()

/** 白名单 Tab 入口权限：与 20261224_outbound_allowlist_export_menu.sql 的 system:outbound:allowlist 对齐 */
const hasAllowlistPermi = computed(() => !!proxy?.$auth?.hasPermi('system:outbound:allowlist'))

/** 白名单 Tab 懒挂载：只看台账的运维不必触发一次白名单查询 */
const activeTab = ref<string>("task")

/** 状态展示口径与后端 OutboundStatus 同名，新增状态必须同时补这张表 */
const STATUS_META: Record<string, { label: string, tag: 'success' | 'info' | 'warning' | 'danger' | 'primary', color: string }> = {
  PENDING: { label: "待执行", tag: "info", color: "#909399" },
  RUNNING: { label: "执行中", tag: "primary", color: "#409eff" },
  RETRY_WAIT: { label: "等待重试", tag: "warning", color: "#e6a23c" },
  SUCCESS: { label: "已成功", tag: "success", color: "#67c23a" },
  FAILED_PERMANENT: { label: "永久失败", tag: "danger", color: "#f56c6c" },
  DEAD_LETTER: { label: "死信", tag: "danger", color: "#c45656" },
  CANCELLED: { label: "已取消", tag: "info", color: "#909399" }
}
const statusOptions = Object.keys(STATUS_META).map(value => ({ value, label: STATUS_META[value].label }))
const statCards = [
  { key: "pending", label: "待执行", status: "PENDING", color: STATUS_META.PENDING.color },
  { key: "running", label: "执行中", status: "RUNNING", color: STATUS_META.RUNNING.color },
  { key: "retryWait", label: "等待重试", status: "RETRY_WAIT", color: STATUS_META.RETRY_WAIT.color },
  { key: "deadLetter", label: "死信", status: "DEAD_LETTER", color: STATUS_META.DEAD_LETTER.color },
  { key: "failedPermanent", label: "永久失败", status: "FAILED_PERMANENT", color: STATUS_META.FAILED_PERMANENT.color }
] as Array<{ key: keyof OutboundStats, label: string, status: string, color: string }>

const taskList = ref<OutboundTask[]>([])
const loading = ref<boolean>(true)
const showSearch = ref<boolean>(true)
const total = ref<number>(0)
const stats = ref<OutboundStats>({})

const detailOpen = ref<boolean>(false)
const detailLoading = ref<boolean>(false)
const detail = ref<OutboundTask>({})
const attemptList = ref<OutboundAttempt[]>([])

const submitOpen = ref<boolean>(false)
const submitting = ref<boolean>(false)
const headersText = ref<string>("")
const bodyText = ref<string>("")

const data = reactive({
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    status: undefined,
    tenantId: undefined,
    bizType: undefined,
    bizTraceId: undefined,
    targetHost: undefined
  } as OutboundTaskQueryParams,
  submitForm: {
    method: "POST",
    bizType: "MANUAL",
    timeoutMs: 10000,
    maxAttempts: 5
  } as OutboundSubmitForm,
  submitRules: {
    url: [
      { required: true, message: "目标 URL 不能为空", trigger: "blur" },
      { pattern: /^https?:\/\/.+/i, message: "仅支持 http/https 绝对地址", trigger: "blur" }
    ]
  }
})
const { queryParams, submitForm, submitRules } = toRefs(data)

function statusMeta(status?: string) {
  return STATUS_META[status || ""] || { label: status || "未知", tag: "info" as const, color: "#909399" }
}

function canExecute(row: OutboundTask) {
  return row.status === "PENDING" || row.status === "RETRY_WAIT"
}
function canReplay(row: OutboundTask) {
  return row.status === "FAILED_PERMANENT" || row.status === "DEAD_LETTER" || row.status === "CANCELLED"
}
function canCancel(row: OutboundTask) {
  return row.status === "PENDING" || row.status === "RETRY_WAIT"
}

function prettyJson(text?: string) {
  if (!text) return "(无)"
  try {
    return JSON.stringify(JSON.parse(text), null, 2)
  } catch {
    return text
  }
}

function getList() {
  loading.value = true
  listTask(queryParams.value).then(response => {
    taskList.value = response.rows
    total.value = response.total
    loading.value = false
  })
}

function loadStats() {
  getStats(queryParams.value.tenantId).then(response => {
    stats.value = response.data || {}
  })
}

function refreshAll() {
  getList()
  loadStats()
}

function handleQuery() {
  queryParams.value.pageNum = 1
  refreshAll()
}

function resetQuery() {
  proxy.resetForm("queryRef")
  handleQuery()
}

function handleStatCard(status: string) {
  queryParams.value.status = queryParams.value.status === status ? undefined : status
  handleQuery()
}

function handleDetail(row: OutboundTask) {
  detailOpen.value = true
  detailLoading.value = true
  detail.value = {}
  attemptList.value = []
  Promise.all([getTask(row.taskId as number | string), listAttempt(row.taskId as number | string)])
    .then(([taskRes, attemptRes]) => {
      detail.value = taskRes.data || {}
      attemptList.value = attemptRes.data || []
    })
    .finally(() => {
      detailLoading.value = false
    })
}

function handleExecute(row: OutboundTask) {
  proxy.$modal.confirm('立即执行会真实向 ' + row.targetHost + ' 发起请求，确认继续？').then(() => {
    return executeTask(row.taskId as number | string)
  }).then((response: AjaxResult<OutboundExecuteResult>) => {
    const r = response.data || {}
    proxy.$modal.msgSuccess("结局 " + (r.outcome || "-") + "，状态 " + (r.status || "-"))
    refreshAll()
    if (detailOpen.value && String(detail.value.taskId) === String(row.taskId)) {
      handleDetail(row)
    }
  }).catch(() => {})
}

function handleReplay(row: OutboundTask) {
  proxy.$modal.confirm('确认重推任务 "' + row.taskId + '" ？').then(() => {
    return replayTask(row.taskId as number | string)
  }).then(() => {
    proxy.$modal.msgSuccess("已重新入队")
    refreshAll()
  }).catch(() => {})
}

function handleCancel(row: OutboundTask) {
  proxy.$modal.confirm('确认取消任务 "' + row.taskId + '" ？取消后需人工重推。').then(() => {
    return cancelTask(row.taskId as number | string)
  }).then(() => {
    proxy.$modal.msgSuccess("已取消")
    refreshAll()
  }).catch(() => {})
}

function handleOpenSubmit() {
  submitForm.value = { method: "POST", bizType: "MANUAL", timeoutMs: 10000, maxAttempts: 5 }
  headersText.value = ""
  bodyText.value = ""
  submitOpen.value = true
}

function parseJsonOrUndefined(text: string, label: string) {
  if (!text || !text.trim()) return undefined
  try {
    return JSON.parse(text)
  } catch {
    proxy.$modal.msgError(label + " 不是合法 JSON")
    return null
  }
}

function handleSubmit() {
  proxy.$refs["submitRef"].validate((valid: boolean) => {
    if (!valid) return
    const headers = parseJsonOrUndefined(headersText.value, "请求头")
    if (headers === null) return
    const body = parseJsonOrUndefined(bodyText.value, "请求体")
    if (body === null) return
    submitting.value = true
    submitTask({ ...submitForm.value, headers: headers || undefined, body: body ?? undefined }).then(response => {
      const taskId = response.data?.taskId
      proxy.$modal.msgSuccess("已投递，任务号 " + (taskId || "-"))
      submitOpen.value = false
      refreshAll()
    }).finally(() => {
      submitting.value = false
    })
  })
}

onMounted(() => {
  refreshAll()
})
</script>

<style scoped>
.stat-card {
  cursor: pointer;
  text-align: center;
}

.stat-card.active :deep(.el-card__body) {
  outline: 1px solid var(--el-color-primary);
}

.stat-label {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}

.stat-value {
  font-size: 22px;
  font-weight: 600;
}

.section-title {
  margin: 16px 0 8px;
  font-weight: 600;
}

.json-block {
  margin: 0;
  padding: 8px 12px;
  max-height: 220px;
  overflow: auto;
  background: var(--el-fill-color-light);
  border-radius: 4px;
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-all;
}

.mono {
  font-family: Menlo, Consolas, monospace;
}
</style>
