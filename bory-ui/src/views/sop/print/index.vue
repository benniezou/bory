<script setup lang="ts" name="SopPrint">
/**
 * SOP 受控打印（FE-01 交付：受控打印台账）——菜单 component: sop/print/index，唯一权限串 sop:print:issue。
 *
 * 制度口径（PM-68B §八 / §3.1.14）：
 * - 仅当前生效（EFFECTIVE）版本可发放（后端强校验）；
 * - 领用即带水印（批次/份号/领用人/时间）；逐份台账 uk(print_no, copy_no)；
 * - 回收/挂失仅允许 ISSUED 行，追加留痕不改内容列（回收状态三态 ISSUED/RECOVERED/LOST）；
 * - 打印动作本体走打印链路（printJobId 引用），本页只做台账登记与闭环。
 */
import type { SopPrintIssue, SopStandardRow } from '@/api/sop/types'
import { listStandard } from '@/api/sop/standard'
import { issuePrint, listPrintIssues, recoverPrint } from '@/api/sop/print'
import { listUserOptions } from '@/api/system/access/user'

const { proxy } = getCurrentInstance() as any
const { sop_print_status } = useDict('sop_print_status')

const loading = ref(false)
const rows = ref<SopPrintIssue[]>([])
const total = ref(0)
const query = reactive<Record<string, any>>({ pageNum: 1, pageSize: 10, printNo: '', copyNo: '', recoverStatus: '', issuedTo: undefined })

/** 版本ID → SOP 展示名映射（列表接口取生效版本；跨域摘要接口未提供，见缺口报告） */
const versionMap = ref<Record<string, string>>({})
function loadVersionRefs() {
  listStandard({ pageNum: 1, pageSize: 200, status: 'ACTIVE' }).then((res) => {
    const map: Record<string, string> = {}
    ;(res.rows || []).forEach((r: SopStandardRow) => {
      if (r.currentEffectiveVersionId) map[r.currentEffectiveVersionId] = `${r.sopCode} ${r.currentVersionNo || ''}`.trim()
    })
    versionMap.value = map
  })
}
loadVersionRefs()

const userOptions = ref<Array<Record<string, any>>>([])
listUserOptions({ pageNum: 1, pageSize: 300 }).then((res) => (userOptions.value = (res as any).rows || []))
function userName(id?: string) {
  if (!id) return '-'
  const hit = userOptions.value.find((u: Record<string, any>) => String(u.userId) === String(id))
  return hit ? hit.cnName || hit.userName : id
}

function load() {
  loading.value = true
  listPrintIssues({ ...query, printNo: query.printNo || undefined, copyNo: query.copyNo || undefined, recoverStatus: query.recoverStatus || undefined, issuedTo: query.issuedTo || undefined })
    .then((res) => {
      rows.value = res.rows || []
      total.value = res.total || 0
    })
    .finally(() => (loading.value = false))
}
load()

function resetQuery() {
  proxy?.resetForm('queryRef')
  query.pageNum = 1
  load()
}

// ===== 发放 =====
const issueVisible = ref(false)
const issueSubmitting = ref(false)
const issueRef = ref()
const effectiveVersions = computed(() =>
  Object.entries(versionMap.value).map(([value, label]) => ({ value, label })),
)
const issueForm = reactive({ versionId: '', copyNo: '', issuedTo: undefined as string | undefined, watermarkText: '', printJobId: '' })
const issueRules = {
  versionId: [{ required: true, message: '仅当前生效版本可发放', trigger: 'change' }],
  copyNo: [{ required: true, message: '份号必填（逐份台账）', trigger: 'blur' }],
  issuedTo: [{ required: true, message: '领用人必填（责任到人）', trigger: 'change' }],
}
function openIssue() {
  Object.assign(issueForm, { versionId: '', copyNo: '', issuedTo: undefined, watermarkText: '', printJobId: '' })
  issueVisible.value = true
  nextTick(() => issueRef.value?.clearValidate())
}
async function submitIssue() {
  const valid = await issueRef.value.validate().then(() => true).catch(() => false)
  if (!valid) return
  issueSubmitting.value = true
  try {
    await issuePrint({
      versionId: issueForm.versionId,
      copyNo: issueForm.copyNo,
      issuedTo: issueForm.issuedTo!,
      watermarkText: issueForm.watermarkText || undefined,
      printJobId: issueForm.printJobId || undefined,
    })
    proxy?.$modal.msgSuccess('已发放（领用即带水印）')
    issueVisible.value = false
    load()
  } finally {
    issueSubmitting.value = false
  }
}

// ===== 回收 / 挂失 =====
function handleRecover(row: SopPrintIssue, lost: boolean) {
  const doIt = async (reason?: string) => {
    await recoverPrint(row.id!, { markLost: lost, reason: reason || undefined })
    proxy?.$modal.msgSuccess(lost ? '已挂失（LOST 留痕）' : '已回收（RECOVERED 留痕）')
    load()
  }
  if (lost) {
    proxy?.$modal
      .prompt(`挂失打印份 ${row.printNo}-${row.copyNo}？原因必填`)
      .then((res: any) => doIt(res.value))
      .catch(() => {})
  } else {
    proxy?.$modal
      .confirm(`确认回收打印份 ${row.printNo}-${row.copyNo}？（仅领用中 ISSUED 的份可回收）`)
      .then(() => doIt())
      .catch(() => {})
  }
}
</script>

<template>
  <div class="app-container">
    <el-form ref="queryRef" :model="query" inline>
      <el-form-item label="打印批次" prop="printNo">
        <el-input v-model="query.printNo" placeholder="print_no" clearable style="width: 150px" @keyup.enter="load" />
      </el-form-item>
      <el-form-item label="份号" prop="copyNo">
        <el-input v-model="query.copyNo" placeholder="copy_no" clearable style="width: 120px" @keyup.enter="load" />
      </el-form-item>
      <el-form-item label="领用人" prop="issuedTo">
        <el-select v-model="query.issuedTo" clearable filterable placeholder="全部" style="width: 160px">
          <el-option v-for="u in userOptions" :key="String(u.userId)" :label="u.cnName || u.userName" :value="String(u.userId)" />
        </el-select>
      </el-form-item>
      <el-form-item label="回收状态" prop="recoverStatus">
        <el-select v-model="query.recoverStatus" clearable placeholder="全部" style="width: 120px">
          <el-option v-for="d in sop_print_status" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="load">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row class="mb8">
      <el-col :span="1.5">
        <el-button v-hasPermi="['sop:print:issue']" type="primary" plain icon="Plus" @click="openIssue">发放打印份</el-button>
      </el-col>
      <el-col :span="20">
        <span class="tip">受控口径：仅生效版本可发放；逐份台账、领用即带水印；回收/挂失追加留痕，不改内容列。</span>
      </el-col>
    </el-row>

    <el-table v-loading="loading" :data="rows" border>
      <el-table-column label="打印批次" prop="printNo" width="170" show-overflow-tooltip />
      <el-table-column label="份号" prop="copyNo" width="90" align="center" />
      <el-table-column label="SOP 版本" min-width="160" show-overflow-tooltip>
        <template #default="scope">{{ versionMap[scope.row.sopVersionId || ''] || scope.row.sopVersionId }}</template>
      </el-table-column>
      <el-table-column label="水印文本" prop="watermarkText" min-width="150" show-overflow-tooltip>
        <template #default="scope">{{ scope.row.watermarkText || '-' }}</template>
      </el-table-column>
      <el-table-column label="领用人" width="110" align="center">
        <template #default="scope">{{ userName(scope.row.issuedTo) }}</template>
      </el-table-column>
      <el-table-column label="发放人" width="110" align="center">
        <template #default="scope">{{ userName(scope.row.issuedBy) }}</template>
      </el-table-column>
      <el-table-column label="发放时间" prop="issuedAt" width="160" align="center" />
      <el-table-column label="回收状态" width="90" align="center">
        <template #default="scope"><dict-tag :options="sop_print_status" :value="scope.row.recoverStatus" /></template>
      </el-table-column>
      <el-table-column label="回收/挂失" width="160" align="center">
        <template #default="scope">
          <template v-if="scope.row.recoveredAt">
            <div class="cell-line">{{ userName(scope.row.recoveredBy) }}</div>
            <div class="cell-line">{{ scope.row.recoveredAt }}</div>
          </template>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" align="center" fixed="right">
        <template #default="scope">
          <template v-if="scope.row.recoverStatus === 'ISSUED'">
            <el-button v-hasPermi="['sop:print:issue']" link type="primary" @click="handleRecover(scope.row, false)">回收</el-button>
            <el-button v-hasPermi="['sop:print:issue']" link type="danger" @click="handleRecover(scope.row, true)">挂失</el-button>
          </template>
          <span v-else class="tip">已闭环</span>
        </template>
      </el-table-column>
    </el-table>
    <pagination v-show="total > 0" v-model:page="query.pageNum" v-model:limit="query.pageSize" :total="total" @pagination="load" />

    <el-dialog v-model="issueVisible" title="发放受控打印份" width="540px" append-to-body>
      <el-form ref="issueRef" :model="issueForm" :rules="issueRules" label-width="100px">
        <el-form-item label="SOP 版本" prop="versionId">
          <el-select v-model="issueForm.versionId" filterable placeholder="仅当前生效版本" style="width: 100%">
            <el-option v-for="o in effectiveVersions" :key="o.value" :label="o.label" :value="o.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="份号" prop="copyNo">
          <el-input v-model="issueForm.copyNo" placeholder="如 001（uk 批次+份号逐份台账）" maxlength="32" />
        </el-form-item>
        <el-form-item label="领用人" prop="issuedTo">
          <el-select v-model="issueForm.issuedTo" filterable placeholder="责任到人" style="width: 100%">
            <el-option v-for="u in userOptions" :key="String(u.userId)" :label="u.cnName || u.userName" :value="String(u.userId)" />
          </el-select>
        </el-form-item>
        <el-form-item label="水印文本">
          <el-input v-model="issueForm.watermarkText" placeholder="留空由服务端按默认口径生成（批次/份号/领用人/时间）" maxlength="200" />
        </el-form-item>
        <el-form-item label="打印作业ID">
          <el-input v-model="issueForm.printJobId" placeholder="可选：引用打印链路作业（本体链路未通，见缺口）" maxlength="32" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="issueVisible = false">取消</el-button>
        <el-button type="primary" :loading="issueSubmitting" @click="submitIssue">发放</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.cell-line {
  font-size: 12px;
  line-height: 18px;
  white-space: nowrap;
}
</style>
