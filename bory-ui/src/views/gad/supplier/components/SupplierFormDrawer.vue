<script setup name="SupplierFormDrawer" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { nextTick, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'

import {
  createSupplier,
  getSupplier,
  updateSupplier
} from '@/api/gad/supplier'
import {
  COUNTRY_OPTIONS,
  CURRENCY_OPTIONS,
  SUPPLIER_LEVEL_OPTIONS,
  SUPPLIER_TYPE_OPTIONS,
  TAXPAYER_TYPE_OPTIONS,
  TRADE_TERMS_OPTIONS,
  supplierStatusLabel,
  supplierStatusTagType,
  type SupplierUpsertPayload
} from '@/types/gad/supplier'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import SupplierContactPanel from './SupplierContactPanel.vue'
import SupplierBankPanel from './SupplierBankPanel.vue'

const props = defineProps<{
  modelValue: boolean
  mode: 'create' | 'edit' | 'view'
  supplierId?: string
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'saved'): void
}>()

function errorMessage(error: unknown): string {
  const normalized = normalizeError(error)
  return normalized.traceId === undefined
    ? normalized.message
    : `${normalized.message}（追踪号 ${normalized.traceId}）`
}

interface SupplierFormState {
  supplierCode: string
  status: string
  supplierName: string
  shortName: string
  supplierType: string
  supplierLevel: string
  creditCode: string
  companyStatus: string
  establishedDate: string
  registeredCapital: string
  registeredCapitalCurrency: string
  regAddress: string
  officeAddress: string
  website: string
  zipCode: string
  countryCode: string
  taxpayerId: string
  taxpayerType: string
  settlementCurrency: string
  paymentTerms: string
  freightPay: string
  transportMode: string
  tradeTerms: string
  materialCategories: string[]
  coreProductsDesc: string
  deliveryLeadTime: number | undefined
  remark: string
}

function emptyForm(): SupplierFormState {
  return {
    supplierCode: '',
    status: 'ACTIVE',
    supplierName: '',
    shortName: '',
    supplierType: '',
    supplierLevel: '',
    creditCode: '',
    companyStatus: '营业中',
    establishedDate: '',
    registeredCapital: '',
    registeredCapitalCurrency: 'CNY',
    regAddress: '',
    officeAddress: '',
    website: '',
    zipCode: '',
    countryCode: 'ROC',
    taxpayerId: '',
    taxpayerType: '',
    settlementCurrency: 'CNY',
    paymentTerms: '',
    freightPay: '',
    transportMode: '',
    tradeTerms: '',
    materialCategories: [],
    coreProductsDesc: '',
    deliveryLeadTime: undefined,
    remark: ''
  }
}

const form = reactive<SupplierFormState>(emptyForm())
const formRef = ref<FormInstance>()
const loading = ref(false)
const submitting = ref(false)
const activeTab = ref('basic')
let loadSeq = 0

function resetForm(): void {
  Object.assign(form, emptyForm())
  activeTab.value = 'basic'
  formRef.value?.clearValidate()
}

function validateCapital(
  _rule: unknown,
  value: string | undefined,
  callback: (error?: Error) => void
): void {
  const text = String(value ?? '').trim()
  if (text === '') {
    callback()
    return
  }
  if (!/^\d+(\.\d{1,2})?$/.test(text)) {
    callback(new Error('注册资本应为非负数且最多保留 2 位小数'))
    return
  }
  callback()
}

const formRules: FormRules = {
  supplierName: [
    { required: true, message: '请输入供应商法定全称', trigger: 'blur' },
    { max: 200, message: '供应商全称最长 200 个字符', trigger: 'blur' }
  ],
  shortName: [{ max: 100, message: '供应商简称最长 100 个字符', trigger: 'blur' }],
  creditCode: [{ max: 18, message: '统一社会信用代码最长 18 位', trigger: 'blur' }],
  registeredCapital: [{ validator: validateCapital, trigger: 'blur' }]
}

async function loadSupplier(): Promise<void> {
  const id = props.supplierId
  if (!id) {
    ElMessage.warning('缺少供应商ID，无法打开档案')
    emit('update:modelValue', false)
    return
  }
  const seq = ++loadSeq
  loading.value = true
  try {
    const vo = await getSupplier(id)
    if (seq !== loadSeq) return
    Object.assign(form, {
      supplierCode: vo.supplierCode ?? '',
      status: vo.status ?? 'ACTIVE',
      supplierName: vo.supplierName ?? '',
      shortName: vo.shortName ?? '',
      supplierType: vo.supplierType ?? '',
      supplierLevel: vo.supplierLevel ?? '',
      creditCode: vo.creditCode ?? '',
      companyStatus: vo.companyStatus ?? '',
      establishedDate: vo.establishedDate ?? '',
      registeredCapital: vo.registeredCapital ?? '',
      registeredCapitalCurrency: vo.registeredCapitalCurrency ?? 'CNY',
      regAddress: vo.regAddress ?? '',
      officeAddress: vo.officeAddress ?? '',
      website: vo.website ?? '',
      zipCode: vo.zipCode ?? '',
      countryCode: vo.countryCode ?? 'ROC',
      taxpayerId: vo.taxpayerId ?? '',
      taxpayerType: vo.taxpayerType ?? '',
      settlementCurrency: vo.settlementCurrency ?? 'CNY',
      paymentTerms: vo.paymentTerms ?? '',
      freightPay: vo.freightPay ?? '',
      transportMode: vo.transportMode ?? '',
      tradeTerms: vo.tradeTerms ?? '',
      materialCategories: Array.isArray(vo.materialCategories) ? vo.materialCategories : [],
      coreProductsDesc: vo.coreProductsDesc ?? '',
      deliveryLeadTime: vo.deliveryLeadTime ?? undefined,
      remark: vo.remark ?? ''
    })
  } catch (error) {
    if (seq !== loadSeq) return
    ElMessage.error(errorMessage(error))
    emit('update:modelValue', false)
  } finally {
    if (seq === loadSeq) loading.value = false
  }
}

watch(
  () => props.modelValue,
  async (visible: boolean) => {
    if (!visible) {
      loadSeq++
      resetForm()
      return
    }
    resetForm()
    await nextTick()
    if (props.mode !== 'create') {
      await loadSupplier()
    }
  }
)

function buildPayload(): SupplierUpsertPayload {
  const categories = (form.materialCategories || [])
    .map((item: string) => String(item ?? '').trim())
    .filter((item: string) => item !== '')
  return {
    supplierName: form.supplierName.trim(),
    shortName: form.shortName.trim() || null,
    supplierType: form.supplierType.trim() || null,
    supplierLevel: form.supplierLevel.trim() || null,
    creditCode: form.creditCode.trim() || null,
    companyStatus: form.companyStatus.trim() || null,
    establishedDate: form.establishedDate || null,
    registeredCapital: form.registeredCapital.trim() || null,
    registeredCapitalCurrency: form.registeredCapitalCurrency.trim().toUpperCase() || 'CNY',
    regAddress: form.regAddress.trim() || null,
    officeAddress: form.officeAddress.trim() || null,
    website: form.website.trim() || null,
    zipCode: form.zipCode.trim() || null,
    countryCode: form.countryCode.trim().toUpperCase() || 'ROC',
    taxpayerId: form.taxpayerId.trim() || null,
    taxpayerType: form.taxpayerType.trim() || null,
    settlementCurrency: form.settlementCurrency.trim().toUpperCase() || 'CNY',
    paymentTerms: form.paymentTerms.trim() || null,
    freightPay: form.freightPay.trim() || null,
    transportMode: form.transportMode.trim() || null,
    tradeTerms: form.tradeTerms.trim() || null,
    materialCategories: categories.length > 0 ? categories : null,
    coreProductsDesc: form.coreProductsDesc.trim() || null,
    deliveryLeadTime: form.deliveryLeadTime ?? null,
    remark: form.remark.trim() || null
  }
}

async function submit(): Promise<void> {
  if (submitting.value || props.mode === 'view') return
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    if (props.mode === 'create') {
      await createSupplier(buildPayload())
      ElMessage.success('供应商档案已创建，编码由系统自动生成；可在编辑页继续维护联系人与银行账户')
    } else {
      await updateSupplier(props.supplierId || form.supplierCode, buildPayload())
      ElMessage.success('供应商档案已更新')
    }
    emit('saved')
    emit('update:modelValue', false)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-drawer
    :model-value="modelValue"
    :title="mode === 'create' ? '新增供应商档案' : mode === 'edit' ? '编辑供应商档案' : '供应商档案详情'"
    size="760px"
    append-to-body
    @update:model-value="(value: boolean) => emit('update:modelValue', value)"
  >
    <div v-loading="loading" class="supplier-drawer">
      <el-tabs v-if="mode !== 'create'" v-model="activeTab">
        <el-tab-pane label="基本信息" name="basic">
          <el-alert
            v-if="mode === 'edit'"
            class="supplier-drawer__alert"
            type="info"
            :closable="false"
            show-icon
            title="供应商编码由系统自动生成且不可修改；启停请使用列表页「启用/停用」操作。"
          />
          <el-form
            ref="formRef"
            :model="form"
            :rules="formRules"
            :disabled="mode === 'view'"
            label-width="110px"
            @submit.prevent
          >
            <div class="supplier-drawer__section">基本信息</div>
            <el-row :gutter="16">
              <el-col :span="12">
                <el-form-item label="供应商编码">
                  <el-input v-model="form.supplierCode" disabled placeholder="保存后由系统自动生成" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="状态">
                  <el-tag :type="supplierStatusTagType(form.status)" size="small">
                    {{ supplierStatusLabel(form.status) }}
                  </el-tag>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="供应商全称" prop="supplierName">
                  <el-input v-model="form.supplierName" maxlength="200" show-word-limit placeholder="请输入供应商法定全称" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="供应商简称" prop="shortName">
                  <el-input v-model="form.shortName" maxlength="100" placeholder="请输入供应商简称" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="供应商类型">
                  <el-select
                    v-model="form.supplierType"
                    clearable
                    filterable
                    allow-create
                    default-first-option
                    placeholder="请选择或输入类型"
                    style="width: 100%"
                  >
                    <el-option v-for="item in SUPPLIER_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="供应商等级">
                  <el-select
                    v-model="form.supplierLevel"
                    clearable
                    filterable
                    allow-create
                    default-first-option
                    placeholder="请选择或输入等级"
                    style="width: 100%"
                  >
                    <el-option v-for="item in SUPPLIER_LEVEL_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>

            <div class="supplier-drawer__section">工商登记</div>
            <el-row :gutter="16">
              <el-col :span="12">
                <el-form-item label="信用代码" prop="creditCode">
                  <el-input v-model="form.creditCode" maxlength="18" placeholder="统一社会信用代码" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="企业登记状态">
                  <el-input v-model="form.companyStatus" maxlength="30" placeholder="如：营业中、存续、注销" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="成立日期">
                  <el-date-picker
                    v-model="form.establishedDate"
                    type="date"
                    value-format="YYYY-MM-DD"
                    placeholder="请选择成立日期"
                    style="width: 100%"
                  />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="纳税人识别号">
                  <el-input v-model="form.taxpayerId" maxlength="30" placeholder="请输入纳税人识别号" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="纳税人类型">
                  <el-select v-model="form.taxpayerType" clearable placeholder="请选择纳税人类型" style="width: 100%">
                    <el-option v-for="item in TAXPAYER_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="注册资本" prop="registeredCapital">
                  <div class="supplier-drawer__capital">
                    <el-input v-model="form.registeredCapital" placeholder="金额（最多 2 位小数）" />
                    <el-select v-model="form.registeredCapitalCurrency" filterable allow-create style="width: 110px">
                      <el-option v-for="item in CURRENCY_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                    </el-select>
                  </div>
                </el-form-item>
              </el-col>
              <el-col :span="24">
                <el-form-item label="注册地址">
                  <el-input v-model="form.regAddress" maxlength="500" placeholder="营业执照注册地址" />
                </el-form-item>
              </el-col>
              <el-col :span="24">
                <el-form-item label="办公地址">
                  <el-input v-model="form.officeAddress" maxlength="500" placeholder="实际办公/经营地址" />
                </el-form-item>
              </el-col>
            </el-row>

            <div class="supplier-drawer__section">联系方式与结算</div>
            <el-row :gutter="16">
              <el-col :span="12">
                <el-form-item label="官方网站">
                  <el-input v-model="form.website" maxlength="255" placeholder="如：https://www.example.com" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="邮政编码">
                  <el-input v-model="form.zipCode" maxlength="12" placeholder="请输入邮政编码" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="国家/地区">
                  <el-select
                    v-model="form.countryCode"
                    clearable
                    filterable
                    allow-create
                    default-first-option
                    placeholder="请选择或输入国家/地区代码"
                    style="width: 100%"
                  >
                    <el-option v-for="item in COUNTRY_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="结算币种">
                  <el-select v-model="form.settlementCurrency" filterable allow-create style="width: 100%">
                    <el-option v-for="item in CURRENCY_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="付款条件">
                  <el-input v-model="form.paymentTerms" maxlength="100" placeholder="如：月结 30 天" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="运费支付方式">
                  <el-input v-model="form.freightPay" maxlength="10" placeholder="如：PREPAID / COLLECT" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="运输方式">
                  <el-input v-model="form.transportMode" maxlength="10" placeholder="如：快递 / 物流 / 自提" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="贸易条款">
                  <el-select
                    v-model="form.tradeTerms"
                    clearable
                    filterable
                    allow-create
                    default-first-option
                    placeholder="请选择或输入贸易条款"
                    style="width: 100%"
                  >
                    <el-option v-for="item in TRADE_TERMS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>

            <div class="supplier-drawer__section">供应能力</div>
            <el-form-item label="物料类别">
              <el-select
                v-model="form.materialCategories"
                multiple
                filterable
                allow-create
                default-first-option
                :multiple-limit="50"
                placeholder="输入类别后回车新增，最多 50 项，如：五金 / 包材"
                style="width: 100%"
              />
            </el-form-item>
            <el-form-item label="主要产品/服务">
              <el-input v-model="form.coreProductsDesc" type="textarea" :rows="3" maxlength="2000" show-word-limit placeholder="主要产品或服务描述" />
            </el-form-item>
            <el-form-item label="交货周期">
              <el-input-number
                v-model="form.deliveryLeadTime"
                :min="0"
                :max="9999"
                :precision="0"
                controls-position="right"
                placeholder="天"
                style="width: 200px"
              />
              <span class="supplier-drawer__unit">天</span>
            </el-form-item>
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="1000" show-word-limit placeholder="备注信息" />
            </el-form-item>
          </el-form>
        </el-tab-pane>
        <el-tab-pane label="联系人" name="contacts" lazy>
          <SupplierContactPanel v-if="supplierId" :supplier-id="supplierId" :readonly="mode === 'view'" />
        </el-tab-pane>
        <el-tab-pane label="银行账户" name="bank" lazy>
          <SupplierBankPanel v-if="supplierId" :supplier-id="supplierId" :readonly="mode === 'view'" />
        </el-tab-pane>
      </el-tabs>

      <template v-else>
        <el-alert
          class="supplier-drawer__alert"
          type="info"
          :closable="false"
          show-icon
          title="保存后系统自动生成供应商编码（ADM-SUP-000001），编码不可手工填写或修改；创建完成并重新打开编辑后可继续维护联系人与银行账户。"
        />
        <el-form ref="formRef" :model="form" :rules="formRules" label-width="110px" @submit.prevent>
          <div class="supplier-drawer__section">基本信息</div>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="供应商编码">
                <el-input v-model="form.supplierCode" disabled placeholder="保存后由系统自动生成" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="供应商全称" prop="supplierName">
                <el-input v-model="form.supplierName" maxlength="200" show-word-limit placeholder="请输入供应商法定全称" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="供应商简称" prop="shortName">
                <el-input v-model="form.shortName" maxlength="100" placeholder="请输入供应商简称" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="供应商类型">
                <el-select
                  v-model="form.supplierType"
                  clearable
                  filterable
                  allow-create
                  default-first-option
                  placeholder="请选择或输入类型"
                  style="width: 100%"
                >
                  <el-option v-for="item in SUPPLIER_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="供应商等级">
                <el-select
                  v-model="form.supplierLevel"
                  clearable
                  filterable
                  allow-create
                  default-first-option
                  placeholder="请选择或输入等级"
                  style="width: 100%"
                >
                  <el-option v-for="item in SUPPLIER_LEVEL_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>

          <div class="supplier-drawer__section">工商登记</div>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="信用代码" prop="creditCode">
                <el-input v-model="form.creditCode" maxlength="18" placeholder="统一社会信用代码" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="企业登记状态">
                <el-input v-model="form.companyStatus" maxlength="30" placeholder="如：营业中、存续、注销" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="成立日期">
                <el-date-picker
                  v-model="form.establishedDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  placeholder="请选择成立日期"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="纳税人识别号">
                <el-input v-model="form.taxpayerId" maxlength="30" placeholder="请输入纳税人识别号" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="纳税人类型">
                <el-select v-model="form.taxpayerType" clearable placeholder="请选择纳税人类型" style="width: 100%">
                  <el-option v-for="item in TAXPAYER_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="注册资本" prop="registeredCapital">
                <div class="supplier-drawer__capital">
                  <el-input v-model="form.registeredCapital" placeholder="金额（最多 2 位小数）" />
                  <el-select v-model="form.registeredCapitalCurrency" filterable allow-create style="width: 110px">
                    <el-option v-for="item in CURRENCY_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                  </el-select>
                </div>
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="注册地址">
                <el-input v-model="form.regAddress" maxlength="500" placeholder="营业执照注册地址" />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="办公地址">
                <el-input v-model="form.officeAddress" maxlength="500" placeholder="实际办公/经营地址" />
              </el-form-item>
            </el-col>
          </el-row>

          <div class="supplier-drawer__section">联系方式与结算</div>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="官方网站">
                <el-input v-model="form.website" maxlength="255" placeholder="如：https://www.example.com" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="邮政编码">
                <el-input v-model="form.zipCode" maxlength="12" placeholder="请输入邮政编码" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="国家/地区">
                <el-select
                  v-model="form.countryCode"
                  clearable
                  filterable
                  allow-create
                  default-first-option
                  placeholder="请选择或输入国家/地区代码"
                  style="width: 100%"
                >
                  <el-option v-for="item in COUNTRY_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="结算币种">
                <el-select v-model="form.settlementCurrency" filterable allow-create style="width: 100%">
                  <el-option v-for="item in CURRENCY_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="付款条件">
                <el-input v-model="form.paymentTerms" maxlength="100" placeholder="如：月结 30 天" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="运费支付方式">
                <el-input v-model="form.freightPay" maxlength="10" placeholder="如：PREPAID / COLLECT" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="运输方式">
                <el-input v-model="form.transportMode" maxlength="10" placeholder="如：快递 / 物流 / 自提" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="贸易条款">
                <el-select
                  v-model="form.tradeTerms"
                  clearable
                  filterable
                  allow-create
                  default-first-option
                  placeholder="请选择或输入贸易条款"
                  style="width: 100%"
                >
                  <el-option v-for="item in TRADE_TERMS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>

          <div class="supplier-drawer__section">供应能力</div>
          <el-form-item label="物料类别">
            <el-select
              v-model="form.materialCategories"
              multiple
              filterable
              allow-create
              default-first-option
              :multiple-limit="50"
              placeholder="输入类别后回车新增，最多 50 项，如：五金 / 包材"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="主要产品/服务">
            <el-input v-model="form.coreProductsDesc" type="textarea" :rows="3" maxlength="2000" show-word-limit placeholder="主要产品或服务描述" />
          </el-form-item>
          <el-form-item label="交货周期">
            <el-input-number
              v-model="form.deliveryLeadTime"
              :min="0"
              :max="9999"
              :precision="0"
              controls-position="right"
              placeholder="天"
              style="width: 200px"
            />
            <span class="supplier-drawer__unit">天</span>
          </el-form-item>
          <el-form-item label="备注">
            <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="1000" show-word-limit placeholder="备注信息" />
          </el-form-item>
        </el-form>
      </template>
    </div>
    <template #footer>
      <div class="supplier-drawer__footer">
        <BzButton @click="emit('update:modelValue', false)">{{ mode === 'view' ? '关 闭' : '取 消' }}</BzButton>
        <BzButton v-if="mode !== 'view'" variant="primary" :loading="submitting" @click="submit">保 存</BzButton>
      </div>
    </template>
  </el-drawer>
</template>

<style scoped>
.supplier-drawer__alert {
  margin-bottom: 12px;
}
.supplier-drawer__section {
  margin: 4px 0 14px;
  padding-bottom: 6px;
  font-size: 14px;
  font-weight: 600;
  color: var(--el-text-color-primary);
  border-bottom: 1px solid var(--el-border-color-lighter);
}
.supplier-drawer__capital {
  display: flex;
  gap: 8px;
  width: 100%;
}
.supplier-drawer__unit {
  margin-left: 8px;
  color: var(--el-text-color-secondary);
}
.supplier-drawer__footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
</style>
