<template>
  <div>
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px">
      <el-form-item label="租户" prop="tenantId">
        <el-select v-model="queryParams.tenantId" placeholder="全部租户" clearable filterable style="width: 180px">
          <el-option v-for="t in tenants" :key="t" :label="t" :value="t" />
        </el-select>
      </el-form-item>
      <el-form-item label="域名模式" prop="hostPattern">
        <el-input v-model="queryParams.hostPattern" placeholder="按包含匹配，* 视为普通字符" clearable
          style="width: 200px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="全部状态" clearable style="width: 140px">
          <el-option label="启用" value="0" />
          <el-option label="停用" value="1" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAdd"
          v-hasPermi="['system:outbound:allowlist']">新增域名</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete()"
          v-hasPermi="['system:outbound:allowlist']">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="warning" plain icon="Refresh" @click="handleRefreshCache"
          v-hasPermi="['system:outbound:allowlist']">刷新判定缓存</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="warning" plain icon="Download" @click="handleExport"
          v-hasPermi="['system:outbound:export']">导出</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button icon="Refresh" @click="getList">刷新列表</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-alert type="info" :closable="false" class="mb8"
      title="判定口径：某租户存在启用中的行时以本表为准；一条启用行都没有才回退 application.yml 的静态兜底；两边都空一律拒绝外呼。增删改即刻失效缓存，无需重启发版。" />

    <el-table v-loading="loading" :data="rows" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="50" align="center" />
      <el-table-column label="记录号" align="center" prop="allowlistId" width="170" show-overflow-tooltip />
      <el-table-column label="租户" align="center" prop="tenantId" width="140" show-overflow-tooltip />
      <el-table-column label="域名模式" align="center" min-width="220" show-overflow-tooltip>
        <template #default="scope">
          <el-tag v-if="isWildcard(scope.row.hostPattern)" type="warning" size="small">泛域</el-tag>
          <span class="mono">{{ scope.row.hostPattern }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" align="center" width="110">
        <template #default="scope">
          <el-tag :type="scope.row.status === '0' ? 'success' : 'info'">{{ scope.row.status === '0' ? "启用" : "停用"
          }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="登记理由" align="center" prop="remark" min-width="160" show-overflow-tooltip>
        <template #default="scope">{{ scope.row.remark || '-' }}</template>
      </el-table-column>
      <el-table-column label="创建人" align="center" prop="createBy" width="110" show-overflow-tooltip />
      <el-table-column label="创建时间" align="center" prop="gmtCreate" width="160" show-overflow-tooltip />
      <el-table-column label="更新人" align="center" prop="updateBy" width="110" show-overflow-tooltip>
        <template #default="scope">{{ scope.row.updateBy || '-' }}</template>
      </el-table-column>
      <el-table-column label="操作" align="center" width="200" fixed="right" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="Edit" @click="handleEdit(scope.row)"
            v-hasPermi="['system:outbound:allowlist']">编辑</el-button>
          <el-button link :type="scope.row.status === '0' ? 'warning' : 'success'"
            @click="handleToggle(scope.row)" v-hasPermi="['system:outbound:allowlist']">
            {{ scope.row.status === '0' ? "停用" : "启用" }}
          </el-button>
          <el-button link type="danger" icon="Delete" @click="handleDelete(scope.row)"
            v-hasPermi="['system:outbound:allowlist']">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum"
      v-model:limit="queryParams.pageSize" @pagination="getList" />

    <el-dialog :title="dialogTitle" v-model="dialogOpen" width="600px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="租户" prop="tenantId">
          <el-input v-model="form.tenantId" :disabled="isEdit"
            :placeholder="isEdit ? '租户不可变更，请新增记录并停用原记录' : '与外呼任务的租户标识一致'" />
        </el-form-item>
        <el-form-item label="域名模式" prop="hostPattern">
          <el-input v-model="form.hostPattern" placeholder="api.example.com 或 *.partner.com" />
          <div class="hint">只写主机名：不含协议、端口、路径；落库统一转小写。泛域只能写成 <span class="mono">*.example.com</span>
            这一种前缀形式。</div>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio value="0">启用</el-radio>
            <el-radio value="1">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="登记理由" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="2"
            placeholder="放开出网目标是安全动作，请写明对接方与工单号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <BzButton variant="primary" :loading="saving" @click="submitForm">确 定</BzButton>
          <BzButton @click="dialogOpen = false">取 消</BzButton>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts" name="OutboundAllowlist">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import type { AjaxResult } from '@/types'
import type { OutboundAllowlist, OutboundAllowlistQueryParams } from '@/types/api/dataproc/outbound/allowlist'
import {
  addAllowlist,
  listAllowlist,
  listAllowlistTenants,
  refreshAllowlistCache,
  removeAllowlist,
  updateAllowlist
} from '@/api/dataproc/outbound/allowlist'

const { proxy } = getCurrentInstance()

const rows = ref<OutboundAllowlist[]>([])
const tenants = ref<string[]>([])
const loading = ref<boolean>(true)
const showSearch = ref<boolean>(true)
const total = ref<number>(0)
const selected = ref<OutboundAllowlist[]>([])
const multiple = computed<boolean>(() => selected.value.length === 0)

const dialogOpen = ref<boolean>(false)
const dialogTitle = ref<string>("")
const isEdit = ref<boolean>(false)
const saving = ref<boolean>(false)

const data = reactive({
  queryParams: { pageNum: 1, pageSize: 10, tenantId: undefined, hostPattern: undefined, status: undefined } as OutboundAllowlistQueryParams,
  form: {} as OutboundAllowlist,
  rules: {
    tenantId: [
      { required: true, message: "租户不能为空", trigger: "blur" },
      { max: 64, message: "租户长度不能超过 64 个字符", trigger: "blur" }
    ],
    hostPattern: [
      { required: true, message: "域名模式不能为空", trigger: "blur" },
      { validator: validatePattern, trigger: "blur" }
    ]
  }
})
const { queryParams, form, rules } = toRefs(data)

function isWildcard(pattern?: string) {
  return !!pattern && pattern.startsWith("*.")
}

/** 前端先挡一道，判据与后端 requirePattern 同形，免得提交后才拿到中文报错 */
function validatePattern(_rule: unknown, value: string, callback: (e?: Error) => void) {
  const text = (value || "").trim()
  if (!text) return callback()
  if (text.length > 253) return callback(new Error("域名模式过长（上限 253 字符）"))
  if (/[/?#@]/.test(text) || text.includes("://")) return callback(new Error("域名模式不含协议、端口、路径与用户信息，只写主机名"))
  if (text.includes(":")) return callback(new Error("域名模式不含协议、端口、路径与用户信息，只写主机名"))
  if (text.includes("*") && !text.startsWith("*.")) return callback(new Error("通配只允许写成前缀 *.example.com 的形式"))
  return callback()
}

function getList() {
  loading.value = true
  listAllowlist(queryParams.value).then(response => {
    rows.value = response.rows
    total.value = response.total
  }).finally(() => {
    loading.value = false
  })
}

function loadTenants() {
  listAllowlistTenants().then(response => {
    tenants.value = response.data || []
  })
}

function handleQuery() {
  queryParams.value.pageNum = 1
  getList()
}

function resetQuery() {
  proxy.resetForm("queryRef")
  handleQuery()
}

function handleSelectionChange(list: OutboundAllowlist[]) {
  selected.value = list
}

function handleAdd() {
  form.value = { status: "0" }
  isEdit.value = false
  dialogTitle.value = "新增出网域名"
  dialogOpen.value = true
}

function handleEdit(row: OutboundAllowlist) {
  form.value = { ...row }
  isEdit.value = true
  dialogTitle.value = "编辑出网域名"
  dialogOpen.value = true
}

/** 启停是收紧目标的主路径：删除会让位唯一键，登记痕迹只剩操作日志 */
function handleToggle(row: OutboundAllowlist) {
  const next = row.status === "0" ? "1" : "0"
  const action = next === "1" ? "停用" : "启用"
  proxy.$modal.confirm(action + ' "' + row.tenantId + ' / ' + row.hostPattern + '" ？停用后该租户下一条外呼立即被拒。').then(() => {
    return updateAllowlist({ allowlistId: row.allowlistId, tenantId: row.tenantId, hostPattern: row.hostPattern, status: next })
  }).then(() => {
    proxy.$modal.msgSuccess("已" + action)
    getList()
  }).catch(() => {})
}

function submitForm() {
  proxy.$refs["formRef"].validate((valid: boolean) => {
    if (!valid) return
    saving.value = true
    const done = (msg: string) => {
      proxy.$modal.msgSuccess(msg)
      dialogOpen.value = false
      getList()
      loadTenants()
    }
    if (isEdit.value) {
      updateAllowlist(form.value).then(() => done("已保存")).finally(() => { saving.value = false })
    } else {
      addAllowlist(form.value).then(response => {
        // 后端会归一化（转小写、去空白），用返回值提示才和判定真正会用的写法一致
        const saved = response.data?.hostPattern
        done(saved && saved !== form.value.hostPattern ? "已新增，落库为 " + saved : "已新增")
      }).finally(() => { saving.value = false })
    }
  })
}

function handleDelete(row?: OutboundAllowlist) {
  const ids = row ? [row.allowlistId as number | string] : selected.value.map((r: OutboundAllowlist) => r.allowlistId as number | string)
  if (ids.length === 0) return
  proxy.$modal.confirm('删除是物理删除，该模式立即让位唯一键，登记痕迹只剩操作日志。暂时收紧请改用「停用」。确认删除 ' + ids.length + ' 条记录？').then(() => {
    return removeAllowlist(ids)
  }).then(() => {
    proxy.$modal.msgSuccess("已删除")
    getList()
    loadTenants()
  }).catch(() => {})
}

function handleRefreshCache() {
  proxy.$modal.confirm("刷新判定侧缓存？集群内各节点下一次判定将重新读库。").then(() => {
    return refreshAllowlistCache()
  }).then((response: AjaxResult<{ evicted: number }>) => {
    proxy.$modal.msgSuccess("已失效 " + (response.data?.evicted ?? 0) + " 个租户的缓存")
    getList()
  }).catch(() => {})
}

function handleExport() {
  proxy.download("outbound/task/allowlist/export", {
    tenantId: queryParams.value.tenantId,
    hostPattern: queryParams.value.hostPattern,
    status: queryParams.value.status
  }, `outbound_allowlist_${Date.now()}.xlsx`)
}

onMounted(() => {
  getList()
  loadTenants()
})
</script>

<style scoped>
.mono {
  font-family: Menlo, Consolas, monospace;
}

.hint {
  font-size: 12px;
  line-height: 1.5;
  color: var(--el-text-color-secondary);
}
</style>
