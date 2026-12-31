<script setup lang="ts" name="RelFormDialog">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * 供应商-生产来源关系新增/修改对话框
 *
 * - 归属（供应商、来源主体、关系类型）创建后不可变更
 * - 修改时必须携带 versionNo 乐观锁；后端会归档当前版本并生成新版本行
 * - 关系状态/验证状态只能按后端状态机流转，终态记录不允许修改
 */
import type { FormInstance, FormRules } from 'element-plus'
import {
  addScmSupplierSourceRelation,
  getScmSupplierSourceRelation,
  updateScmSupplierSourceRelation,
} from '@/api/scm/supplier/source'
import type {
  ScmSupplierSourceRelation,
  ScmSupplierSourceRelationSaveRequest,
} from '@/types/api/scm/supplier/source'
import ScmSupplierSelect from '@/views/scm/supplier/components/ScmSupplierSelect.vue'
import SourceSelect from '../SourceSelect.vue'
import {
  optionsForTransition,
  relationshipCreateStatusOptions,
  relationshipStatusOptions,
  relationshipTerminalStatuses,
  relationshipTransitions,
  relationshipTypeOptions,
  verificationStatusOptions,
  verificationTransitions,
} from '../shared'

interface RelForm {
  id?: string
  supplierId?: string
  sourceId?: string
  relationshipType?: string
  authorizationNo?: string
  authorizationFileId?: string
  verificationStatus?: string
  relationshipStatus?: string
  effectiveAt?: string
  expireAt?: string
  versionNo?: number
}

const emit = defineEmits<{ success: [] }>()
const { proxy } = getCurrentInstance()

const visible = ref(false)
const loading = ref(false)
const submitting = ref(false)
const editingId = ref<string>()
const originalVerification = ref<string>()
const originalRelationship = ref<string>()
const form = ref<RelForm>({})
const formRef = ref<FormInstance>()

const isEdit = computed(() => Boolean(editingId.value))
const isTerminal = computed(() => relationshipTerminalStatuses.includes(originalRelationship.value || ''))

const verificationOptions = computed(() =>
  isEdit.value
    ? optionsForTransition(verificationStatusOptions, verificationTransitions, originalVerification.value)
    : verificationStatusOptions,
)

const relationshipOptions = computed(() =>
  isEdit.value
    ? optionsForTransition(relationshipStatusOptions, relationshipTransitions, originalRelationship.value)
    : relationshipCreateStatusOptions,
)

const activationWarning = computed(() => {
  if (form.value.relationshipStatus !== 'ACTIVE') return ''
  const reasons: string[] = []
  if (form.value.verificationStatus !== 'VERIFIED') {
    reasons.push('关系验证状态必须为已验证')
  }
  if (
    form.value.relationshipType === 'AUTHORIZED_DISTRIBUTION' &&
    (!form.value.authorizationNo?.trim() || !form.value.authorizationFileId?.trim())
  ) {
    reasons.push('授权经销关系必须填写授权编号和授权文件ID')
  }
  const prefix = reasons.length ? `关系生效前需满足：${reasons.join('；')}。` : ''
  return `${prefix}关系生效还要求供应商合作状态为生效、生产来源主体已验证且合作状态为生效。`
})

function validateAuthorizationFileId(_rule: unknown, value: string, callback: (error?: Error) => void) {
  const trimmed = value?.trim()
  if (!trimmed) {
    callback()
    return
  }
  if (!/^[1-9]\d*$/.test(trimmed)) {
    callback(new Error('授权文件ID必须为正整数'))
    return
  }
  callback()
}

const rules: FormRules = {
  supplierId: [{ required: true, message: '请选择供应商', trigger: 'change' }],
  sourceId: [{ required: true, message: '请选择生产来源主体', trigger: 'change' }],
  relationshipType: [{ required: true, message: '请选择合作关系类型', trigger: 'change' }],
  authorizationNo: [{ max: 128, message: '授权编号不能超过128个字符', trigger: 'blur' }],
  authorizationFileId: [{ validator: validateAuthorizationFileId, trigger: 'blur' }],
}

function open(row?: ScmSupplierSourceRelation, defaults?: { supplierId?: string; sourceId?: string }) {
  if (row?.id) {
    editingId.value = row.id
    originalVerification.value = row.verificationStatus
    originalRelationship.value = row.relationshipStatus
    form.value = {
      id: row.id,
      supplierId: row.supplierId,
      sourceId: row.sourceId,
      relationshipType: row.relationshipType,
      authorizationNo: row.authorizationNo,
      authorizationFileId: row.authorizationFileId ? String(row.authorizationFileId) : undefined,
      verificationStatus: row.verificationStatus,
      relationshipStatus: row.relationshipStatus,
      effectiveAt: row.effectiveAt,
      expireAt: row.expireAt,
      versionNo: row.versionNo,
    }
    visible.value = true
    loading.value = true
    getScmSupplierSourceRelation(row.id)
      .then((res) => {
        const detail = res.data || {}
        originalVerification.value = detail.verificationStatus
        originalRelationship.value = detail.relationshipStatus
        form.value = {
          id: detail.id,
          supplierId: detail.supplierId,
          sourceId: detail.sourceId,
          relationshipType: detail.relationshipType,
          authorizationNo: detail.authorizationNo,
          authorizationFileId: detail.authorizationFileId ? String(detail.authorizationFileId) : undefined,
          verificationStatus: detail.verificationStatus,
          relationshipStatus: detail.relationshipStatus,
          effectiveAt: detail.effectiveAt,
          expireAt: detail.expireAt,
          versionNo: detail.versionNo,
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
    originalRelationship.value = undefined
    form.value = {
      supplierId: defaults?.supplierId,
      sourceId: defaults?.sourceId,
      relationshipType: undefined,
      authorizationNo: '',
      authorizationFileId: undefined,
      verificationStatus: 'UNVERIFIED',
      relationshipStatus: 'PENDING',
      effectiveAt: undefined,
      expireAt: undefined,
    }
    visible.value = true
  }
}

function submit() {
  if (isTerminal.value) {
    proxy.$modal.msgWarning('已终止或失效的生产来源关系不允许修改')
    return
  }
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    if (isEdit.value && form.value.versionNo == null) {
      proxy.$modal.msgWarning('缺少版本号，请关闭后刷新列表重试')
      return
    }
    if (form.value.effectiveAt && form.value.expireAt && form.value.expireAt <= form.value.effectiveAt) {
      proxy.$modal.msgWarning('失效时间必须晚于生效时间')
      return
    }
    const authorizationNo = form.value.authorizationNo?.trim() || ''
    const authorizationFileId = form.value.authorizationFileId?.trim() || undefined
    if (
      form.value.relationshipStatus === 'ACTIVE' &&
      form.value.relationshipType === 'AUTHORIZED_DISTRIBUTION' &&
      (!authorizationNo || !authorizationFileId)
    ) {
      proxy.$modal.msgWarning('授权经销关系生效必须填写授权编号和授权文件ID')
      return
    }
    const payload: ScmSupplierSourceRelationSaveRequest = {
      supplierId: form.value.supplierId,
      sourceId: form.value.sourceId,
      relationshipType: form.value.relationshipType || '',
      authorizationNo,
      authorizationFileId,
      verificationStatus: form.value.verificationStatus,
      relationshipStatus: form.value.relationshipStatus,
      effectiveAt: form.value.effectiveAt || undefined,
      expireAt: form.value.expireAt || undefined,
      versionNo: isEdit.value ? form.value.versionNo : undefined,
    }
    submitting.value = true
    const action = editingId.value
      ? updateScmSupplierSourceRelation(editingId.value, payload)
      : addScmSupplierSourceRelation(payload)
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
    :title="isEdit ? '修改生产来源关系' : '新增生产来源关系'"
    v-model="visible"
    width="800px"
    top="5vh"
    append-to-body
    destroy-on-close
  >
    <div v-loading="loading">
      <el-alert
        v-if="isTerminal"
        type="error"
        :closable="false"
        show-icon
        title="已终止或失效的生产来源关系不允许修改。"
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
            <el-form-item label="供应商" prop="supplierId">
              <ScmSupplierSelect
                v-model="form.supplierId"
                :disabled="isEdit || isTerminal"
                placeholder="请选择供应商"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="生产来源主体" prop="sourceId">
              <SourceSelect
                v-model="form.sourceId"
                :disabled="isEdit || isTerminal"
                placeholder="请选择生产来源主体"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="合作关系类型" prop="relationshipType">
              <el-select
                v-model="form.relationshipType"
                placeholder="请选择合作关系类型"
                style="width: 100%"
                :disabled="isEdit || isTerminal"
              >
                <el-option
                  v-for="item in relationshipTypeOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col v-if="isEdit" :span="12">
            <el-form-item label="当前版本号">
              <el-input :model-value="form.versionNo" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="验证状态" prop="verificationStatus">
              <el-select
                v-model="form.verificationStatus"
                placeholder="请选择验证状态"
                style="width: 100%"
                :disabled="isTerminal"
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
            <el-form-item label="关系状态" prop="relationshipStatus">
              <el-select
                v-model="form.relationshipStatus"
                placeholder="请选择关系状态"
                style="width: 100%"
                :disabled="isTerminal"
              >
                <el-option
                  v-for="item in relationshipOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="授权编号" prop="authorizationNo">
              <el-input
                v-model="form.authorizationNo"
                placeholder="授权经销关系生效时必填"
                maxlength="128"
                :disabled="isTerminal"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="授权文件ID" prop="authorizationFileId">
              <el-input
                v-model="form.authorizationFileId"
                placeholder="数字文件ID，编辑时留空保持原值"
                maxlength="40"
                :disabled="isTerminal"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="生效时间" prop="effectiveAt">
              <el-date-picker
                v-model="form.effectiveAt"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="留空默认当前时间"
                style="width: 100%"
                :disabled="isTerminal"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="失效时间" prop="expireAt">
              <el-date-picker
                v-model="form.expireAt"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="可选，须晚于生效时间"
                style="width: 100%"
                :disabled="isTerminal"
              />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </div>
    <template #footer>
      <div class="dialog-footer">
        <BzButton variant="primary" :loading="submitting" :disabled="isTerminal || loading" @click="submit">
          确 定
        </BzButton>
        <BzButton @click="visible = false">取 消</BzButton>
      </div>
    </template>
  </el-dialog>
</template>
