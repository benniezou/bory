<script setup lang="ts" name="HrmEmployeeExtension">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * HRM 员工扩展信息（独立表 hr_employee_extension，一员工一行）
 *
 * - 员工新增/编辑与详情页已合并展示扩展信息；本页保留「选员工 -> 查看/维护」形态
 * - 后端扩展保存为全量覆盖语义：除证件号/银行账号留空保留原值外，
 *   其余字段留空即清空，因此编辑弹窗回填全部字段并整单提交
 * - 证件号/银行账号仅回显掩码，编辑时不回显明文
 */
import type { FormInstance, FormRules } from 'element-plus'
import type { Extension, ExtensionSaveDTO } from '@/types/api/hrm'
import { getEmployeeExtension, saveEmployeeExtension } from '@/api/hrm/person/extension'
import EmployeeSelect from '../../common/components/EmployeeSelect.vue'

const { proxy } = getCurrentInstance() as any

const selectedEmployeeId = ref<string | null>(null)
const record = ref<Extension | null>(null)
const loading = ref(false)
const searched = ref(false)

function loadExtension() {
  if (!selectedEmployeeId.value) {
    proxy.$modal.msgWarning('请先选择员工')
    return
  }
  loading.value = true
  getEmployeeExtension(selectedEmployeeId.value)
    .then((res) => {
      record.value = res.data || null
      searched.value = true
    })
    .finally(() => {
      loading.value = false
    })
}

function handleQuery() {
  loadExtension()
}

function handleReset() {
  selectedEmployeeId.value = null
  record.value = null
  searched.value = false
}

/* ==================== 编辑（全量字段提交，证件/银行留空保留原值） ==================== */

const dialogVisible = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const existingIdNoMasked = ref<string | null>(null)
const existingBankMasked = ref<string | null>(null)

interface ExtensionFormState {
  idType: string
  idNo: string
  idExpireDate: string | null
  nationality: string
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
  remark: string
}

function emptyForm(): ExtensionFormState {
  return {
    idType: '',
    idNo: '',
    idExpireDate: null,
    nationality: '',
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
    remark: ''
  }
}

const form = reactive<ExtensionFormState>(emptyForm())

const rules: FormRules = {
  idType: [{ max: 20, message: '证件类型长度不能超过20个字符', trigger: 'change' }],
  idNo: [{ max: 512, message: '证件号长度不能超过512个字符', trigger: 'blur' }],
  nationality: [{ max: 50, message: '国籍长度不能超过50个字符', trigger: 'blur' }],
  maritalStatus: [{ max: 20, message: '婚姻状态长度不能超过20个字符', trigger: 'blur' }],
  ethnicity: [{ max: 50, message: '民族长度不能超过50个字符', trigger: 'blur' }],
  politicalStatus: [{ max: 30, message: '政治面貌长度不能超过30个字符', trigger: 'blur' }],
  nativePlace: [{ max: 200, message: '籍贯长度不能超过200个字符', trigger: 'blur' }],
  householdType: [{ max: 20, message: '户口性质长度不能超过20个字符', trigger: 'blur' }],
  householdAddress: [{ max: 500, message: '户籍所在地长度不能超过500个字符', trigger: 'blur' }],
  postalCode: [{ max: 20, message: '邮政编码长度不能超过20个字符', trigger: 'blur' }],
  residencePostalCode: [{ max: 20, message: '现住址邮编长度不能超过20个字符', trigger: 'blur' }],
  address: [{ max: 500, message: '住址长度不能超过500个字符', trigger: 'blur' }],
  officePhone: [{ max: 30, message: '办公电话长度不能超过30个字符', trigger: 'blur' }],
  homePhone: [{ max: 30, message: '住宅电话长度不能超过30个字符', trigger: 'blur' }],
  healthStatus: [{ max: 50, message: '健康状况长度不能超过50个字符', trigger: 'blur' }],
  diseaseHistory: [{ max: 5000, message: '既往病史长度不能超过5000个字符', trigger: 'blur' }],
  personalityTraits: [{ max: 5000, message: '个性特征长度不能超过5000个字符', trigger: 'blur' }],
  characterTest: [{ max: 500, message: '性格测评记录长度不能超过500个字符', trigger: 'blur' }],
  interest: [{ max: 5000, message: '兴趣爱好长度不能超过5000个字符', trigger: 'blur' }],
  hobbies: [{ max: 5000, message: '兴趣爱好补充长度不能超过5000个字符', trigger: 'blur' }],
  educationLevel: [{ max: 30, message: '学历长度不能超过30个字符', trigger: 'blur' }],
  graduateSchool: [{ max: 200, message: '毕业院校长度不能超过200个字符', trigger: 'blur' }],
  major: [{ max: 100, message: '专业长度不能超过100个字符', trigger: 'blur' }],
  emergencyContact: [{ max: 100, message: '紧急联系人长度不能超过100个字符', trigger: 'blur' }],
  emergencyPhone: [{ max: 30, message: '紧急联系电话长度不能超过30个字符', trigger: 'blur' }],
  bankName: [{ max: 100, message: '开户银行长度不能超过100个字符', trigger: 'blur' }],
  bankAccountEncrypted: [{ max: 512, message: '银行账号长度不能超过512个字符', trigger: 'blur' }],
  remark: [{ max: 500, message: '备注长度不能超过500个字符', trigger: 'blur' }]
}

const idNoPlaceholder = computed(() =>
  existingIdNoMasked.value ? `当前：${existingIdNoMasked.value}，留空表示不修改` : '请输入证件号（选填）'
)
const idNoHint = computed(() =>
  existingIdNoMasked.value
    ? '已登记证件号，留空表示沿用原值；输入新值将整体覆盖并更新校验值。'
    : '证件号由服务端加密存储，仅展示掩码。'
)
const bankPlaceholder = computed(() =>
  existingBankMasked.value ? `当前：${existingBankMasked.value}，留空表示不修改` : '请输入银行账号（选填）'
)
const bankHint = computed(() =>
  existingBankMasked.value
    ? '已登记银行账号，留空表示沿用原账号；输入新值将整体覆盖。'
    : '银行账号仅展示掩码，编辑时不回显明文。'
)

function trimToNull(value: string): string | null {
  const text = String(value ?? '').trim()
  return text === '' ? null : text
}

function openEdit() {
  if (!selectedEmployeeId.value) return
  const data = record.value
  Object.assign(form, emptyForm())
  existingIdNoMasked.value = data?.idNoMasked || null
  existingBankMasked.value = data?.bankAccountMasked || null
  form.idType = data?.idType || ''
  form.idExpireDate = data?.idExpireDate || null
  form.nationality = data?.nationality || ''
  form.maritalStatus = data?.maritalStatus || ''
  form.lunarBirthDate = data?.lunarBirthDate || null
  form.ethnicity = data?.ethnicity || ''
  form.politicalStatus = data?.politicalStatus || ''
  form.nativePlace = data?.nativePlace || ''
  form.householdType = data?.householdType || ''
  form.householdAddress = data?.householdAddress || ''
  form.postalCode = data?.postalCode || ''
  form.residencePostalCode = data?.residencePostalCode || ''
  form.address = data?.address || ''
  form.officePhone = data?.officePhone || ''
  form.homePhone = data?.homePhone || ''
  form.enterDate = data?.enterDate || null
  form.residenceExpireDate = data?.residenceExpireDate || null
  form.healthStatus = data?.healthStatus || ''
  form.diseaseHistory = data?.diseaseHistory || ''
  form.personalityTraits = data?.personalityTraits || ''
  form.characterTest = data?.characterTest || ''
  form.interest = data?.interest || ''
  form.hobbies = data?.hobbies || ''
  form.educationLevel = data?.educationLevel || ''
  form.graduateSchool = data?.graduateSchool || ''
  form.major = data?.major || ''
  form.emergencyContact = data?.emergencyContact || ''
  form.emergencyPhone = data?.emergencyPhone || ''
  form.bankName = data?.bankName || ''
  form.remark = data?.remark || ''
  // 证件号/银行账号不回显明文：留空保持原值，输入新值覆盖
  form.idNo = ''
  form.bankAccountEncrypted = ''
  dialogVisible.value = true
}

function buildPayload(): ExtensionSaveDTO {
  return {
    employeeId: selectedEmployeeId.value as string,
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
    remark: trimToNull(form.remark)
  }
}

function submitForm() {
  formRef.value?.validate((valid: boolean) => {
    if (!valid) return
    submitting.value = true
    saveEmployeeExtension(buildPayload())
      .then(() => {
        proxy.$modal.msgSuccess('扩展信息已保存')
        dialogVisible.value = false
        loadExtension()
      })
      .finally(() => (submitting.value = false))
  })
}
</script>

<template>
  <div class="app-container">
    <el-card shadow="never">
      <el-form :inline="true">
        <el-form-item label="员工" required>
          <div style="width: 240px">
            <EmployeeSelect v-model="selectedEmployeeId" placeholder="搜索并选择员工" />
          </div>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" icon="Search" :loading="loading" @click="handleQuery">查询</el-button>
          <el-button icon="Refresh" @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>

      <el-alert
        type="info"
        :closable="false"
        show-icon
        class="mb8"
        title="扩展信息独立存储于 hr_employee_extension；员工新增/修改与详情页已合并展示，本页为按员工查询与全字段维护入口"
      />

      <el-row :gutter="10" class="mb8" v-if="selectedEmployeeId">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Edit" v-hasPermi="['hrm:employee-extension:edit']" @click="openEdit">
            {{ record ? '编辑扩展信息' : '登记扩展信息' }}
          </el-button>
        </el-col>
      </el-row>

      <el-empty v-if="searched && !record" description="该员工尚未登记扩展信息" />
      <el-descriptions v-else-if="record" :column="3" border size="small">
        <el-descriptions-item label="证件类型">{{ record.idType || '-' }}</el-descriptions-item>
        <el-descriptions-item label="证件号（掩码）">{{ record.idNoMasked || '-' }}</el-descriptions-item>
        <el-descriptions-item label="证件有效期">{{ record.idExpireDate || '-' }}</el-descriptions-item>
        <el-descriptions-item label="国籍">{{ record.nationality || '-' }}</el-descriptions-item>
        <el-descriptions-item label="婚姻状态">{{ record.maritalStatus || '-' }}</el-descriptions-item>
        <el-descriptions-item label="阴历生日">{{ record.lunarBirthDate || '-' }}</el-descriptions-item>
        <el-descriptions-item label="民族">{{ record.ethnicity || '-' }}</el-descriptions-item>
        <el-descriptions-item label="政治面貌">{{ record.politicalStatus || '-' }}</el-descriptions-item>
        <el-descriptions-item label="籍贯">{{ record.nativePlace || '-' }}</el-descriptions-item>
        <el-descriptions-item label="户口性质">{{ record.householdType || '-' }}</el-descriptions-item>
        <el-descriptions-item label="户籍所在地" :span="2">{{ record.householdAddress || '-' }}</el-descriptions-item>
        <el-descriptions-item label="邮政编码">{{ record.postalCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="现住址邮编">{{ record.residencePostalCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="住址">{{ record.address || '-' }}</el-descriptions-item>
        <el-descriptions-item label="办公电话">{{ record.officePhone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="住宅电话">{{ record.homePhone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="入境日期">{{ record.enterDate || '-' }}</el-descriptions-item>
        <el-descriptions-item label="居留证到期日">{{ record.residenceExpireDate || '-' }}</el-descriptions-item>
        <el-descriptions-item label="学历">{{ record.educationLevel || '-' }}</el-descriptions-item>
        <el-descriptions-item label="毕业院校">{{ record.graduateSchool || '-' }}</el-descriptions-item>
        <el-descriptions-item label="专业">{{ record.major || '-' }}</el-descriptions-item>
        <el-descriptions-item label="紧急联系人">{{ record.emergencyContact || '-' }}</el-descriptions-item>
        <el-descriptions-item label="紧急联系电话">{{ record.emergencyPhone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="开户银行">{{ record.bankName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="银行账号（掩码）">{{ record.bankAccountMasked || '-' }}</el-descriptions-item>
        <el-descriptions-item label="健康状况">{{ record.healthStatus || '-' }}</el-descriptions-item>
        <el-descriptions-item label="既往病史" :span="3">{{ record.diseaseHistory || '-' }}</el-descriptions-item>
        <el-descriptions-item label="个性特征" :span="3">{{ record.personalityTraits || '-' }}</el-descriptions-item>
        <el-descriptions-item label="性格测评记录" :span="3">{{ record.characterTest || '-' }}</el-descriptions-item>
        <el-descriptions-item label="兴趣爱好" :span="3">{{ record.interest || '-' }}</el-descriptions-item>
        <el-descriptions-item label="兴趣爱好补充" :span="3">{{ record.hobbies || '-' }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="3">{{ record.remark || '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-empty v-else description="请选择员工后查询扩展信息" />
    </el-card>

    <el-dialog v-model="dialogVisible" title="保存扩展信息" width="960px" top="5vh" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px" class="ext-dialog-form">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="证件类型" prop="idType">
              <el-input v-model="form.idType" placeholder="请输入证件类型" maxlength="20" />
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
              <el-input v-model="form.maritalStatus" placeholder="请输入婚姻状态" maxlength="20" />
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
              <el-input v-model="form.ethnicity" placeholder="请输入民族" maxlength="50" />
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
              <el-input v-model="form.householdType" placeholder="请输入户口性质" maxlength="20" />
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
          <el-col :span="12">
            <el-form-item label="学历" prop="educationLevel">
              <el-input v-model="form.educationLevel" placeholder="请输入学历" maxlength="30" />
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
                :placeholder="bankPlaceholder"
                maxlength="512"
                show-password
                autocomplete="off"
              />
              <p class="field-hint">{{ bankHint }}</p>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注" prop="remark">
              <el-input
                v-model="form.remark"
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
        <BzButton variant="primary" :loading="submitting" @click="submitForm">确 定</BzButton>
        <BzButton @click="dialogVisible = false">取 消</BzButton>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.ext-dialog-form {
  max-height: 68vh;
  overflow-y: auto;
  padding-right: 8px;
}
.field-hint {
  margin: 4px 0 0;
  font-size: 12px;
  line-height: 18px;
  color: var(--el-text-color-secondary);
}
</style>
