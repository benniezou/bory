<script setup lang="ts" name="EsopRuleFormDialog">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * ESOP 适用规则条件构建器（FE-02-02/03）
 *
 * - 行链不可变（Y10）：create=新建 DRAFT；revise=关旧行+追加新 DRAFT（PUT /{baseRuleId}，changeReason 必填）；
 *   ACTIVE 行没有原位编辑入口，本弹窗 revise 模式即"编辑=追加新行"的落地。
 * - 匹配方式仅 EXACT/ANY（Y05）：EXACT 值必填、ANY 值强制清空（后端 CHECK 成对，禁裸 NULL 通配）。
 * - 未知 ≠ 通配：提交时每个可控维度都显式携带 EXACT/ANY，前端不产生"未填=不限"的隐式语义。
 * - 路线两列恒 ANY 且置灰（Y04/M04）；产品系列/类别无一期载体（FE-G12）、指定模具二期（Y07）均置灰。
 * - 工序为文本锚点 seq+name（Y06，无工序主档）。
 * - 生效区间左闭右开 [effective, expire)（Y11）；expire 空=无预设结束。
 * - 优先级仅同 SOP 同版本归并排序（Y01/M09），页面文案不表达"跨 SOP 淘汰"。
 */
import {
  addRule,
  getSopOption,
  listSopOptions,
  listSopVersions,
  reviseRule,
  type EsopRule,
  type SopOption,
  type SopVersionOption,
} from '@/api/mes/esop/rule'
import type { MaterialOption } from '@/types/api/material/info'
import { listMaterialOptions } from '@/api/material/info'
import { querySelectableSites } from '@/api/site'
import type { SiteNode } from '@/types/api/site'

const props = defineProps<{
  modelValue: boolean
  /** create=新建 | revise=修订追加新行 | copy=复制生成新草稿 | view=只读查看 */
  mode: 'create' | 'revise' | 'copy' | 'view'
  /** revise/copy/view 的基准规则行（完整字段） */
  baseRule?: EsopRule | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', v: boolean): void
  (e: 'success'): void
}>()

const { proxy } = getCurrentInstance() as any
const { mes_esop_match_mode } = useDict('mes_esop_match_mode')

const visible = computed({
  get: () => props.modelValue,
  set: (v: boolean) => emit('update:modelValue', v),
})

const readonly = computed(() => props.mode === 'view')
const isRevise = computed(() => props.mode === 'revise')

const loading = ref(false)
const submitting = ref(false)
const formRef = ref()

/** 表单模型：与后端实体字段同名（camelCase） */
function emptyForm(): EsopRule {
  return {
    ruleName: undefined,
    sopId: undefined,
    sopVersionId: undefined,
    // 产品
    productMatchMode: 'ANY',
    productId: undefined,
    // 产品系列/类别：一期无载体，恒 ANY 置灰（FE-G12）
    productSeriesMatchMode: 'ANY',
    productSeriesId: undefined,
    productCategoryMatchMode: 'ANY',
    productCategoryId: undefined,
    // 工序（文本锚点 Y06）
    operationMatchMode: 'ANY',
    operationSeq: undefined,
    operationName: undefined,
    // BOM
    bomMatchMode: 'ANY',
    bomVersion: undefined,
    // 路线：一期恒 ANY 恒空（Y04）
    routingMatchMode: 'ANY',
    // 设备
    equipmentTypeMatchMode: 'ANY',
    equipmentTypeCode: undefined,
    equipmentMatchMode: 'ANY',
    equipmentCode: undefined,
    // 模具
    moldTypeMatchMode: 'ANY',
    moldTypeCode: undefined,
    moldMatchMode: 'ANY',
    moldId: undefined,
    // 工位
    workstationMatchMode: 'ANY',
    workstationSiteId: undefined,
    // 区间 + 优先级（Y01 文案：仅归并排序）
    effectiveTime: undefined,
    expireTime: undefined,
    priority: undefined,
    changeReason: undefined,
    remark: undefined,
  }
}

const form = reactive<EsopRule>(emptyForm())

// ===== 选择器数据源 =====
const sopOptions = ref<SopOption[]>([])
const sopLoading = ref(false)
const versionOptions = ref<SopVersionOption[]>([])
const versionLoading = ref(false)
const productOptions = ref<MaterialOption[]>([])
const siteOptions = ref<SiteNode[]>([])

function loadSops(keyword?: string) {
  sopLoading.value = true
  listSopOptions({ sopName: keyword || undefined })
    .then((res) => {
      sopOptions.value = res.rows || []
    })
    .finally(() => (sopLoading.value = false))
}

function loadProducts() {
  listMaterialOptions({}).then((res) => {
    productOptions.value = res.data || []
  })
}

function loadSites() {
  querySelectableSites({ usageCode: 'PRODUCTION' }).then((res) => {
    siteOptions.value = res.data || []
  })
}

/** 切换指向 SOP：清空版本绑定并加载版本（Q6：空=跟随当前有效版本） */
function onSopChange(sopId?: string) {
  form.sopVersionId = undefined
  versionOptions.value = []
  if (!sopId) return
  versionLoading.value = true
  listSopVersions(sopId)
    .then((res) => {
      versionOptions.value = res.data || []
    })
    .finally(() => (versionLoading.value = false))
}

function versionLabel(v: SopVersionOption): string {
  return [v.versionNo, v.versionStatus].filter(Boolean).join(' / ')
}

/** 绑定了非 EFFECTIVE 版本时给出预警（发布时服务端仍会校验，Y02 表"版本冲突"类） */
const boundVersionNotEffective = computed(() => {
  if (!form.sopVersionId) return false
  const hit = versionOptions.value.find((v: SopVersionOption) => v.id === form.sopVersionId)
  return !!hit && hit.versionStatus !== 'EFFECTIVE'
})

// ===== 条件维度显式化：ANY 时强制清值（未知≠通配；CHECK 成对） =====
function onModeChange(modeField: string, valueFields: string[]) {
  if (form[modeField as keyof EsopRule] !== 'EXACT') {
    valueFields.forEach((f) => {
      delete form[f as keyof EsopRule]
    })
  }
  formRef.value?.validateField?.(valueFields)
}

/** 受控维度清单（用于逐维度必填与预览；路线/系列/类别/指定模具为一期置灰项） */
const liveDims: Array<{ mode: string; values: string[]; label: string }> = [
  { mode: 'productMatchMode', values: ['productId'], label: '产品' },
  { mode: 'operationMatchMode', values: ['operationSeq', 'operationName'], label: '工序' },
  { mode: 'bomMatchMode', values: ['bomVersion'], label: 'BOM 版本' },
  { mode: 'equipmentTypeMatchMode', values: ['equipmentTypeCode'], label: '设备类型' },
  { mode: 'equipmentMatchMode', values: ['equipmentCode'], label: '指定设备' },
  { mode: 'moldTypeMatchMode', values: ['moldTypeCode'], label: '模具类型' },
  { mode: 'workstationMatchMode', values: ['workstationSiteId'], label: '工位' },
]

/** 条件预览串（§3.4 形态；路线段固定"不限（一期未启用）"） */
const conditionPreview = computed(() => {
  const parts: string[] = []
  const productName = productNameOf(form.productId)
  const push = (label: string, text: string) => parts.push(`${label}=${text}`)
  if (form.productMatchMode === 'EXACT' && form.productId) push('产品', productName)
  if (form.operationMatchMode === 'EXACT') {
    push('工序', [form.operationSeq, form.operationName].filter((x) => x !== undefined && x !== '').join(' '))
  }
  if (form.bomMatchMode === 'EXACT' && form.bomVersion) push('BOM', form.bomVersion)
  if (form.equipmentTypeMatchMode === 'EXACT' && form.equipmentTypeCode) push('设备类型', form.equipmentTypeCode)
  if (form.equipmentMatchMode === 'EXACT' && form.equipmentCode) push('设备', form.equipmentCode)
  if (form.moldTypeMatchMode === 'EXACT' && form.moldTypeCode) push('模具类型', form.moldTypeCode)
  if (form.workstationMatchMode === 'EXACT' && form.workstationSiteId) {
    const site = siteOptions.value.find((s: SiteNode) => s.id === form.workstationSiteId)
    push('工位', site?.siteName || String(form.workstationSiteId))
  }
  const exact = parts.length ? parts.join(' AND ') : '无精确限制（全维度显式 ANY）'
  return `${exact} AND 路线：不限（一期未启用）`
})

function productNameOf(id?: string): string {
  if (!id) return '-'
  const hit = productOptions.value.find((m: MaterialOption) => m.id === id)
  return hit ? hit.materialCode || hit.materialName || id : id
}

// ===== 校验 =====
const rules = computed(() => ({
  ruleName: [{ required: true, message: '规则名称不能为空', trigger: 'blur' }],
  sopId: [{ required: true, message: '规则必须指向具体 SOP（Y08）', trigger: 'change' }],
  effectiveTime: [{ required: true, message: '生效开始时间不能为空（左闭）', trigger: 'change' }],
  expireTime: [
    {
      validator: (_r: any, value: string, cb: (e?: Error) => void) => {
        if (value && form.effectiveTime && value <= form.effectiveTime) {
          cb(new Error('失效时间必须晚于生效时间（区间左闭右开）'))
          return
        }
        cb()
      },
      trigger: 'change',
    },
  ],
  changeReason: isRevise.value ? [{ required: true, message: '换版原因必填（M11）', trigger: 'blur' }] : [],
}))

/** 提交前逐维度一致性检查：EXACT 必须有值（ANY 的值已在 onModeChange 清空） */
function validateDims(): string | null {
  for (const dim of liveDims) {
    if (form[dim.mode as keyof EsopRule] === 'EXACT') {
      const hasValue = dim.values.some((f) => {
        const v = form[f as keyof EsopRule]
        return v !== undefined && v !== null && String(v) !== ''
      })
      if (!hasValue) return `维度「${dim.label}」选择了精确匹配，但未填写条件值`
    }
  }
  return null
}

// ===== 打开/关闭 =====
watch(
  () => props.modelValue,
  (open: boolean) => {
    if (!open) return
    Object.assign(form, emptyForm())
    loadProducts()
    loadSites()
    if (!sopOptions.value.length) loadSops()
    if (props.baseRule) fillFrom(props.baseRule)
    nextTick(() => formRef.value?.clearValidate())
  },
)

function fillFrom(row: EsopRule) {
  Object.assign(form, row)
  if (row.sopId) {
    onSopChange(row.sopId)
    if (!sopOptions.value.some((s: SopOption) => s.id === row.sopId)) {
      getSopOption(row.sopId).then((res) => {
        if (res.data) sopOptions.value = [res.data, ...sopOptions.value]
      })
    }
  }
  if (props.mode === 'copy') {
    // 复制生成新草稿：编号/行链/状态由服务端重新发号，不携带
    form.applicabilityCode = undefined
    form.versionSeq = undefined
    form.ruleStatus = undefined
    form.changeReason = `复制自 ${row.applicabilityCode || ''}#v${row.versionSeq ?? ''}`
  }
  if (props.mode === 'revise') {
    // revise 提交的是"变更集"，服务端以其为蓝本追加新行
    form.changeReason = undefined
  }
}

const titleMap: Record<string, string> = {
  create: '新建匹配规则',
  revise: '修订规则（追加新行，行链不可变）',
  copy: '复制为新草稿',
  view: '规则详情（只读）',
}
const title = computed(() => {
  const base = titleMap[props.mode] || '匹配规则'
  const code = props.baseRule?.applicabilityCode
  return code && props.mode !== 'create' ? `${base}（${code}）` : base
})

async function submit() {
  if (readonly.value) return
  const valid = await formRef.value
    .validate()
    .then(() => true)
    .catch(() => false)
  if (!valid) return
  const dimErr = validateDims()
  if (dimErr) {
    proxy?.$modal.msgWarning(dimErr)
    return
  }
  submitting.value = true
  try {
    const payload: EsopRule = { ...form }
    if (isRevise.value) {
      await reviseRule(String(props.baseRule?.id), payload)
      proxy?.$modal.msgSuccess('已生成新草稿行（旧行区间由服务端同事务关闭），发布后生效')
    } else {
      delete payload.id
      delete payload.applicabilityCode
      delete payload.versionSeq
      delete payload.ruleStatus
      await addRule(payload)
      proxy?.$modal.msgSuccess('新增成功（DRAFT），需发布后参与匹配')
    }
    visible.value = false
    emit('success')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog v-model="visible" :title="title" width="880px" append-to-body :close-on-click-modal="false">
    <el-alert
      v-if="isRevise"
      type="warning"
      :closable="false"
      show-icon
      title="行链不可变（Y10/M11）：保存将关闭旧行生效区间并追加新 DRAFT 行，旧行历史只读留存；发布后新行才参与匹配。"
      style="margin-bottom: 12px"
    />
    <el-alert
      v-else-if="!readonly"
      type="info"
      :closable="false"
      show-icon
      title="各维度匹配方式仅「精确 EXACT / 不限 ANY」两值；选不限时条件值强制清空——未知不等于通配。"
      style="margin-bottom: 12px"
    />

    <el-form ref="formRef" :model="form" :rules="rules" label-width="120px" :disabled="readonly">
      <!-- 分区0：规则基本信息 + 指向 SOP（Y08 必补） -->
      <el-divider content-position="left">规则基本信息与指向 SOP</el-divider>
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="规则名称" prop="ruleName">
            <el-input v-model="form.ruleName" placeholder="请输入规则名称" maxlength="100" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="规则编号">
            <el-input :model-value="form.applicabilityCode || '（保存时由编码中心发号 ESOP_RULE）'" disabled />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="指向 SOP" prop="sopId">
            <el-select
              v-model="form.sopId"
              placeholder="必选：规则无指向即无意义"
              filterable
              remote
              :remote-method="(q: string) => loadSops(q)"
              :loading="sopLoading"
              style="width: 100%"
              @change="onSopChange"
            >
              <el-option
                v-for="s in sopOptions"
                :key="s.id"
                :label="[s.sopCode, s.sopName].filter(Boolean).join(' - ')"
                :value="s.id!"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="SOP 版本策略">
            <el-select v-model="form.sopVersionId" placeholder="留空 = 跟随当前有效版本（Q6）" clearable style="width: 100%">
              <el-option v-for="v in versionOptions" :key="v.id" :label="versionLabel(v)" :value="v.id!" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>
      <el-form-item v-if="boundVersionNotEffective" label-width="0">
        <el-alert type="error" :closable="false" show-icon title="所绑版本当前非 EFFECTIVE：发布/匹配时将被有效性校验拒绝（运行时候选判 REJECTED）。" />
      </el-form-item>
      <el-form-item v-if="isRevise" label="换版原因" prop="changeReason">
        <el-input v-model="form.changeReason" type="textarea" :rows="2" maxlength="500" placeholder="必填（M11）：说明本次换版动机，进版本时间线留痕" />
      </el-form-item>

      <!-- 分区1：产品条件 -->
      <el-divider content-position="left">产品条件</el-divider>
      <el-row :gutter="16">
        <el-col :span="8">
          <el-form-item label="匹配方式">
            <el-select v-model="form.productMatchMode" style="width: 100%" @change="onModeChange('productMatchMode', ['productId'])">
              <el-option v-for="d in mes_esop_match_mode" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="16">
          <el-form-item label="产品">
            <el-select
              v-model="form.productId"
              :disabled="readonly || form.productMatchMode !== 'EXACT'"
              placeholder="选择产品（物料）"
              filterable
              clearable
              style="width: 100%"
            >
              <el-option
                v-for="m in productOptions"
                :key="m.id"
                :label="[m.materialCode, m.materialName].filter(Boolean).join(' - ')"
                :value="m.id!"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="产品系列">
            <el-select model-value="ANY" disabled style="width: 100%">
              <el-option label="不限（一期未启用）" value="ANY" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="16">
          <el-form-item label="系列/类别值">
            <el-input model-value="一期无载体（FE-G12），置灰" disabled />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="产品类别">
            <el-select model-value="ANY" disabled style="width: 100%">
              <el-option label="不限（一期未启用）" value="ANY" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="16">
          <el-form-item label="类别值">
            <el-input model-value="一期无载体（FE-G12），置灰" disabled />
          </el-form-item>
        </el-col>
      </el-row>

      <!-- 分区2：工序条件（文本锚点 Y06） -->
      <el-divider content-position="left">工序条件（一期文本锚点，非工序主数据下拉）</el-divider>
      <el-row :gutter="16">
        <el-col :span="8">
          <el-form-item label="匹配方式">
            <el-select
              v-model="form.operationMatchMode"
              style="width: 100%"
              @change="onModeChange('operationMatchMode', ['operationSeq', 'operationName'])"
            >
              <el-option v-for="d in mes_esop_match_mode" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="7">
          <el-form-item label="工序序号">
            <el-input-number
              v-model="form.operationSeq"
              :disabled="readonly || form.operationMatchMode !== 'EXACT'"
              :min="0"
              :controls="false"
              placeholder="如 20"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>
        <el-col :span="9">
          <el-form-item label="工序名称">
            <el-input
              v-model="form.operationName"
              :disabled="readonly || form.operationMatchMode !== 'EXACT'"
              placeholder="按报工单文本口径，如 冲压"
              maxlength="100"
            />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="BOM 匹配方式">
            <el-select v-model="form.bomMatchMode" style="width: 100%" @change="onModeChange('bomMatchMode', ['bomVersion'])">
              <el-option v-for="d in mes_esop_match_mode" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="16">
          <el-form-item label="BOM 版本">
            <el-input
              v-model="form.bomVersion"
              :disabled="readonly || form.bomMatchMode !== 'EXACT'"
              placeholder="文本版本值"
              maxlength="50"
            />
          </el-form-item>
        </el-col>
      </el-row>

      <!-- 分区3：路线条件（Y04 恒 ANY 置灰） -->
      <el-divider content-position="left">路线条件（一期未启用）</el-divider>
      <el-row :gutter="16">
        <el-col :span="8">
          <el-form-item label="路线匹配方式">
            <el-select model-value="ANY" disabled style="width: 100%">
              <el-option label="不限（一期恒 ANY，Y04）" value="ANY" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="16">
          <el-form-item label="路线/路线版本">
            <el-input model-value="恒空置灰——缺路线不判上下文不完整" disabled />
          </el-form-item>
        </el-col>
      </el-row>

      <!-- 分区4/5/6：设备 / 模具 / 工位 -->
      <el-divider content-position="left">设备 · 模具 · 工位条件</el-divider>
      <el-row :gutter="16">
        <el-col :span="8">
          <el-form-item label="设备类型方式">
            <el-select
              v-model="form.equipmentTypeMatchMode"
              style="width: 100%"
              @change="onModeChange('equipmentTypeMatchMode', ['equipmentTypeCode'])"
            >
              <el-option v-for="d in mes_esop_match_mode" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="16">
          <el-form-item label="设备类型编码">
            <el-input
              v-model="form.equipmentTypeCode"
              :disabled="readonly || form.equipmentTypeMatchMode !== 'EXACT'"
              placeholder="类型编码是否有主数据支撑待核实，一期按编码手填"
              maxlength="50"
            />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="指定设备方式">
            <el-select
              v-model="form.equipmentMatchMode"
              style="width: 100%"
              @change="onModeChange('equipmentMatchMode', ['equipmentCode'])"
            >
              <el-option v-for="d in mes_esop_match_mode" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="16">
          <el-form-item label="设备编码">
            <el-input
              v-model="form.equipmentCode"
              :disabled="readonly || form.equipmentMatchMode !== 'EXACT'"
              placeholder="按设备编码匹配（Q9/G11）"
              maxlength="50"
            />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="模具类型方式">
            <el-select
              v-model="form.moldTypeMatchMode"
              style="width: 100%"
              @change="onModeChange('moldTypeMatchMode', ['moldTypeCode'])"
            >
              <el-option v-for="d in mes_esop_match_mode" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="16">
          <el-form-item label="模具类型编码">
            <el-input
              v-model="form.moldTypeCode"
              :disabled="readonly || form.moldTypeMatchMode !== 'EXACT'"
              placeholder="如 连续模 类型编码"
              maxlength="50"
            />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="指定模具">
            <el-select model-value="ANY" disabled style="width: 100%">
              <el-option label="不限（模具 ID 二期，Y07）" value="ANY" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="16">
          <el-form-item label="模具 ID">
            <el-input model-value="具体模具 ID 二期载体，置灰" disabled />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="工位方式">
            <el-select
              v-model="form.workstationMatchMode"
              style="width: 100%"
              @change="onModeChange('workstationMatchMode', ['workstationSiteId'])"
            >
              <el-option v-for="d in mes_esop_match_mode" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="16">
          <el-form-item label="工位">
            <el-select
              v-model="form.workstationSiteId"
              :disabled="readonly || form.workstationMatchMode !== 'EXACT'"
              placeholder="选择工位地点"
              filterable
              clearable
              style="width: 100%"
            >
              <el-option
                v-for="s in siteOptions"
                :key="s.id"
                :label="[s.siteCode, s.siteName].filter(Boolean).join(' - ')"
                :value="s.id!"
              />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>

      <!-- 分区7：生效区间 + 优先级 -->
      <el-divider content-position="left">生效区间与优先级</el-divider>
      <el-row :gutter="16">
        <el-col :span="8">
          <el-form-item label="生效时间(含)" prop="effectiveTime">
            <el-date-picker
              v-model="form.effectiveTime"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="左闭"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item label="失效时间(不含)" prop="expireTime">
            <el-date-picker
              v-model="form.expireTime"
              type="datetime"
              value-format="YYYY-MM-DD HH:mm:ss"
              placeholder="空 = 无预设结束"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>
        <el-col :span="8">
          <el-form-item>
            <template #label>
              优先级
              <el-tooltip
                placement="top"
                content="仅用于同一 SOP 同一版本被多规则命中时的归并与展示排序（Y01/M09）；不同 SOP 之间不互相排除，高优先级不会压掉安全指导。"
              >
                <el-icon><question-filled /></el-icon>
              </el-tooltip>
            </template>
            <el-input-number v-model="form.priority" :min="0" :max="9999" style="width: 100%" />
          </el-form-item>
        </el-col>
      </el-row>

      <!-- 条件预览（§3.4 受控三元组；不开放脚本/SQL） -->
      <el-divider content-position="left">条件预览</el-divider>
      <el-form-item label="预览串">
        <el-input :model-value="conditionPreview" type="textarea" :rows="2" readonly />
      </el-form-item>
      <el-form-item label="备注" prop="remark">
        <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" />
      </el-form-item>
    </el-form>

    <template #footer>
      <BzButton @click="visible = false">{{ readonly ? '关闭' : '取消' }}</BzButton>
      <BzButton v-if="!readonly" variant="primary" :loading="submitting" @click="submit">
        {{ isRevise ? '保存为新草稿行' : '保存草稿' }}
      </BzButton>
    </template>
  </el-dialog>
</template>
