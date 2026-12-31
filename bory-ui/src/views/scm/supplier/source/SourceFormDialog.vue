<script setup lang="ts" name="SourceFormDialog">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * 生产来源主体新增/修改对话框
 *
 * - 来源编码由后端生成，页面不提供录入
 * - 注册编号由后端加密保存且不回显明文：编辑时留空表示保持不变，输入新值覆盖，可勾选清除
 * - 修改时必须携带 version 乐观锁，状态只能按后端状态机流转
 */
import type { FormInstance, FormRules } from 'element-plus'
import { addScmSupplierSource, getScmSupplierSource, updateScmSupplierSource } from '@/api/scm/supplier/source'
import type { ScmSupplierSource, ScmSupplierSourceSaveRequest } from '@/types/api/scm/supplier/source'
import {
  cooperationStatusOptions,
  cooperationTransitions,
  optionsForTransition,
  sourceCreateCooperationOptions,
  sourceTypeOptions,
  trimToUndefined,
  upperOrUndefined,
  verificationStatusOptions,
  verificationTransitions,
} from './shared'

interface SourceForm {
  id?: string
  sourceCode?: string
  sourceName: string
  sourceType?: string
  registrationCountryCode?: string
  registrationNo?: string
  legalRepresentative?: string
  registeredAddress?: string
  verificationStatus?: string
  cooperationStatus?: string
  version?: number
  changeReason?: string
  hasRegistrationNo?: boolean
}

const emit = defineEmits<{ success: [] }>()
const { proxy } = getCurrentInstance()

const visible = ref(false)
const loading = ref(false)
const submitting = ref(false)
const editingId = ref<string>()
const originalVerification = ref<string>()
const originalCooperation = ref<string>()
const clearRegistration = ref(false)
const form = ref<SourceForm>({ sourceName: '' })
const formRef = ref<FormInstance>()

const isEdit = computed(() => Boolean(editingId.value))
const isTerminated = computed(() => originalCooperation.value === 'TERMINATED')

const verificationOptions = computed(() =>
  isEdit.value
    ? optionsForTransition(verificationStatusOptions, verificationTransitions, originalVerification.value)
    : verificationStatusOptions,
)

const cooperationOptions = computed(() =>
  isEdit.value
    ? optionsForTransition(cooperationStatusOptions, cooperationTransitions, originalCooperation.value)
    : sourceCreateCooperationOptions,
)

const registrationPlaceholder = computed(() => {
  if (clearRegistration.value) return '将清除已登记注册编号'
  if (isEdit.value) {
    return form.value.hasRegistrationNo
      ? '已登记，留空保持不变；输入新值将覆盖'
      : '未登记，填写后需同时填写注册国家/地区'
  }
  return '与注册国家/地区同时填写或同时留空'
})

const activationWarning = computed(() => {
  if (form.value.cooperationStatus !== 'ACTIVE') return ''
  const reasons: string[] = []
  if (form.value.verificationStatus !== 'VERIFIED') {
    reasons.push('验证状态必须为已验证')
  }
  const country = clearRegistration.value ? undefined : upperOrUndefined(form.value.registrationCountryCode)
  const hasRegistrationNo = clearRegistration.value
    ? false
    : Boolean(form.value.registrationNo?.trim()) || Boolean(form.value.hasRegistrationNo)
  if (!country || !hasRegistrationNo) {
    reasons.push('必须已登记注册国家/地区和注册编号')
  }
  return reasons.length ? `合作状态设为生效前需满足：${reasons.join('；')}。` : ''
})

const rules: FormRules = {
  sourceName: [
    { required: true, message: '生产来源主体名称不能为空', trigger: 'blur' },
    { max: 200, message: '生产来源主体名称不能超过200个字符', trigger: 'blur' },
  ],
  sourceType: [{ required: true, message: '请选择生产来源类型', trigger: 'change' }],
  registrationCountryCode: [{ max: 2, message: '注册国家/地区代码不能超过2个字符', trigger: 'blur' }],
  registrationNo: [{ max: 100, message: '注册编号不能超过100个字符', trigger: 'blur' }],
  legalRepresentative: [{ max: 100, message: '法定代表人不能超过100个字符', trigger: 'blur' }],
  registeredAddress: [{ max: 500, message: '注册地址不能超过500个字符', trigger: 'blur' }],
  changeReason: [{ max: 500, message: '变更原因不能超过500个字符', trigger: 'blur' }],
}

function open(row?: ScmSupplierSource) {
  if (row?.id) {
    editingId.value = row.id
    originalVerification.value = row.verificationStatus
    originalCooperation.value = row.cooperationStatus
    clearRegistration.value = false
    form.value = {
      id: row.id,
      sourceCode: row.sourceCode,
      sourceName: row.sourceName || '',
      sourceType: row.sourceType,
      registrationCountryCode: row.registrationCountryCode,
      registrationNo: '',
      legalRepresentative: row.legalRepresentative,
      registeredAddress: row.registeredAddress,
      verificationStatus: row.verificationStatus,
      cooperationStatus: row.cooperationStatus,
      version: row.version,
      changeReason: undefined,
      hasRegistrationNo: row.hasRegistrationNo,
    }
    visible.value = true
    loading.value = true
    getScmSupplierSource(row.id)
      .then((res) => {
        const detail = res.data || {}
        originalVerification.value = detail.verificationStatus
        originalCooperation.value = detail.cooperationStatus
        form.value = {
          id: detail.id,
          sourceCode: detail.sourceCode,
          sourceName: detail.sourceName || '',
          sourceType: detail.sourceType,
          registrationCountryCode: detail.registrationCountryCode,
          registrationNo: '',
          legalRepresentative: detail.legalRepresentative,
          registeredAddress: detail.registeredAddress,
          verificationStatus: detail.verificationStatus,
          cooperationStatus: detail.cooperationStatus,
          version: detail.version,
          changeReason: undefined,
          hasRegistrationNo: detail.hasRegistrationNo,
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
    originalVerification.value = undefined
    originalCooperation.value = undefined
    clearRegistration.value = false
    form.value = {
      sourceName: '',
      sourceType: undefined,
      registrationCountryCode: undefined,
      registrationNo: undefined,
      legalRepresentative: undefined,
      registeredAddress: undefined,
      verificationStatus: 'UNVERIFIED',
      cooperationStatus: 'PENDING',
      changeReason: undefined,
    }
    visible.value = true
  }
}

function submit() {
  if (isTerminated.value) {
    proxy.$modal.msgWarning('已终止的生产来源主体不允许修改')
    return
  }
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    if (isEdit.value && form.value.version == null) {
      proxy.$modal.msgWarning('缺少版本号，请关闭后刷新列表重试')
      return
    }
    const country = clearRegistration.value ? undefined : upperOrUndefined(form.value.registrationCountryCode)
    const typedRegNo = form.value.registrationNo?.trim()
    if (!isEdit.value) {
      if (typedRegNo && !country) {
        proxy.$modal.msgWarning('填写注册编号时必须同时填写注册国家/地区')
        return
      }
      if (country && !typedRegNo) {
        proxy.$modal.msgWarning('填写注册国家/地区时必须同时填写注册编号')
        return
      }
    } else if (!clearRegistration.value) {
      const hasExistingRegNo = Boolean(form.value.hasRegistrationNo)
      if (typedRegNo && !country) {
        proxy.$modal.msgWarning('填写注册编号时必须同时填写注册国家/地区')
        return
      }
      if (country && !typedRegNo && !hasExistingRegNo) {
        proxy.$modal.msgWarning('填写注册国家/地区时必须同时填写注册编号')
        return
      }
      if (!country && !typedRegNo && hasExistingRegNo) {
        proxy.$modal.msgWarning('注册国家/地区不能为空，如需清除请勾选清除已登记的注册编号')
        return
      }
    }
    if (clearRegistration.value && form.value.cooperationStatus === 'ACTIVE') {
      proxy.$modal.msgWarning('清除注册编号后不能将合作状态设为生效')
      return
    }
    const payload: ScmSupplierSourceSaveRequest = {
      sourceName: form.value.sourceName.trim(),
      sourceType: form.value.sourceType || '',
      registrationCountryCode: country,
      registrationNo: clearRegistration.value ? '' : typedRegNo || undefined,
      legalRepresentative: trimToUndefined(form.value.legalRepresentative),
      registeredAddress: trimToUndefined(form.value.registeredAddress),
      verificationStatus: form.value.verificationStatus,
      cooperationStatus: form.value.cooperationStatus,
      version: isEdit.value ? form.value.version : undefined,
      changeReason: trimToUndefined(form.value.changeReason),
    }
    submitting.value = true
    const action = editingId.value
      ? updateScmSupplierSource(editingId.value, payload)
      : addScmSupplierSource(payload)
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
    :title="isEdit ? '修改生产来源主体' : '新增生产来源主体'"
    v-model="visible"
    width="820px"
    top="6vh"
    append-to-body
    destroy-on-close
  >
    <div v-loading="loading">
      <el-alert
        v-if="isTerminated"
        type="error"
        :closable="false"
        show-icon
        title="已终止的生产来源主体不允许修改。"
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
      <el-form ref="formRef" :model="form" :rules="rules" label-width="132px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="生产来源主体名称" prop="sourceName">
              <el-input
                v-model="form.sourceName"
                placeholder="请输入生产来源主体名称"
                maxlength="200"
                :disabled="isTerminated"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="生产来源类型" prop="sourceType">
              <el-select
                v-model="form.sourceType"
                placeholder="请选择生产来源类型"
                style="width: 100%"
                :disabled="isTerminated"
              >
                <el-option v-for="item in sourceTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col v-if="isEdit" :span="12">
            <el-form-item label="来源编码">
              <el-input :model-value="form.sourceCode" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="验证状态" prop="verificationStatus">
              <el-select
                v-model="form.verificationStatus"
                placeholder="请选择验证状态"
                style="width: 100%"
                :disabled="isTerminated"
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
            <el-form-item label="合作状态" prop="cooperationStatus">
              <el-select
                v-model="form.cooperationStatus"
                placeholder="请选择合作状态"
                style="width: 100%"
                :disabled="isTerminated"
              >
                <el-option
                  v-for="item in cooperationOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="注册国家/地区代码" prop="registrationCountryCode">
              <el-input
                v-model="form.registrationCountryCode"
                placeholder="2位代码，如 CN"
                maxlength="2"
                :disabled="clearRegistration || isTerminated"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="注册编号" prop="registrationNo">
              <el-input
                v-model="form.registrationNo"
                type="password"
                show-password
                autocomplete="off"
                :placeholder="registrationPlaceholder"
                maxlength="100"
                :disabled="clearRegistration || isTerminated"
              />
            </el-form-item>
          </el-col>
          <el-col v-if="isEdit && form.hasRegistrationNo" :span="24">
            <el-form-item label="注册编号操作">
              <el-checkbox v-model="clearRegistration" :disabled="isTerminated">
                清除已登记的注册编号（同时清空注册国家/地区）
              </el-checkbox>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="法定代表人" prop="legalRepresentative">
              <el-input
                v-model="form.legalRepresentative"
                placeholder="请输入法定代表人"
                maxlength="100"
                :disabled="isTerminated"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="注册地址" prop="registeredAddress">
              <el-input
                v-model="form.registeredAddress"
                type="textarea"
                :rows="2"
                placeholder="请输入注册地址"
                maxlength="500"
                show-word-limit
                :disabled="isTerminated"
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
                :disabled="isTerminated"
              />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </div>
    <template #footer>
      <div class="dialog-footer">
        <BzButton variant="primary" :loading="submitting" :disabled="isTerminated || loading" @click="submit">
          确 定
        </BzButton>
        <BzButton @click="visible = false">取 消</BzButton>
      </div>
    </template>
  </el-dialog>
</template>
