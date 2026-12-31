<script setup lang="ts" name="SiteFormDialog">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * 供应商地点新增/修改对话框
 *
 * - 地点编码由后端生成，表单不提供录入
 * - 修改时必须携带 version 乐观锁，且只能按后端状态机流转
 * - 关闭地点时后端要求不能保留用途，提交时统一清空
 */
import type { FormInstance, FormRules } from 'element-plus'
import { addScmSupplierSite, getScmSupplierSite, updateScmSupplierSite } from '@/api/scm/supplier/site'
import type {
  ScmSupplierSite,
  ScmSupplierSiteSaveRequest,
  ScmSupplierSiteUsage,
  ScmSupplierSiteUsageSelection,
} from '@/types/api/scm/supplier/site'
import ScmSupplierSelect from '@/views/scm/supplier/components/ScmSupplierSelect.vue'
import {
  siteCreateStatusOptions,
  siteStatusOptionsForEdit,
  siteUsageOptions,
  trimToUndefined,
  upperOrUndefined,
} from './shared'

interface SiteForm {
  id?: string
  siteCode?: string
  supplierId?: string
  siteName: string
  countryCode?: string
  province?: string
  city?: string
  district?: string
  address?: string
  longitude?: number | null
  latitude?: number | null
  contactName?: string
  contactPhone?: string
  status?: string
  usages: ScmSupplierSiteUsageSelection[]
  version?: number
  changeReason?: string
}

const emit = defineEmits<{ success: [] }>()
const { proxy } = getCurrentInstance()

const visible = ref(false)
const loading = ref(false)
const submitting = ref(false)
const editingId = ref<string>()
const originalStatus = ref<string>()
const form = ref<SiteForm>({ siteName: '', usages: [], status: 'DRAFT' })
const formRef = ref<FormInstance>()

const isEdit = computed(() => Boolean(editingId.value))
const isClosed = computed(() => originalStatus.value === 'CLOSED')

const statusOptions = computed(() =>
  isEdit.value ? siteStatusOptionsForEdit(originalStatus.value) : siteCreateStatusOptions,
)

const rules: FormRules = {
  supplierId: [{ required: true, message: '请选择供应商', trigger: 'change' }],
  siteName: [
    { required: true, message: '地点名称不能为空', trigger: 'blur' },
    { max: 128, message: '地点名称不能超过128个字符', trigger: 'blur' },
  ],
  countryCode: [{ max: 2, message: '国家/地区代码不能超过2个字符', trigger: 'blur' }],
  province: [{ max: 100, message: '省/州不能超过100个字符', trigger: 'blur' }],
  city: [{ max: 100, message: '城市不能超过100个字符', trigger: 'blur' }],
  district: [{ max: 100, message: '区/县不能超过100个字符', trigger: 'blur' }],
  address: [{ max: 500, message: '详细地址不能超过500个字符', trigger: 'blur' }],
  contactName: [{ max: 100, message: '联系人姓名不能超过100个字符', trigger: 'blur' }],
  contactPhone: [{ max: 40, message: '联系电话不能超过40个字符', trigger: 'blur' }],
  changeReason: [{ max: 500, message: '变更原因不能超过500个字符', trigger: 'blur' }],
}

watch(
  () => form.value.status,
  (value: string | undefined) => {
    if (value === 'CLOSED') {
      form.value.usages = []
    }
  },
)

function addUsage() {
  const used = new Set(form.value.usages.map((item: ScmSupplierSiteUsageSelection) => item.usageCode))
  const next = siteUsageOptions.find((item) => !used.has(item.value))
  form.value.usages.push({
    usageCode: next?.value || '',
    isPrimary: form.value.usages.length === 0 ? 1 : 0,
  })
}

function removeUsage(index: number) {
  form.value.usages.splice(index, 1)
}

function isUsageCodeDisabled(code: string, index: number): boolean {
  return form.value.usages.some((item: ScmSupplierSiteUsageSelection, i: number) => i !== index && item.usageCode === code)
}

function open(row?: ScmSupplierSite, defaultSupplierId?: string) {
  if (row?.id) {
    editingId.value = row.id
    originalStatus.value = row.status
    form.value = {
      id: row.id,
      supplierId: row.supplierId,
      siteName: row.siteName || '',
      status: row.status,
      usages: [],
      version: row.version,
    }
    visible.value = true
    loading.value = true
    getScmSupplierSite(row.id)
      .then((res) => {
        const detail = res.data || {}
        originalStatus.value = detail.status
        form.value = {
          id: detail.id,
          siteCode: detail.siteCode,
          supplierId: detail.supplierId,
          siteName: detail.siteName || '',
          countryCode: detail.countryCode,
          province: detail.province,
          city: detail.city,
          district: detail.district,
          address: detail.address,
          longitude: detail.longitude ?? null,
          latitude: detail.latitude ?? null,
          contactName: detail.contactName,
          contactPhone: detail.contactPhone,
          status: detail.status,
          usages: (detail.usages || [])
            .filter((item: ScmSupplierSiteUsage) => item.usageCode)
            .map((item: ScmSupplierSiteUsage) => ({ usageCode: item.usageCode!, isPrimary: item.isPrimary ?? 0 })),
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
    originalStatus.value = undefined
    form.value = {
      supplierId: defaultSupplierId,
      siteName: '',
      status: 'DRAFT',
      usages: [],
      changeReason: undefined,
    }
    visible.value = true
  }
}

function submit() {
  if (isClosed.value) {
    proxy.$modal.msgWarning('已关闭的供应商地点不允许修改')
    return
  }
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    if (isEdit.value && form.value.version == null) {
      proxy.$modal.msgWarning('缺少版本号，请关闭后刷新列表重试')
      return
    }
    const status = form.value.status || 'DRAFT'
    const usages =
      status === 'CLOSED'
        ? []
        : form.value.usages
            .filter((item: ScmSupplierSiteUsageSelection) => item.usageCode)
            .map((item: ScmSupplierSiteUsageSelection) => ({
              usageCode: item.usageCode.toUpperCase(),
              isPrimary: item.isPrimary === 1 ? 1 : 0,
            }))
    const payload: ScmSupplierSiteSaveRequest = {
      supplierId: form.value.supplierId,
      siteName: form.value.siteName.trim(),
      countryCode: upperOrUndefined(form.value.countryCode),
      province: trimToUndefined(form.value.province),
      city: trimToUndefined(form.value.city),
      district: trimToUndefined(form.value.district),
      address: trimToUndefined(form.value.address),
      longitude: form.value.longitude ?? undefined,
      latitude: form.value.latitude ?? undefined,
      contactName: trimToUndefined(form.value.contactName),
      contactPhone: trimToUndefined(form.value.contactPhone),
      status,
      usages,
      version: isEdit.value ? form.value.version : undefined,
      changeReason: trimToUndefined(form.value.changeReason),
    }
    submitting.value = true
    const action = editingId.value
      ? updateScmSupplierSite(editingId.value, payload)
      : addScmSupplierSite(payload)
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
    :title="isEdit ? '修改供应商地点' : '新增供应商地点'"
    v-model="visible"
    width="860px"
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
        title="已关闭的供应商地点不允许修改。"
        class="mb8"
      />
      <el-alert
        v-else-if="form.status === 'ACTIVE'"
        type="info"
        :closable="false"
        show-icon
        title="启用地点需供应商合作状态为生效、至少配置一个用途，并填写完整国家/地区、城市与详细地址。"
        class="mb8"
      />
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="供应商" prop="supplierId">
              <ScmSupplierSelect
                v-model="form.supplierId"
                :disabled="isEdit || isClosed"
                placeholder="请选择供应商"
              />
            </el-form-item>
          </el-col>
          <el-col v-if="isEdit" :span="12">
            <el-form-item label="地点编码">
              <el-input :model-value="form.siteCode" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="地点名称" prop="siteName">
              <el-input v-model="form.siteName" placeholder="请输入地点名称" maxlength="128" :disabled="isClosed" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="地点状态" prop="status">
              <el-select v-model="form.status" placeholder="请选择状态" style="width: 100%" :disabled="isClosed">
                <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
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
          <el-col :span="12">
            <el-form-item label="区/县" prop="district">
              <el-input v-model="form.district" placeholder="请输入区/县" maxlength="100" :disabled="isClosed" />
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
          <el-col :span="12">
            <el-form-item label="经度" prop="longitude">
              <el-input-number
                v-model="form.longitude"
                :precision="8"
                :min="-180"
                :max="180"
                controls-position="right"
                placeholder="-180 ~ 180"
                style="width: 100%"
                :disabled="isClosed"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="纬度" prop="latitude">
              <el-input-number
                v-model="form.latitude"
                :precision="8"
                :min="-90"
                :max="90"
                controls-position="right"
                placeholder="-90 ~ 90"
                style="width: 100%"
                :disabled="isClosed"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系人" prop="contactName">
              <el-input v-model="form.contactName" placeholder="请输入地点联系人" maxlength="100" :disabled="isClosed" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话" prop="contactPhone">
              <el-input v-model="form.contactPhone" placeholder="请输入联系电话" maxlength="40" :disabled="isClosed" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="地点用途">
              <div style="width: 100%">
                <div v-if="form.usages.length" class="usage-list">
                  <div v-for="(usage, index) in form.usages" :key="index" class="usage-row">
                    <el-select
                      v-model="usage.usageCode"
                      placeholder="请选择用途"
                      style="width: 220px"
                      :disabled="isClosed"
                    >
                      <el-option
                        v-for="item in siteUsageOptions"
                        :key="item.value"
                        :label="item.label"
                        :value="item.value"
                        :disabled="isUsageCodeDisabled(item.value, index)"
                      />
                    </el-select>
                    <el-switch
                      v-model="usage.isPrimary"
                      :active-value="1"
                      :inactive-value="0"
                      active-text="主要用途"
                      inactive-text="普通"
                      :disabled="isClosed"
                    />
                    <el-button
                      link
                      type="danger"
                      icon="Delete"
                      :disabled="isClosed"
                      @click="removeUsage(index)"
                    >
                      移除
                    </el-button>
                  </div>
                </div>
                <div v-else class="usage-empty">
                  {{ form.status === 'CLOSED' ? '关闭地点后不保留用途配置' : '暂未设置用途（启用地点时至少需要一个用途）' }}
                </div>
                <el-button
                  type="primary"
                  plain
                  icon="Plus"
                  size="small"
                  :disabled="isClosed || form.usages.length >= siteUsageOptions.length"
                  @click="addUsage"
                >
                  添加用途
                </el-button>
              </div>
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

<style scoped>
.usage-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 8px;
}
.usage-row {
  display: flex;
  align-items: center;
  gap: 12px;
}
.usage-empty {
  color: #909399;
  font-size: 13px;
  margin-bottom: 8px;
}
</style>
