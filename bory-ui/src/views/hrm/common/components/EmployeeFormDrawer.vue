<script setup lang="ts" name="HrmEmployeeFormDrawer">
/**
 * HRM 员工新增/编辑抽屉（主档 + 扩展信息单页连续表单，整单保存）
 *
 * - 数据库分表存储（hr_employee / hr_employee_extension），前端不再分页签，一页连续填写
 * - 编辑时一次 getEmployee 聚合返回主档 + extension；证件/银行账号仅显示掩码，留空保留原值
 * - 照片直接上传统一文件中心（HRM_EMPLOYEE / EMPLOYEE_PHOTO），保存时随主档绑定 photoAttachmentId
 * - 证件类型/婚姻状态/民族/户口性质/学历取自字典；编辑时旧值不在字典中则原样保留为可选项
 */
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { Picture } from '@element-plus/icons-vue'
import { addEmployee, getEmployee, updateEmployee } from '@/api/hrm/person/employee'
import { fetchPreviewBlob, fileErrorMessage, uploadFile } from '@/api/common/file'
import { DEFAULT_MAX_FILE_SIZE, validateFile } from '@/utils/file/fileValidation'
import BoryFilePreviewDialog from '@/components/BoryFile/FilePreviewDialog/index.vue'
import type { EmployeeCategory, EmployeeSaveDTO, EmployeeVo, Extension } from '@/types/api/hrm'

const emit = defineEmits<{ (e: 'saved'): void }>()

const {
  hrm_id_type,
  hrm_marital_status,
  hrm_ethnicity,
  hrm_household_type,
  hrm_education_level
} = useDict('hrm_id_type', 'hrm_marital_status', 'hrm_ethnicity', 'hrm_household_type', 'hrm_education_level')

const PERSON_CATEGORIES: Array<{ value: EmployeeCategory; label: string }> = [
  { value: 'EMPLOYEE', label: '正式工' },
  { value: 'LABOR', label: '劳务工' },
  { value: 'CONTRACT', label: '合约工' },
  { value: 'MOM', label: '宝妈' }
]
const GENDERS = [
  { value: 'MALE', label: '男' },
  { value: 'FEMALE', label: '女' },
  { value: 'OTHER', label: '其他' }
]
const EMPLOYEE_STATUSES = [
  { value: 'ACTIVE', label: '在职' },
  { value: 'INACTIVE', label: '离职' }
]

const PHOTO_ACCEPT = ['.jpg', '.jpeg', '.png', '.webp']
const PHOTO_ACCEPT_ATTR = PHOTO_ACCEPT.join(',')
const PHOTO_BUSINESS_TYPE = 'HRM_EMPLOYEE'
const PHOTO_ATTACHMENT_TYPE = 'EMPLOYEE_PHOTO'
const PHOTO_MAX_SIZE = DEFAULT_MAX_FILE_SIZE

interface EmployeeFormState {
  naturalNo: string
  employeeName: string
  nameEn: string
  personCategory: EmployeeCategory
  gender: string | null
  birthday: string | null
  employeeStatus: 'ACTIVE' | 'INACTIVE'
  mobile: string
  email: string
  photoAttachmentId: string | null
  idType: string
  idNo: string
  nationality: string
  remark: string
  idExpireDate: string | null
  maritalStatus: string
  lunarBirthDate: string | null
  ethnicity: string
  politicalStatus: string
  nativePlace: string
  householdType: string
  householdAddress: string
  postalCode: string
  residencePostalCode: string
  address: string
  officePhone: string
  homePhone: string
  enterDate: string | null
  residenceExpireDate: string | null
  healthStatus: string
  diseaseHistory: string
  personalityTraits: string
  characterTest: string
  interest: string
  hobbies: string
  educationLevel: string
  graduateSchool: string
  major: string
  emergencyContact: string
  emergencyPhone: string
  bankName: string
  bankAccountEncrypted: string
  extensionRemark: string
}

function emptyForm(): EmployeeFormState {
  return {
    naturalNo: '',
    employeeName: '',
    nameEn: '',
    personCategory: 'EMPLOYEE',
    gender: null,
    birthday: null,
    employeeStatus: 'ACTIVE',
    mobile: '',
    email: '',
    photoAttachmentId: null,
    idType: '',
    idNo: '',
    nationality: '',
    remark: '',
    idExpireDate: null,
    maritalStatus: '',
    lunarBirthDate: null,
    ethnicity: '',
    politicalStatus: '',
    nativePlace: '',
    householdType: '',
    householdAddress: '',
    postalCode: '',
    residencePostalCode: '',
    address: '',
    officePhone: '',
    homePhone: '',
    enterDate: null,
    residenceExpireDate: null,
    healthStatus: '',
    diseaseHistory: '',
    personalityTraits: '',
    characterTest: '',
    interest: '',
    hobbies: '',
    educationLevel: '',
    graduateSchool: '',
    major: '',
    emergencyContact: '',
    emergencyPhone: '',
    bankName: '',
    bankAccountEncrypted: '',
    extensionRemark: ''
  }
}

const visible = ref(false)
const loading = ref(false)
const submitting = ref(false)
const isEdit = ref(false)
const employeeId = ref('')
const employeeCode = ref('')
const existingIdNoMasked = ref<string | null>(null)
const existingBankMasked = ref<string | null>(null)
const formRef = ref<FormInstance>()
const form = reactive<EmployeeFormState>(emptyForm())

/* ==================== 照片上传/预览 ==================== */

const photoInputRef = ref<HTMLInputElement | null>(null)
const photoUploading = ref(false)
const photoUploadProgress = ref(0)
/** 已提交给表单的当前照片预览（已有照片 blob 或刚上传成功的本地 blob） */
const photoPreviewUrl = ref('')
/** 上传中的本地临时预览 */
const photoLocalPreviewUrl = ref('')
const photoPreviewVisible = ref(false)
let photoUploadSeq = 0
let photoLoadSeq = 0

const photoDisplayUrl = computed(() => photoLocalPreviewUrl.value || photoPreviewUrl.value)
const hasPhoto = computed(() => Boolean(form.photoAttachmentId || photoDisplayUrl.value))
const photoDialogLocalUrl = computed(() => photoDisplayUrl.value || undefined)
const photoDialogFileId = computed(() =>
  photoDisplayUrl.value ? undefined : form.photoAttachmentId || undefined
)

let detailSeq = 0

const dialogTitle = computed(() => (isEdit.value ? '编辑员工' : '新增员工'))

const idTypeOptions = computed<Array<{ value: string; label: string }>>(() => {
  const options: Array<{ value: string; label: string }> = hrm_id_type.value.map(
    (item: { label: string; value: string }) => ({
      value: item.value,
      label: item.label
    })
  )
  if (form.idType && !options.some((item: { value: string }) => item.value === form.idType)) {
    options.push({ value: form.idType, label: form.idType })
  }
  return options
})

function toDictOptions(
  dict: Array<{ label: string; value: string }>,
  current: string
): Array<{ value: string; label: string }> {
  const options = (dict || []).map((item) => ({ value: item.value, label: item.label }))
  if (current && !options.some((item) => item.value === current)) {
    options.push({ value: current, label: current })
  }
  return options
}

const maritalStatusOptions = computed(() => toDictOptions(hrm_marital_status.value, form.maritalStatus))
const ethnicityOptions = computed(() => toDictOptions(hrm_ethnicity.value, form.ethnicity))
const householdTypeOptions = computed(() => toDictOptions(hrm_household_type.value, form.householdType))
const educationLevelOptions = computed(() => toDictOptions(hrm_education_level.value, form.educationLevel))

const idNoPlaceholder = computed(() => {
  if (isEdit.value && existingIdNoMasked.value) return `当前：${existingIdNoMasked.value}，留空表示不修改`
  return isEdit.value ? '留空表示不修改证件信息' : '请输入证件号'
})

const idNoHint = computed(() =>
  isEdit.value && existingIdNoMasked.value
    ? '已登记证件号，留空表示沿用原值；输入新值将整体覆盖并更新校验值。'
    : '证件号由服务端加密存储，列表与详情仅展示掩码。'
)

const bankAccountPlaceholder = computed(() => {
  if (isEdit.value && existingBankMasked.value) return `当前：${existingBankMasked.value}，留空表示不修改`
  return '请输入银行账号（选填）'
})

const bankAccountHint = computed(() =>
  isEdit.value && existingBankMasked.value
    ? '已登记银行账号，留空表示沿用原账号；输入新值将整体覆盖。'
    : '银行账号随员工档案保存，列表与详情仅展示掩码。'
)

const rules: FormRules = {
  naturalNo: [{ max: 64, message: '自然编号长度不能超过64个字符', trigger: 'blur' }],
  employeeName: [
    { required: true, message: '姓名不能为空', trigger: 'blur' },
    { max: 100, message: '姓名长度不能超过100个字符', trigger: 'blur' }
  ],
  nameEn: [{ max: 100, message: '英文姓名长度不能超过100个字符', trigger: 'blur' }],
  personCategory: [{ required: true, message: '人员类别不能为空', trigger: 'change' }],
  employeeStatus: [{ required: true, message: '员工状态不能为空', trigger: 'change' }],
  gender: [{ max: 20, message: '性别长度不能超过20个字符', trigger: 'change' }],
  mobile: [{ max: 30, message: '手机号长度不能超过30个字符', trigger: 'blur' }],
  email: [
    { type: 'email', message: '邮箱格式不正确', trigger: 'blur' },
    { max: 100, message: '邮箱长度不能超过100个字符', trigger: 'blur' }
  ],
  remark: [{ max: 1000, message: '备注长度不能超过1000个字符', trigger: 'blur' }],
  idType: [{ max: 20, message: '证件类型长度不能超过20个字符', trigger: 'change' }],
  idNo: [{ max: 512, message: '证件号长度不能超过512个字符', trigger: 'blur' }],
  idExpireDate: [],
  nationality: [{ max: 50, message: '国籍长度不能超过50个字符', trigger: 'blur' }],
  maritalStatus: [{ max: 20, message: '婚姻状态长度不能超过20个字符', trigger: 'change' }],
  lunarBirthDate: [],
  ethnicity: [{ max: 50, message: '民族长度不能超过50个字符', trigger: 'change' }],
  politicalStatus: [{ max: 30, message: '政治面貌长度不能超过30个字符', trigger: 'blur' }],
  nativePlace: [{ max: 200, message: '籍贯长度不能超过200个字符', trigger: 'blur' }],
  householdType: [{ max: 20, message: '户口性质长度不能超过20个字符', trigger: 'change' }],
  householdAddress: [{ max: 500, message: '户籍所在地长度不能超过500个字符', trigger: 'blur' }],
  postalCode: [{ max: 20, message: '邮政编码长度不能超过20个字符', trigger: 'blur' }],
  residencePostalCode: [{ max: 20, message: '现住址邮编长度不能超过20个字符', trigger: 'blur' }],
  address: [{ max: 500, message: '住址长度不能超过500个字符', trigger: 'blur' }],
  officePhone: [{ max: 30, message: '办公电话长度不能超过30个字符', trigger: 'blur' }],
  homePhone: [{ max: 30, message: '住宅电话长度不能超过30个字符', trigger: 'blur' }],
  enterDate: [],
  residenceExpireDate: [],
  healthStatus: [{ max: 50, message: '健康状况长度不能超过50个字符', trigger: 'blur' }],
  diseaseHistory: [{ max: 5000, message: '既往病史长度不能超过5000个字符', trigger: 'blur' }],
  personalityTraits: [{ max: 5000, message: '个性特征长度不能超过5000个字符', trigger: 'blur' }],
  characterTest: [{ max: 500, message: '性格测评记录长度不能超过500个字符', trigger: 'blur' }],
  interest: [{ max: 5000, message: '兴趣爱好长度不能超过5000个字符', trigger: 'blur' }],
  hobbies: [{ max: 5000, message: '兴趣爱好补充长度不能超过5000个字符', trigger: 'blur' }],
  educationLevel: [{ max: 30, message: '学历长度不能超过30个字符', trigger: 'change' }],
  graduateSchool: [{ max: 200, message: '毕业院校长度不能超过200个字符', trigger: 'blur' }],
  major: [{ max: 100, message: '专业长度不能超过100个字符', trigger: 'blur' }],
  emergencyContact: [{ max: 100, message: '紧急联系人长度不能超过100个字符', trigger: 'blur' }],
  emergencyPhone: [{ max: 30, message: '紧急联系电话长度不能超过30个字符', trigger: 'blur' }],
  bankName: [{ max: 100, message: '开户银行长度不能超过100个字符', trigger: 'blur' }],
  bankAccountEncrypted: [{ max: 512, message: '银行账号长度不能超过512个字符', trigger: 'blur' }],
  extensionRemark: [{ max: 500, message: '扩展备注长度不能超过500个字符', trigger: 'blur' }]
}

function trimToNull(value: string): string | null {
  const text = String(value ?? '').trim()
  return text === '' ? null : text
}

function revokeUrl(url: string): void {
  if (url) URL.revokeObjectURL(url)
}

function clearPhotoPreviews(): void {
  photoLoadSeq++
  revokeUrl(photoPreviewUrl.value)
  photoPreviewUrl.value = ''
  revokeUrl(photoLocalPreviewUrl.value)
  photoLocalPreviewUrl.value = ''
}

function resetPhotoState(): void {
  photoUploadSeq++
  photoUploading.value = false
  photoUploadProgress.value = 0
  photoPreviewVisible.value = false
  clearPhotoPreviews()
}

function resetForm(): void {
  Object.assign(form, emptyForm())
  employeeId.value = ''
  employeeCode.value = ''
  existingIdNoMasked.value = null
  existingBankMasked.value = null
  loading.value = false
  submitting.value = false
  resetPhotoState()
  formRef.value?.clearValidate()
}

function openCreate(): void {
  detailSeq++
  isEdit.value = false
  resetForm()
  visible.value = true
  nextTick(() => formRef.value?.clearValidate())
}

function openEdit(id: string): void {
  if (!id) {
    ElMessage.warning('缺少员工ID，无法编辑')
    return
  }
  const seq = ++detailSeq
  isEdit.value = true
  resetForm()
  employeeId.value = id
  visible.value = true
  loading.value = true
  getEmployee(id)
    .then((res) => {
      if (seq !== detailSeq) return
      applyEmployee(res.data)
      nextTick(() => formRef.value?.clearValidate())
    })
    .catch(() => {
      if (seq === detailSeq) {
        visible.value = false
      }
    })
    .finally(() => {
      if (seq === detailSeq) {
        loading.value = false
      }
    })
}

function isEmployeeCategory(value: unknown): value is EmployeeCategory {
  return PERSON_CATEGORIES.some((item) => item.value === value)
}

function applyEmployee(employee: EmployeeVo | null | undefined): void {
  if (!employee) return
  employeeCode.value = employee.code || ''
  form.naturalNo = employee.naturalNo || ''
  form.employeeName = employee.employeeName || ''
  form.nameEn = employee.nameEn || ''
  form.personCategory = isEmployeeCategory(employee.personCategory) ? employee.personCategory : 'EMPLOYEE'
  form.gender = employee.gender || null
  form.birthday = employee.birthday || null
  form.employeeStatus = employee.employeeStatus === 'INACTIVE' ? 'INACTIVE' : 'ACTIVE'
  form.mobile = employee.mobile || ''
  form.email = employee.email || ''
  form.photoAttachmentId = employee.photoAttachmentId ? String(employee.photoAttachmentId) : null
  if (form.photoAttachmentId) {
    loadExistingPhoto(form.photoAttachmentId)
  }
  form.idType = employee.idType || ''
  form.idNo = ''
  form.nationality = employee.nationality || ''
  form.remark = employee.remark || ''
  applyExtension(employee.extension || null, employee.idNoMasked)
}

function applyExtension(extension: Extension | null | undefined, fallbackIdNoMasked?: string | null): void {
  existingIdNoMasked.value = extension?.idNoMasked || fallbackIdNoMasked || null
  existingBankMasked.value = extension?.bankAccountMasked || null
  form.idType = extension?.idType ?? form.idType
  form.idNo = ''
  form.nationality = extension?.nationality ?? form.nationality
  form.idExpireDate = extension?.idExpireDate || null
  form.maritalStatus = extension?.maritalStatus || ''
  form.lunarBirthDate = extension?.lunarBirthDate || null
  form.ethnicity = extension?.ethnicity || ''
  form.politicalStatus = extension?.politicalStatus || ''
  form.nativePlace = extension?.nativePlace || ''
  form.householdType = extension?.householdType || ''
  form.householdAddress = extension?.householdAddress || ''
  form.postalCode = extension?.postalCode || ''
  form.residencePostalCode = extension?.residencePostalCode || ''
  form.address = extension?.address || ''
  form.officePhone = extension?.officePhone || ''
  form.homePhone = extension?.homePhone || ''
  form.enterDate = extension?.enterDate || null
  form.residenceExpireDate = extension?.residenceExpireDate || null
  form.healthStatus = extension?.healthStatus || ''
  form.diseaseHistory = extension?.diseaseHistory || ''
  form.personalityTraits = extension?.personalityTraits || ''
  form.characterTest = extension?.characterTest || ''
  form.interest = extension?.interest || ''
  form.hobbies = extension?.hobbies || ''
  form.educationLevel = extension?.educationLevel || ''
  form.graduateSchool = extension?.graduateSchool || ''
  form.major = extension?.major || ''
  form.emergencyContact = extension?.emergencyContact || ''
  form.emergencyPhone = extension?.emergencyPhone || ''
  form.bankName = extension?.bankName || ''
  // 编辑时不回显既有银行账号/证件号明文：留空沿用原值，输入新值则覆盖
  form.bankAccountEncrypted = ''
  form.extensionRemark = extension?.remark || ''
}

function loadExistingPhoto(fileId: string): void {
  const seq = ++photoLoadSeq
  fetchPreviewBlob(fileId)
    .then((blob) => {
      if (seq !== photoLoadSeq) return
      const url = URL.createObjectURL(blob)
      revokeUrl(photoPreviewUrl.value)
      photoPreviewUrl.value = url
    })
    .catch(() => {
      // 预览加载失败保持占位，可通过预览弹窗重试
    })
}

function openPhotoPicker(): void {
  if (photoUploading.value || loading.value) return
  photoInputRef.value?.click()
}

function handlePhotoInputChange(event: Event): void {
  const input = event.target as HTMLInputElement | null
  const file = input?.files?.[0]
  if (input) input.value = ''
  if (!file) return
  const message = validateFile(file, { accept: PHOTO_ACCEPT, maxFileSize: PHOTO_MAX_SIZE })
  if (message) {
    ElMessage.warning(message)
    return
  }
  uploadPhoto(file)
}

function uploadPhoto(file: File): void {
  const seq = ++photoUploadSeq
  revokeUrl(photoLocalPreviewUrl.value)
  const localUrl = URL.createObjectURL(file)
  photoLocalPreviewUrl.value = localUrl
  photoUploading.value = true
  photoUploadProgress.value = 0
  uploadFile(file, {
    businessType: PHOTO_BUSINESS_TYPE,
    attachmentType: PHOTO_ATTACHMENT_TYPE,
    onProgress: (percent: number) => {
      if (seq === photoUploadSeq) photoUploadProgress.value = percent
    }
  })
    .then((result) => {
      if (seq !== photoUploadSeq) return
      const fileId = result.fileId ? String(result.fileId) : ''
      if (!fileId) throw new Error('上传结果缺少文件ID')
      photoLoadSeq++
      photoLocalPreviewUrl.value = ''
      revokeUrl(photoPreviewUrl.value)
      photoPreviewUrl.value = localUrl
      form.photoAttachmentId = fileId
      ElMessage.success('照片已上传，保存后生效')
    })
    .catch((error: unknown) => {
      if (seq !== photoUploadSeq) return
      revokeUrl(photoLocalPreviewUrl.value)
      photoLocalPreviewUrl.value = ''
      ElMessage.error(fileErrorMessage(error, '照片上传失败'))
    })
    .finally(() => {
      if (seq === photoUploadSeq) {
        photoUploading.value = false
        photoUploadProgress.value = 0
      }
    })
}

function removePhoto(): void {
  if (photoUploading.value) return
  clearPhotoPreviews()
  form.photoAttachmentId = null
}

function openPhotoPreview(): void {
  if (!hasPhoto.value) return
  photoPreviewVisible.value = true
}

function buildPayload(): EmployeeSaveDTO {
  const payload: EmployeeSaveDTO = {
    id: isEdit.value ? employeeId.value : undefined,
    // 修改时传空串（后端 blankToNull）用于清空自然编号；传 null 表示保留原值
    naturalNo: form.naturalNo.trim(),
    employeeName: form.employeeName.trim(),
    nameEn: trimToNull(form.nameEn),
    personCategory: form.personCategory,
    gender: form.gender || null,
    birthday: form.birthday || null,
    employeeStatus: form.employeeStatus,
    mobile: trimToNull(form.mobile),
    email: trimToNull(form.email),
    idType: trimToNull(form.idType),
    idNo: trimToNull(form.idNo),
    nationality: trimToNull(form.nationality),
    photoAttachmentId: form.photoAttachmentId || null,
    remark: trimToNull(form.remark),
    extension: {
      idType: trimToNull(form.idType),
      idNo: trimToNull(form.idNo),
      idExpireDate: form.idExpireDate || null,
      nationality: trimToNull(form.nationality),
      maritalStatus: trimToNull(form.maritalStatus),
      lunarBirthDate: form.lunarBirthDate || null,
      ethnicity: trimToNull(form.ethnicity),
      politicalStatus: trimToNull(form.politicalStatus),
      nativePlace: trimToNull(form.nativePlace),
      householdType: trimToNull(form.householdType),
      householdAddress: trimToNull(form.householdAddress),
      postalCode: trimToNull(form.postalCode),
      residencePostalCode: trimToNull(form.residencePostalCode),
      address: trimToNull(form.address),
      officePhone: trimToNull(form.officePhone),
      homePhone: trimToNull(form.homePhone),
      enterDate: form.enterDate || null,
      residenceExpireDate: form.residenceExpireDate || null,
      healthStatus: trimToNull(form.healthStatus),
      diseaseHistory: trimToNull(form.diseaseHistory),
      personalityTraits: trimToNull(form.personalityTraits),
      characterTest: trimToNull(form.characterTest),
      interest: trimToNull(form.interest),
      hobbies: trimToNull(form.hobbies),
      educationLevel: trimToNull(form.educationLevel),
      graduateSchool: trimToNull(form.graduateSchool),
      major: trimToNull(form.major),
      emergencyContact: trimToNull(form.emergencyContact),
      emergencyPhone: trimToNull(form.emergencyPhone),
      bankAccountEncrypted: trimToNull(form.bankAccountEncrypted),
      bankName: trimToNull(form.bankName),
      remark: trimToNull(form.extensionRemark)
    }
  }
  return payload
}

function submitValidated(): void {
  submitting.value = true
  const payload = buildPayload()
  const request = isEdit.value ? updateEmployee(payload) : addEmployee(payload)
  request
    .then(() => {
      ElMessage.success(isEdit.value ? '员工已更新' : '员工已新增')
      visible.value = false
      emit('saved')
    })
    .catch(() => {})
    .finally(() => {
      submitting.value = false
    })
}

function submitForm(): void {
  if (submitting.value || loading.value || photoUploading.value) return
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    submitValidated()
  })
}

watch(visible, (value: boolean) => {
  if (!value) {
    detailSeq++
    resetPhotoState()
  }
})

onBeforeUnmount(() => {
  photoUploadSeq++
  detailSeq++
  clearPhotoPreviews()
})

defineExpose({ openCreate, openEdit })
</script>

<template>
  <el-drawer
    v-model="visible"
    :title="dialogTitle"
    size="920px"
    destroy-on-close
    :close-on-click-modal="false"
    append-to-body
  >
    <el-form
      ref="formRef"
      :model="form"
      :rules="rules"
      v-loading="loading"
      label-width="110px"
      scroll-to-error
    >
      <el-divider content-position="left">基本信息</el-divider>
      <el-row :gutter="16">
        <el-col :span="24">
          <el-form-item label="照片">
            <div class="photo-field">
              <div
                class="photo-box"
                :class="{ 'is-clickable': hasPhoto && !photoUploading }"
                @click="openPhotoPreview"
              >
                <img v-if="photoDisplayUrl" class="photo-img" :src="photoDisplayUrl" alt="员工照片" />
                <div v-else class="photo-empty">
                  <el-icon :size="30"><Picture /></el-icon>
                  <span>暂无照片</span>
                </div>
                <div v-if="photoUploading" class="photo-uploading-mask">上传中...</div>
              </div>
              <div class="photo-actions">
                <div class="photo-buttons">
                  <el-button
                    size="small"
                    type="primary"
                    plain
                    icon="Upload"
                    :disabled="photoUploading || loading"
                    @click="openPhotoPicker"
                  >
                    {{ hasPhoto ? '更换照片' : '上传照片' }}
                  </el-button>
                  <el-button
                    v-if="hasPhoto"
                    size="small"
                    plain
                    icon="ZoomIn"
                    :disabled="!hasPhoto || loading"
                    @click="openPhotoPreview"
                  >
                    预览
                  </el-button>
                  <el-button
                    v-if="hasPhoto"
                    size="small"
                    plain
                    type="danger"
                    :disabled="photoUploading || loading"
                    @click="removePhoto"
                  >
                    移除
                  </el-button>
                </div>
                <el-progress
                  v-if="photoUploading"
                  class="photo-progress"
                  :percentage="photoUploadProgress"
                  :stroke-width="4"
                />
                <p class="field-hint">支持 JPG / JPEG / PNG / WebP，单张不超过 20 MB；上传后需保存员工生效。</p>
              </div>
              <input
                ref="photoInputRef"
                class="photo-input"
                type="file"
                :accept="PHOTO_ACCEPT_ATTR"
                @change="handlePhotoInputChange"
              />
            </div>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="工号">
            <el-input
              :model-value="isEdit ? employeeCode : ''"
              :placeholder="isEdit ? '-' : '保存后按人员类别自动生成（前缀+年月+3位流水）'"
              disabled
            />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="姓名" prop="employeeName">
            <el-input v-model="form.employeeName" placeholder="请输入姓名" maxlength="100" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="英文姓名" prop="nameEn">
            <el-input v-model="form.nameEn" placeholder="请输入英文姓名" maxlength="100" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="自然编号" prop="naturalNo">
            <el-input v-model="form.naturalNo" placeholder="全局唯一对账编号（选填）" maxlength="64" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="人员类别" prop="personCategory">
            <el-radio-group v-model="form.personCategory" :disabled="isEdit">
              <el-radio v-for="item in PERSON_CATEGORIES" :key="item.value" :value="item.value">
                {{ item.label }}
              </el-radio>
            </el-radio-group>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="员工状态" prop="employeeStatus">
            <el-radio-group v-model="form.employeeStatus">
              <el-radio v-for="item in EMPLOYEE_STATUSES" :key="item.value" :value="item.value">
                {{ item.label }}
              </el-radio>
            </el-radio-group>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="性别" prop="gender">
            <el-select v-model="form.gender" placeholder="请选择" clearable style="width: 100%">
              <el-option v-for="item in GENDERS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="出生日期">
            <el-date-picker
              v-model="form.birthday"
              type="date"
              placeholder="请选择出生日期"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="手机号" prop="mobile">
            <el-input v-model="form.mobile" placeholder="请输入手机号" maxlength="30" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="邮箱" prop="email">
            <el-input v-model="form.email" placeholder="请输入邮箱" maxlength="100" />
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="备注" prop="remark">
            <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="请输入备注" maxlength="1000" show-word-limit />
          </el-form-item>
        </el-col>
      </el-row>

      <el-divider content-position="left">扩展信息 · 身份与户籍</el-divider>
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="证件类型" prop="idType">
            <el-select v-model="form.idType" placeholder="请选择证件类型" clearable filterable style="width: 100%">
              <el-option v-for="item in idTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="证件号" prop="idNo">
            <el-input
              v-model="form.idNo"
              :placeholder="idNoPlaceholder"
              maxlength="512"
              show-password
              autocomplete="off"
            />
            <p class="field-hint">{{ idNoHint }}</p>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="证件有效期">
            <el-date-picker
              v-model="form.idExpireDate"
              type="date"
              placeholder="请选择证件有效期"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="国籍" prop="nationality">
            <el-input v-model="form.nationality" placeholder="请输入国籍" maxlength="50" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="婚姻状态" prop="maritalStatus">
            <el-select v-model="form.maritalStatus" placeholder="请选择婚姻状态" clearable filterable style="width: 100%">
              <el-option v-for="item in maritalStatusOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="阴历生日">
            <el-date-picker
              v-model="form.lunarBirthDate"
              type="date"
              placeholder="请选择阴历生日"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="民族" prop="ethnicity">
            <el-select v-model="form.ethnicity" placeholder="请选择民族" clearable filterable style="width: 100%">
              <el-option v-for="item in ethnicityOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="政治面貌" prop="politicalStatus">
            <el-input v-model="form.politicalStatus" placeholder="请输入政治面貌" maxlength="30" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="籍贯" prop="nativePlace">
            <el-input v-model="form.nativePlace" placeholder="请输入籍贯" maxlength="200" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="户口性质" prop="householdType">
            <el-select v-model="form.householdType" placeholder="请选择户口性质" clearable filterable style="width: 100%">
              <el-option v-for="item in householdTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="户籍所在地" prop="householdAddress">
            <el-input v-model="form.householdAddress" placeholder="请输入户籍所在地" maxlength="500" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="邮政编码" prop="postalCode">
            <el-input v-model="form.postalCode" placeholder="请输入邮政编码" maxlength="20" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="现住址邮编" prop="residencePostalCode">
            <el-input v-model="form.residencePostalCode" placeholder="请输入现住址邮编" maxlength="20" />
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="住址" prop="address">
            <el-input v-model="form.address" placeholder="请输入现住址" maxlength="500" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="办公电话" prop="officePhone">
            <el-input v-model="form.officePhone" placeholder="请输入办公电话" maxlength="30" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="住宅电话" prop="homePhone">
            <el-input v-model="form.homePhone" placeholder="请输入住宅电话" maxlength="30" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="入境日期">
            <el-date-picker
              v-model="form.enterDate"
              type="date"
              placeholder="请选择入境日期"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="居留证到期日">
            <el-date-picker
              v-model="form.residenceExpireDate"
              type="date"
              placeholder="请选择居留证到期日"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </el-form-item>
        </el-col>
      </el-row>

      <el-divider content-position="left">扩展信息 · 教育与健康</el-divider>
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="学历" prop="educationLevel">
            <el-select v-model="form.educationLevel" placeholder="请选择学历" clearable filterable style="width: 100%">
              <el-option v-for="item in educationLevelOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="毕业院校" prop="graduateSchool">
            <el-input v-model="form.graduateSchool" placeholder="请输入毕业院校" maxlength="200" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="专业" prop="major">
            <el-input v-model="form.major" placeholder="请输入专业" maxlength="100" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="健康状况" prop="healthStatus">
            <el-input v-model="form.healthStatus" placeholder="请输入健康状况" maxlength="50" />
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="既往病史" prop="diseaseHistory">
            <el-input
              v-model="form.diseaseHistory"
              type="textarea"
              :rows="2"
              placeholder="请输入既往病史"
              maxlength="5000"
              show-word-limit
            />
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="个性特征" prop="personalityTraits">
            <el-input
              v-model="form.personalityTraits"
              type="textarea"
              :rows="2"
              placeholder="请输入个性特征"
              maxlength="5000"
              show-word-limit
            />
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="性格测评记录" prop="characterTest">
            <el-input
              v-model="form.characterTest"
              type="textarea"
              :rows="2"
              placeholder="请输入性格测评记录"
              maxlength="500"
              show-word-limit
            />
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="兴趣爱好" prop="interest">
            <el-input
              v-model="form.interest"
              type="textarea"
              :rows="2"
              placeholder="请输入兴趣爱好"
              maxlength="5000"
              show-word-limit
            />
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="兴趣爱好补充" prop="hobbies">
            <el-input
              v-model="form.hobbies"
              type="textarea"
              :rows="2"
              placeholder="请输入兴趣爱好补充"
              maxlength="5000"
              show-word-limit
            />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="紧急联系人" prop="emergencyContact">
            <el-input v-model="form.emergencyContact" placeholder="请输入紧急联系人" maxlength="100" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="紧急联系电话" prop="emergencyPhone">
            <el-input v-model="form.emergencyPhone" placeholder="请输入紧急联系电话" maxlength="30" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="开户银行" prop="bankName">
            <el-input v-model="form.bankName" placeholder="请输入开户银行" maxlength="100" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="银行账号" prop="bankAccountEncrypted">
            <el-input
              v-model="form.bankAccountEncrypted"
              :placeholder="bankAccountPlaceholder"
              maxlength="512"
              show-password
              autocomplete="off"
            />
            <p class="field-hint">{{ bankAccountHint }}</p>
          </el-form-item>
        </el-col>
        <el-col :span="24">
          <el-form-item label="扩展备注" prop="extensionRemark">
            <el-input
              v-model="form.extensionRemark"
              type="textarea"
              :rows="2"
              placeholder="请输入扩展信息备注"
              maxlength="500"
              show-word-limit
            />
          </el-form-item>
        </el-col>
      </el-row>
    </el-form>

    <template #footer>
      <div class="drawer-footer">
        <el-button @click="visible = false">取消</el-button>
        <el-button
          type="primary"
          :loading="submitting"
          :disabled="loading || photoUploading"
          @click="submitForm"
        >
          保存
        </el-button>
      </div>
    </template>

    <BoryFilePreviewDialog
      v-model="photoPreviewVisible"
      :file-id="photoDialogFileId"
      :local-url="photoDialogLocalUrl"
      file-name="员工照片"
      mime-type="image/jpeg"
      :downloadable="false"
    />
  </el-drawer>
</template>

<style scoped>
.field-hint {
  margin: 4px 0 0;
  font-size: 12px;
  line-height: 18px;
  color: var(--el-text-color-secondary);
}

.drawer-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.photo-field {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  width: 100%;
}

.photo-box {
  position: relative;
  flex: 0 0 auto;
  width: 112px;
  height: 140px;
  border: 1px dashed var(--el-border-color);
  border-radius: 6px;
  background: var(--el-fill-color-lighter);
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}

.photo-box.is-clickable {
  cursor: pointer;
}

.photo-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.photo-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}

.photo-uploading-mask {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(255, 255, 255, 0.75);
  color: var(--el-color-primary);
  font-size: 12px;
}

.photo-actions {
  flex: 1 1 auto;
  min-width: 0;
}

.photo-buttons {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.photo-progress {
  margin-top: 10px;
  max-width: 320px;
}

.photo-input {
  display: none;
}
</style>
