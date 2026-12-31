<script setup lang="ts" name="MesEsopRule">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * FE-02 ESOP 自动匹配规则配置（列表 + 条件构建器 + 优先级 + 静态预检 + 行链版本）
 *
 * 纪律映射：
 * - Y01 优先级仅同 SOP 同版本归并排序——列头气泡说明，不出现"跨 SOP 淘汰"表述；
 * - Y02 冲突=同一 SOP 不同版本同时命中——预检面板分类按重判口径展示；
 * - Y08 规则必须指向具体 SOP；Y10 行链不可变（编辑=revise 追加新行，历史只读）；
 * - Y11 生效区间左闭右开；Y12 静态预检 ≠ 运行时判定，首期 OBSERVE 不阻断（仅阻断级阻止发布）。
 * 路由由后端 sys_menu 下发（component: mes/esop/rule/index），前端不注册路由。
 */
import {
  checkRule,
  disableRule,
  listRule,
  listSopOptions,
  publishRule,
  type EsopRule,
  type EsopRuleCheckResult,
  type EsopRuleQuery,
  type SopOption,
} from '@/api/mes/esop/rule'
import RuleFormDialog from './RuleFormDialog.vue'
import VersionDrawer from './VersionDrawer.vue'

const { proxy } = getCurrentInstance() as any
const { mes_esop_rule_status } = useDict('mes_esop_rule_status')

const loading = ref(false)
const showSearch = ref(true)
const list = ref<EsopRule[]>([])
const total = ref(0)

const query = reactive<EsopRuleQuery>({
  pageNum: 1,
  pageSize: 10,
  applicabilityCode: undefined,
  ruleName: undefined,
  ruleStatus: undefined,
  sopId: undefined,
  operationName: undefined,
  equipmentCode: undefined,
  moldTypeCode: undefined,
})

function getList() {
  loading.value = true
  listRule({ ...query })
    .then((res) => {
      list.value = res.rows || []
      total.value = res.total || 0
    })
    .finally(() => (loading.value = false))
}

function handleQuery() {
  query.pageNum = 1
  getList()
}

function resetQuery() {
  proxy?.resetForm('queryRef')
  handleQuery()
}

// ===== 条件摘要（列表行内紧凑展示；EXACT 显式标注，ANY 显示"不限"） =====
function condText(mode: string | undefined, value: unknown): string {
  if (mode === 'EXACT') return String(value ?? '-')
  return '不限'
}

function summary(row: EsopRule): string {
  const parts = [
    `产品:${condText(row.productMatchMode, row.productId)}`,
    `工序:${row.operationMatchMode === 'EXACT' ? [row.operationSeq, row.operationName].filter((x) => x !== undefined && x !== '').join(' ') || '-' : '不限'}`,
    `设备:${condText(row.equipmentMatchMode, row.equipmentCode)}`,
    `模具类型:${condText(row.moldTypeMatchMode, row.moldTypeCode)}`,
    `工位:${condText(row.workstationMatchMode, row.workstationSiteId)}`,
    '路线:不限(一期)',
  ]
  return parts.join(' · ')
}

function rangeText(row: EsopRule): string {
  // Y11 左闭右开：区间语义直接标注在列表
  return `[${row.effectiveTime || '-'}, ${row.expireTime || '∞'})`
}

function versionPolicy(row: EsopRule): string {
  return row.sopVersionId ? `绑死版本 ${row.sopVersionId}` : '跟随当前有效版本'
}

// ===== 编辑弹窗（create / revise / copy / view） =====
const formVisible = ref(false)
const formMode = ref<'create' | 'revise' | 'copy' | 'view'>('create')
const formBase = ref<EsopRule | null>(null)

function openForm(mode: 'create' | 'revise' | 'copy' | 'view', row?: EsopRule) {
  formMode.value = mode
  formBase.value = row ? { ...row } : null
  formVisible.value = true
}

// ===== 行链版本抽屉 =====
const versionVisible = ref(false)
const versionCode = ref<string>()

function openVersions(row: EsopRule) {
  versionCode.value = row.applicabilityCode
  versionVisible.value = true
}

// ===== 静态预检面板（FE-02-04；Y12：预检 ≠ 运行时判定，OBSERVE 不阻断） =====
const checkVisible = ref(false)
const checking = ref(false)
const checkTarget = ref<EsopRule | null>(null)
const checkResult = ref<EsopRuleCheckResult | null>(null)

function handleCheck(row: EsopRule) {
  checkTarget.value = row
  checkResult.value = null
  checkVisible.value = true
  checking.value = true
  checkRule(String(row.id))
    .then((res) => {
      checkResult.value = res.data || {}
    })
    .finally(() => (checking.value = false))
}

async function doPublish(row: EsopRule) {
  await proxy?.$modal.confirm(
    `确认发布规则 ${row.applicabilityCode}#v${row.versionSeq}？发布后行不可再改条件字段（调整须修订追加新行）。`,
  )
  await publishRule(String(row.id))
  proxy?.$modal.msgSuccess('发布成功')
  getList()
}

async function doDisable(row: EsopRule) {
  await proxy?.$modal.confirm(
    `确认停用 ${row.applicabilityCode}#v${row.versionSeq}？将关闭生效区间；历史匹配结果不回溯（历史只读）。`,
  )
  await disableRule(String(row.id))
  proxy?.$modal.msgSuccess('已停用')
  getList()
}

// SOP 名称映射（列表 sopId 展示；懒加载首页选项，映射不到时回落显示 ID）
const sopMap = ref<Record<string, string>>({})
function loadSopMap() {
  listSopOptions({ pageSize: 200 }).then((res) => {
    const map: Record<string, string> = {}
    ;(res.rows || []).forEach((s: SopOption) => {
      if (s.id) map[s.id] = [s.sopCode, s.sopName].filter(Boolean).join(' - ')
    })
    sopMap.value = map
  })
}
function sopLabel(id?: string): string {
  if (!id) return '-'
  return sopMap.value[id] || id
}

getList()
loadSopMap()
</script>

<template>
  <div class="app-container">
    <el-form ref="queryRef" v-show="showSearch" :model="query" inline>
      <el-form-item label="规则编号" prop="applicabilityCode">
        <el-input v-model="query.applicabilityCode" placeholder="编号关键字" clearable style="width: 150px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="规则名称" prop="ruleName">
        <el-input v-model="query.ruleName" placeholder="名称关键字" clearable style="width: 150px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="状态" prop="ruleStatus">
        <el-select v-model="query.ruleStatus" placeholder="全部" clearable style="width: 120px">
          <el-option v-for="d in mes_esop_rule_status" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="工序名称" prop="operationName">
        <el-input v-model="query.operationName" placeholder="文本锚点" clearable style="width: 130px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="设备编码" prop="equipmentCode">
        <el-input v-model="query.equipmentCode" placeholder="设备编码" clearable style="width: 130px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="模具类型" prop="moldTypeCode">
        <el-input v-model="query.moldTypeCode" placeholder="模具类型编码" clearable style="width: 130px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button v-hasPermi="['mes:esop:rule:add']" type="primary" plain icon="Plus" @click="openForm('create')">新建规则</el-button>
      </el-col>
      <right-toolbar v-model:show-search="showSearch" @query-table="getList" />
    </el-row>

    <el-table v-loading="loading" :data="list" border>
      <el-table-column label="规则编号" prop="applicabilityCode" width="140" show-overflow-tooltip />
      <el-table-column label="规则名称" prop="ruleName" min-width="140" show-overflow-tooltip />
      <el-table-column label="指向 SOP" min-width="160" show-overflow-tooltip>
        <template #default="scope">{{ sopLabel(scope.row.sopId) }}</template>
      </el-table-column>
      <el-table-column label="版本策略" width="150" show-overflow-tooltip>
        <template #default="scope">{{ versionPolicy(scope.row) }}</template>
      </el-table-column>
      <el-table-column label="条件摘要" min-width="260" show-overflow-tooltip>
        <template #default="scope">{{ summary(scope.row) }}</template>
      </el-table-column>
      <el-table-column width="110" align="center">
        <template #header>
          优先级
          <el-tooltip
            placement="top"
            content="仅用于同一 SOP 同一版本被多规则命中时的归并排序与展示顺序（Y01/M09）；不同 SOP 之间不互相排除、不淘汰。"
          >
            <el-icon><question-filled /></el-icon>
          </el-tooltip>
        </template>
        <template #default="scope">{{ scope.row.priority ?? '-' }}</template>
      </el-table-column>
      <el-table-column label="规则版本" width="80" align="center">
        <template #default="scope">#v{{ scope.row.versionSeq }}</template>
      </el-table-column>
      <el-table-column label="生效区间（左闭右开）" width="250">
        <template #default="scope">{{ rangeText(scope.row) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="scope">
          <dict-tag :options="mes_esop_rule_status" :value="scope.row.ruleStatus" />
        </template>
      </el-table-column>
      <el-table-column label="更新" width="150" show-overflow-tooltip>
        <template #default="scope">{{ scope.row.updateBy || scope.row.createBy }}<br />{{ scope.row.gmtModified || '' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="300" align="center" fixed="right">
        <template #default="scope">
          <el-button v-hasPermi="['mes:esop:rule:query']" link type="primary" @click="openForm('view', scope.row)">查看</el-button>
          <!-- 操作矩阵（§2.2）：编辑仅 DRAFT；ACTIVE 走修订=追加新行；INACTIVE 只能复制 -->
          <el-button
            v-if="scope.row.ruleStatus === 'DRAFT'"
            v-hasPermi="['mes:esop:rule:edit']"
            link
            type="primary"
            @click="openForm('revise', scope.row)"
          >编辑草稿</el-button>
          <el-button
            v-if="scope.row.ruleStatus === 'ACTIVE' || scope.row.ruleStatus === 'STALE'"
            v-hasPermi="['mes:esop:rule:edit']"
            link
            type="warning"
            @click="openForm('revise', scope.row)"
          >修订(新行)</el-button>
          <el-button v-hasPermi="['mes:esop:rule:add']" link type="primary" @click="openForm('copy', scope.row)">复制</el-button>
          <el-button v-hasPermi="['mes:esop:rule:check']" link type="primary" @click="handleCheck(scope.row)">冲突预检</el-button>
          <el-button v-hasPermi="['mes:esop:rule:version']" link type="primary" @click="openVersions(scope.row)">版本</el-button>
          <el-button
            v-if="scope.row.ruleStatus === 'DRAFT'"
            v-hasPermi="['mes:esop:rule:publish']"
            link
            type="success"
            @click="doPublish(scope.row)"
          >发布</el-button>
          <el-button
            v-if="scope.row.ruleStatus === 'ACTIVE'"
            v-hasPermi="['mes:esop:rule:disable']"
            link
            type="danger"
            @click="doDisable(scope.row)"
          >停用</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination
      v-show="total > 0"
      v-model:page="query.pageNum"
      v-model:limit="query.pageSize"
      :total="total"
      @pagination="getList"
    />

    <!-- 条件构建器 / 详情 -->
    <RuleFormDialog v-model="formVisible" :mode="formMode" :base-rule="formBase" @success="getList" />

    <!-- 行链版本抽屉 -->
    <VersionDrawer v-model="versionVisible" :applicability-code="versionCode" />

    <!-- FE-02-04 静态预检面板 -->
    <el-dialog v-model="checkVisible" title="规则静态预检" width="720px" append-to-body>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="静态预检 ≠ 运行时判定（Y12）：本页结论不能证明运行时不冲突；运行时结果取决于当时的生产上下文。首期冲突 OBSERVE——只提示追踪，不阻断生产。"
        style="margin-bottom: 12px"
      />
      <div v-loading="checking">
        <template v-if="checkResult">
          <el-descriptions :column="1" border size="small" style="margin-bottom: 12px">
            <el-descriptions-item label="预检结论">
              <el-tag v-if="checkResult.pass" type="success">通过（无阻断项）</el-tag>
              <el-tag v-else type="danger">存在阻断项，发布将被拒绝</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="被检规则">
              {{ checkTarget?.applicabilityCode }}#v{{ checkTarget?.versionSeq }}
            </el-descriptions-item>
          </el-descriptions>
          <div v-if="checkResult.errors?.length" style="margin-bottom: 12px">
            <div style="font-weight: 600; margin-bottom: 6px">阻断项（errors）</div>
            <el-alert
              v-for="(e, i) in checkResult.errors"
              :key="'e' + i"
              type="error"
              :closable="false"
              :title="e"
              style="margin-bottom: 4px"
            />
          </div>
          <div v-if="checkResult.warnings?.length">
            <div style="font-weight: 600; margin-bottom: 6px">观察项（warnings，OBSERVE 不阻断）</div>
            <el-alert
              v-for="(w, i) in checkResult.warnings"
              :key="'w' + i"
              type="warning"
              :closable="false"
              :title="w"
              style="margin-bottom: 4px"
            />
          </div>
          <el-empty v-if="!checkResult.errors?.length && !checkResult.warnings?.length" description="无预检问题" :image-size="60" />
        </template>
      </div>
      <template #footer>
        <div style="text-align: left; font-size: 12px; color: #909399; margin-bottom: 8px">
          建议处理四步：查范围 → 查优先级（仅同 SOP 同版本归并语境） → 确认是否应同时执行 → 修正后重检。冲突分类口径（Y02 重判）：
          条件相同指向<b>不同</b> SOP = 集合匹配正常场景；同一 SOP <b>不同版本</b>同时命中才是版本冲突；同 code 区间重叠为阻断项。
        </div>
        <BzButton @click="checkVisible = false">关闭</BzButton>
        <BzButton v-if="checkTarget" variant="primary" @click="handleCheck(checkTarget!)">重新检查</BzButton>
      </template>
    </el-dialog>
  </div>
</template>
