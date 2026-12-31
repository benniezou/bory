<script setup lang="ts" name="SourceSiteFormDialog">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * 生产地点新增/修改对话框
 *
 * - 生产地点编码由后端生成，表单不提供录入
 * - 修改时必须携带 version 乐观锁，且只能按后端状态机流转
 */
import type { FormInstance, FormRules } from 'element-plus'
import {
  addScmSupplierSourceSite,
  getScmSupplierSourceSite,
  updateScmSupplierSourceSite,
} from '@/api/scm/supplier/source'
import type { ScmSupplierSourceSite, ScmSupplierSourceSiteSaveRequest } from '@/types/api/scm/supplier/source'
import { trimToUndefined, upperOrUndefined } from '../../site/shared'
import SourceSelect from '../SourceSelect.vue'
import {
  optionsForTransition,
  sourceSiteCreateStatusOptions,
  sourceSiteStatusOptions,
  sourceSiteStatusTransitions,
  verificationStatusOptions,
  verificationTransitions,
} from '../shared'

interface SourceSiteForm {
  id?: string
  sourceId?: string
  sourceSiteCode?: string
  sourceSiteName: string
  countryCode?: string
  province?: string
  city?: string
  address?: string
  productionScope?: string
  verificationStatus?: string
  siteStatus?: string
  version?: number
  changeReason?: string
}

const emit = defineEmits<{ success: [] }>()
const { proxy } = getCurrentInstance()

const visible = ref(false)
const loading = ref(false)
const submitting = ref(false)
const editingId = ref<string>()
const originalSiteStatus = ref<string>()
const originalVerification = ref<string>()
const form = ref<SourceSiteForm>({ sourceSiteName: '', siteStatus: 'DRAFT', verificationStatus: 'UNVERIFIED' })
const formRef = ref<FormInstance>()

const isEdit = computed(() => Boolean(editingId.value))
const isClosed = computed(() => originalSiteStatus.value === 'CLOSED')

const siteStatusOptions = computed(() =>
  isEdit.value
    ? optionsForTransition(sourceSiteStatusOptions, sourceSiteStatusTransitions, originalSiteStatus.value)
    : sourceSiteCreateStatusOptions,
)

const verificationOptions = computed(() =>
  isEdit.value
    ? optionsForTransition(verificationStatusOptions, verificationTransitions, originalVerification.value)
    : verificationStatusOptions,
)

const activationWarning = computed(() => {
  if (form.value.siteStatus !== 'ACTIVE') return ''
  const reasons: string[] = []
  if (form.value.verificationStatus !== 'VERIFIED') {
    reasons.push('生产地点验证状态必须为已验证')
  }
  if (
    !upperOrUndefined(form.value.countryCode) ||
    !form.value.city?.trim() ||
    !form.value.address?.trim() ||
    !form.value.productionScope?.trim()
  ) {
    reasons.push('必须填写完整的国家/地区、城市、地址和生产范围')
  }
  const prefix = reasons.length ? `启用生产地点前需满足：${reasons.join('；')}。` : ''
  return `${prefix}启用生产地点还要求生产来源主体已验证且合作状态为生效。`
})

const rules: FormRules = {
  sourceId: [{ required: true, message: '请选择生产来源主体', trigger: 'change' }],
  sourceSiteName: [
    { required: true, message: '生产地点名称不能为空', trigger: 'blur' },
    { max: 128, message: '生产地点名称不能超过128个字符', trigger: 'blur' },
  ],
  countryCode: [{ max: 2, message: '国家/地区代码不能超过2个字符', trigger: 'blur' }],
  province: [{ max: 100, message: '省/州不能超过100个字符', trigger: 'blur' }],
  city: [{ max: 100, message: '城市不能超过100个字符', trigger: 'blur' }],
  address: [{ max: 500, message: '详细地址不能超过500个字符', trigger: 'blur' }],
  productionScope: [{ max: 1000, message: '生产范围不能超过1000个字符', trigger: 'blur' }],
  changeReason: [{ max: 500, message: '变更原因不能超过500个字符', trigger: 'blur' }],
}

function open(row?: ScmSupplierSourceSite, defaultSourceId?: string) {
  if (row?.id) {
    editingId.value = row.id
    originalSiteStatus.value = row.siteStatus
    originalVerification.value = row.verificationStatus
    form.value = {
      id: row.id,
      sourceId: row.sourceId,
      sourceSiteName: row.sourceSiteName || '',
      siteStatus: row.siteStatus,
      verificationStatus: row.verificationStatus,
      version: row.version,
    }
    visible.value = true
    loading.value = true
    getScmSupplierSourceSite(row.id)
      .then((res) => {
        const detail = res.data || {}
        originalSiteStatus.value = detail.siteStatus
        originalVerification.value = detail.verificationStatus
        form.value = {
          id: detail.id,
          sourceId: detail.sourceId,
          sourceSiteCode: detail.sourceSiteCode,
          sourceSiteName: detail.sourceSiteName || '',
          countryCode: detail.countryCode,
          province: detail.province,
          city: detail.city,
          address: detail.address,
          productionScope: detail.productionScope,
          verificationStatus: detail.verificationStatus,
          siteStatus: detail.siteStatus,
          version: detail.version,
          changeReason: undefined,
        }
      })
      .catch(() => {
        visible.value = false
      })
      .finally(() => {
        loading.value = false
      })
  } else {
    editingId.value = undefined
    originalSiteStatus.value = undefined
    originalVerification.value = undefined
    form.value = {
      sourceId: defaultSourceId,
      sourceSiteName: '',
      verificationStatus: 'UNVERIFIED',
      siteStatus: 'DRAFT',
      changeReason: undefined,
    }
    visible.value = true
  }
}

function submit() {
  if (isClosed.value) {
    proxy.$modal.msgWarning('已关闭的生产地点不允许修改')
    return
  }
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    if (isEdit.value && form.value.version == null) {
      proxy.$modal.msgWarning('缺少版本号，请关闭后刷新列表重试')
      return
    }
    const payload: ScmSupplierSourceSiteSaveRequest = {
      sourceId: form.value.sourceId,
      sourceSiteName: form.value.sourceSiteName.trim(),
      countryCode: upperOrUndefined(form.value.countryCode),
      province: trimToUndefined(form.value.province),
      city: trimToUndefined(form.value.city),
      address: trimToUndefined(form.value.address),
      productionScope: trimToUndefined(form.value.productionScope),
      verificationStatus: form.value.verificationStatus,
      siteStatus: form.value.siteStatus,
      version: isEdit.value ? form.value.version : undefined,
      changeReason: trimToUndefined(form.value.changeReason),
    }
    submitting.value = true
    const action = editingId.value
      ? updateScmSupplierSourceSite(editingId.value, payload)
      : addScmSupplierSourceSite(payload)
    action
      .then(() => {
        proxy.$modal.msgSuccess(editingId.value ? '修改成功' : '新增成功')
        visible.value = false
        emit('success')
      })
      .catch(() => {})
      .finally(() => {
        submitting.value = false
      })
  })
}

defineExpose({ open })
</script>

<template>
  <el-dialog
    :title="isEdit ? '修改生产地点' : '新增生产地点'"
    v-model="visible"
    width="820px"
    top="5vh"
    append-to-body
    destroy-on-close
  >
    <div v-loading="loading">
      <el-alert
        v-if="isClosed"
        type="error"
        :closable="false"
        show-icon
        title="已关闭的生产地点不允许修改。"
        class="mb8"
      />
      <el-alert
        v-else-if="activationWarning"
        type="warning"
        :closable="false"
        show-icon
        :title="activationWarning"
        class="mb8"
      />
      <el-form ref="formRef" :model="form" :rules="rules" label-width="124px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="生产来源主体" prop="sourceId">
              <SourceSelect
                v-model="form.sourceId"
                :disabled="isEdit || isClosed"
                placeholder="请选择生产来源主体"
              />
            </el-form-item>
          </el-col>
          <el-col v-if="isEdit" :span="12">
            <el-form-item label="生产地点编码">
              <el-input :model-value="form.sourceSiteCode" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="生产地点名称" prop="sourceSiteName">
              <el-input
                v-model="form.sourceSiteName"
                placeholder="请输入生产地点名称"
                maxlength="128"
                :disabled="isClosed"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="地点状态" prop="siteStatus">
              <el-select v-model="form.siteStatus" placeholder="请选择地点状态" style="width: 100%" :disabled="isClosed">
                <el-option v-for="item in siteStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="验证状态" prop="verificationStatus">
              <el-select
                v-model="form.verificationStatus"
                placeholder="请选择验证状态"
                style="width: 100%"
                :disabled="isClosed"
              >
                <el-option
                  v-for="item in verificationOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="国家/地区代码" prop="countryCode">
              <el-input
                v-model="form.countryCode"
                placeholder="2位代码，如 CN"
                maxlength="2"
                :disabled="isClosed"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="省/州" prop="province">
              <el-input v-model="form.province" placeholder="请输入省/州" maxlength="100" :disabled="isClosed" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="城市" prop="city">
              <el-input v-model="form.city" placeholder="请输入城市" maxlength="100" :disabled="isClosed" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="详细地址" prop="address">
              <el-input
                v-model="form.address"
                type="textarea"
                :rows="2"
                placeholder="请输入详细地址"
                maxlength="500"
                show-word-limit
                :disabled="isClosed"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="生产范围" prop="productionScope">
              <el-input
                v-model="form.productionScope"
                type="textarea"
                :rows="3"
                placeholder="请输入生产范围"
                maxlength="1000"
                show-word-limit
                :disabled="isClosed"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="变更原因" prop="changeReason">
              <el-input
                v-model="form.changeReason"
                type="textarea"
                :rows="2"
                placeholder="可选，记录本次新增或修改原因"
                maxlength="500"
                show-word-limit
                :disabled="isClosed"
              />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </div>
    <template #footer>
      <div class="dialog-footer">
        <BzButton variant="primary" :loading="submitting" :disabled="isClosed || loading" @click="submit">
          确 定
        </BzButton>
        <BzButton @click="visible = false">取 消</BzButton>
      </div>
    </template>
  </el-dialog>
</template>
