<script setup name="GadAffairSeal" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import GadRefInput from '@/components/gad/common/GadRefInput.vue'
import GadRefLabel from '@/components/gad/common/GadRefLabel.vue'
import SealAttachmentList from '@/components/gad/affair/seal/SealAttachmentList.vue'
import SealFilePreviewDialog from '@/components/gad/affair/seal/SealFilePreviewDialog.vue'
import SealHistoryTable from '@/components/gad/affair/seal/SealHistoryTable.vue'
import { nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'

import { uploadSealFile } from '@/api/gad/affair/seal-file'
import {
  changeSealStatus,
  createSeal,
  getSeal,
  getSealHistory,
  listSeals,
  updateSeal
} from '@/api/gad/affair/seal'
import {
  SEAL_STATUS_OPTIONS,
  SEAL_TYPE_OPTIONS,
  sealNextStatuses,
  sealStatusLabel,
  sealStatusTagType,
  sealTypeLabel,
  type SealHistoryVO,
  type SealStatus,
  type SealUpsertPayload,
  type SealVO
} from '@/types/gad/affair/seal'
import { normalizeError } from '@/utils/gad/common/error-normalizer'
import { formatDateTime } from '@/utils/gad/common/display'
import { checkPermi } from '@/utils/permission'

/** GAD-09 行政事务 - 印章档案页面（菜单组件 gad/affair/seal/index，V2.1）。 */
const PERM = {
  list: 'gad:affair:seal:list',
  query: 'gad:affair:seal:query',
  add: 'gad:affair:seal:add',
  edit: 'gad:affair:seal:edit',
  status: 'gad:affair:seal:status'
} as const

function hasPermission(code: string): boolean {
  return checkPermi([code])
}

function errorMessage(error: unknown): string {
  const normalized = normalizeError(error)
  return normalized.traceId === undefined
    ? normalized.message
    : `${normalized.message}（追踪号 ${normalized.traceId}）`
}

function extensionOf(name?: string | null): string {
  if (!name) return ''
  const idx = name.lastIndexOf('.')
  return idx >= 0 ? name.slice(idx + 1).toLowerCase() : ''
}

// ---------------------------------------------------------------- 列表

const loading = ref(false)
const rows = ref<SealVO[]>([])
const total = ref(0)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  sealType: '',
  sealStatus: '',
  custodianEmployeeId: '',
  locationId: '',
  keyword: ''
})

let listRequestSeq = 0

async function getList(): Promise<void> {
  if (!hasPermission(PERM.list)) {
    rows.value = []
    total.value = 0
    return
  }
  const seq = listRequestSeq + 1
  listRequestSeq = seq
  loading.value = true
  try {
    const result = await listSeals({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      sealType: query.sealType || undefined,
      sealStatus: query.sealStatus || undefined,
      custodianEmployeeId: query.custodianEmployeeId || undefined,
      locationId: query.locationId || undefined,
      keyword: query.keyword.trim() || undefined
    })
    if (seq !== listRequestSeq) return
    rows.value = result.rows
    total.value = result.total
  } catch (error) {
    if (seq !== listRequestSeq) return
    rows.value = []
    total.value = 0
    ElMessage.error(errorMessage(error))
  } finally {
    if (seq === listRequestSeq) loading.value = false
  }
}

function handleQuery(): void {
  query.pageNum = 1
  void getList()
}

function resetQuery(): void {
  query.sealType = ''
  query.sealStatus = ''
  query.custodianEmployeeId = ''
  query.locationId = ''
  query.keyword = ''
  query.pageNum = 1
  void getList()
}

function handlePageChange(page: number): void {
  query.pageNum = page
  void getList()
}

function handleSizeChange(size: number): void {
  query.pageSize = size
  query.pageNum = 1
  void getList()
}

// ---------------------------------------------------------------- 详情

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<SealVO | null>(null)
const detailHistory = ref<SealHistoryVO[]>([])
const detailHistoryLoading = ref(false)
let detailRequestSeq = 0

async function openDetail(row: SealVO): Promise<void> {
  if (!hasPermission(PERM.query)) {
    ElMessage.warning('当前用户没有查看印章详情的权限')
    return
  }
  const seq = ++detailRequestSeq
  detailVisible.value = true
  detail.value = null
  detailHistory.value = []
  detailLoading.value = true
  detailHistoryLoading.value = true
  try {
    const [vo, history] = await Promise.all([getSeal(row.id), getSealHistory(row.id)])
    if (seq !== detailRequestSeq) return
    detail.value = vo
    detailHistory.value = history
  } catch (error) {
    if (seq !== detailRequestSeq) return
    ElMessage.error(errorMessage(error))
  } finally {
    if (seq === detailRequestSeq) {
      detailLoading.value = false
      detailHistoryLoading.value = false
    }
  }
}

watch(detailVisible, (visible: boolean) => {
  if (!visible) {
    detailRequestSeq++
  }
})

// ---------------------------------------------------------------- 表单

const formVisible = ref(false)
const formMode = ref<'create' | 'edit'>('create')
const formLoading = ref(false)
const formSubmitting = ref(false)
const formRef = ref<FormInstance>()
const imageInput = ref<HTMLInputElement | null>(null)
const imageUploading = ref(false)

interface SealFormState {
  id: string
  sealCode: string
  sealName: string
  sealType: string
  custodianEmployeeId: string
  locationId: string
  imageFileId: string
  imageFileRelationId: string
  imageFileName: string
  imageMimeType: string
  imageFileExtension: string
  imageLocalUrl: string
  remark: string
}

const form = reactive<SealFormState>({
  id: '',
  sealCode: '',
  sealName: '',
  sealType: '',
  custodianEmployeeId: '',
  locationId: '',
  imageFileId: '',
  imageFileRelationId: '',
  imageFileName: '',
  imageMimeType: '',
  imageFileExtension: '',
  imageLocalUrl: '',
  remark: ''
})

const formRules: FormRules = {
  sealName: [{ required: true, message: '请输入印章名称', trigger: 'blur' }],
  sealType: [{ required: true, message: '请选择印章类型', trigger: 'change' }],
  custodianEmployeeId: [{ required: true, message: '请选择保管人', trigger: 'change' }]
}

function revokeFormLocalUrl(): void {
  if (form.imageLocalUrl) {
    URL.revokeObjectURL(form.imageLocalUrl)
    form.imageLocalUrl = ''
  }
}

function resetForm(): void {
  revokeFormLocalUrl()
  form.id = ''
  form.sealCode = ''
  form.sealName = ''
  form.sealType = ''
  form.custodianEmployeeId = ''
  form.locationId = ''
  form.imageFileId = ''
  form.imageFileRelationId = ''
  form.imageFileName = ''
  form.imageMimeType = ''
  form.imageFileExtension = ''
  form.remark = ''
  formRef.value?.clearValidate()
}

async function openCreate(): Promise<void> {
  if (!hasPermission(PERM.add)) {
    ElMessage.warning('当前用户没有新增印章档案的权限')
    return
  }
  resetForm()
  formMode.value = 'create'
  formVisible.value = true
  await nextTick()
  formRef.value?.clearValidate()
}

async function openEdit(row: SealVO): Promise<void> {
  if (!hasPermission(PERM.edit)) {
    ElMessage.warning('当前用户没有修改印章档案的权限')
    return
  }
  if (!hasPermission(PERM.query)) {
    ElMessage.warning('当前用户没有查看印章详情的权限')
    return
  }
  resetForm()
  formMode.value = 'edit'
  formVisible.value = true
  formLoading.value = true
  try {
    const vo = await getSeal(row.id)
    form.id = vo.id
    form.sealCode = vo.sealCode || ''
    form.sealName = vo.sealName || ''
    form.sealType = vo.sealType || ''
    form.custodianEmployeeId = vo.custodianEmployeeId || ''
    form.locationId = vo.locationId || ''
    form.imageFileId = vo.sealImage?.fileId || ''
    form.imageFileRelationId = vo.imageFileRelationId || ''
    form.imageFileName = vo.sealImage?.originalName || ''
    form.imageMimeType = vo.sealImage?.mimeType || ''
    form.imageFileExtension = vo.sealImage?.fileExtension || extensionOf(vo.sealImage?.originalName)
    form.remark = vo.remark || ''
  } catch (error) {
    ElMessage.error(errorMessage(error))
    formVisible.value = false
  } finally {
    formLoading.value = false
  }
}

watch(formVisible, (visible: boolean) => {
  if (!visible) {
    resetForm()
  }
})

function triggerImageSelect(): void {
  if (imageUploading.value) return
  imageInput.value?.click()
}

async function handleImageChange(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files && input.files[0] ? input.files[0] : null
  input.value = ''
  if (!file) return
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.warning('印章图片大小不能超过 10 MB')
    return
  }
  imageUploading.value = true
  try {
    const result = await uploadSealFile(file, 'ADM_SEAL')
    revokeFormLocalUrl()
    form.imageFileId = result.fileId
    form.imageFileRelationId = ''
    form.imageFileName = result.originalFilename || file.name
    form.imageMimeType = file.type || ''
    form.imageFileExtension = extensionOf(file.name)
    form.imageLocalUrl = URL.createObjectURL(file)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    imageUploading.value = false
  }
}

function removeFormImage(): void {
  revokeFormLocalUrl()
  form.imageFileId = ''
  form.imageFileRelationId = ''
  form.imageFileName = ''
  form.imageMimeType = ''
  form.imageFileExtension = ''
}

const formImagePreviewVisible = ref(false)
const formImagePreview = reactive({
  fileId: '' as string | null,
  localUrl: '' as string | null,
  fileName: '' as string | null,
  mimeType: '' as string | null,
  fileExtension: '' as string | null
})

function previewFormImage(): void {
  formImagePreview.fileId = form.imageFileId || null
  formImagePreview.localUrl = form.imageLocalUrl || null
  formImagePreview.fileName = form.imageFileName || '印章图片'
  formImagePreview.mimeType = form.imageMimeType || null
  formImagePreview.fileExtension = form.imageFileExtension || null
  formImagePreviewVisible.value = true
}

function buildPayload(): SealUpsertPayload {
  return {
    sealName: form.sealName.trim(),
    sealType: form.sealType,
    custodianEmployeeId: form.custodianEmployeeId.trim(),
    locationId: form.locationId || null,
    imageFileId: form.imageFileId || null,
    imageFileRelationId: form.imageFileId ? null : form.imageFileRelationId || null,
    remark: form.remark.trim() || null
  }
}

async function submitForm(): Promise<void> {
  if (formSubmitting.value) return
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  formSubmitting.value = true
  try {
    if (formMode.value === 'create') {
      await createSeal(buildPayload())
      ElMessage.success('印章档案已创建，印章编码由系统自动生成')
    } else {
      await updateSeal(form.id, buildPayload())
      ElMessage.success('印章档案已更新')
    }
    formVisible.value = false
    await getList()
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    formSubmitting.value = false
  }
}

onBeforeUnmount(() => {
  revokeFormLocalUrl()
})

// ---------------------------------------------------------------- 状态变更

const statusVisible = ref(false)
const statusSubmitting = ref(false)
const statusRow = ref<SealVO | null>(null)
const statusTarget = ref('')
const statusReason = ref('')

function statusOptions(row: SealVO | null): SealStatus[] {
  return sealNextStatuses(row?.sealStatus)
}

function openStatus(row: SealVO): void {
  if (!hasPermission(PERM.status)) {
    ElMessage.warning('当前用户没有变更印章状态的权限')
    return
  }
  const options = sealNextStatuses(row.sealStatus)
  if (options.length === 0) {
    ElMessage.info('当前印章状态不可再变更')
    return
  }
  statusRow.value = row
  statusTarget.value = ''
  statusReason.value = ''
  statusVisible.value = true
}

async function submitStatus(): Promise<void> {
  if (statusSubmitting.value) return
  const row = statusRow.value
  if (!row) return
  if (!statusTarget.value) {
    ElMessage.warning('请选择目标状态')
    return
  }
  statusSubmitting.value = true
  try {
    await changeSealStatus(row.id, {
      targetStatus: statusTarget.value,
      reason: statusReason.value.trim() || null
    })
    ElMessage.success('印章状态已变更')
    statusVisible.value = false
    await getList()
    if (detailVisible.value && detail.value?.id === row.id) {
      await openDetail(row)
    }
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    statusSubmitting.value = false
  }
}

// ---------------------------------------------------------------- 历史

const historyVisible = ref(false)
const historyLoading = ref(false)
const historyRow = ref<SealVO | null>(null)
const historyRows = ref<SealHistoryVO[]>([])

async function openHistory(row: SealVO): Promise<void> {
  if (!hasPermission(PERM.query)) {
    ElMessage.warning('当前用户没有查看印章历史的权限')
    return
  }
  historyRow.value = row
  historyRows.value = []
  historyVisible.value = true
  historyLoading.value = true
  try {
    historyRows.value = await getSealHistory(row.id)
  } catch (error) {
    ElMessage.error(errorMessage(error))
  } finally {
    historyLoading.value = false
  }
}

onMounted(() => {
  void getList()
})
</script>

<template>
  <div class="seal-page">
    <el-alert
      class="seal-page__alert"
      type="info"
      :closable="false"
      show-icon
      title="印章编码由系统自动生成（ADM-SEAL-000001）且不可手工修改；仅启用（ACTIVE）状态的印章可用于新建用印申请。"
    />

    <el-form :inline="true" :model="query" class="seal-page__filter" @submit.prevent>
      <el-form-item label="印章类型">
        <el-select v-model="query.sealType" placeholder="全部类型" clearable style="width: 130px">
          <el-option v-for="item in SEAL_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.sealStatus" placeholder="全部状态" clearable style="width: 120px">
          <el-option v-for="item in SEAL_STATUS_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="保管人">
        <div style="width: 200px">
          <GadRefInput v-model="query.custodianEmployeeId" kind="employee" clearable placeholder="请选择保管人" />
        </div>
      </el-form-item>
      <el-form-item label="保管地点">
        <div style="width: 200px">
          <GadRefInput v-model="query.locationId" kind="location" clearable placeholder="请选择地点" />
        </div>
      </el-form-item>
      <el-form-item label="关键字">
        <el-input
          v-model="query.keyword"
          placeholder="印章编码 / 名称"
          clearable
          style="width: 170px"
          @keyup.enter="handleQuery"
        />
      </el-form-item>
      <el-form-item>
        <BzButton variant="primary" @click="handleQuery">查询</BzButton>
        <BzButton @click="resetQuery">重置</BzButton>
        <el-button v-if="hasPermission(PERM.add)" type="success" @click="openCreate">新增印章</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border stripe size="small">
      <el-table-column label="印章编码" prop="sealCode" width="160" />
      <el-table-column label="印章名称" prop="sealName" min-width="150" show-overflow-tooltip />
      <el-table-column label="印章类型" width="120">
        <template #default="{ row }">{{ sealTypeLabel(row.sealType) }}</template>
      </el-table-column>
      <el-table-column label="保管人" min-width="130">
        <template #default="{ row }">
          <GadRefLabel kind="employee" :value="row.custodianEmployeeId" />
        </template>
      </el-table-column>
      <el-table-column label="保管地点" min-width="150">
        <template #default="{ row }">
          <GadRefLabel kind="location" :value="row.locationId" />
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="sealStatusTagType(row.sealStatus)" size="small">
            {{ sealStatusLabel(row.sealStatus) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="印章图片" width="100" align="center">
        <template #default="{ row }">
          <span>{{ row.sealImage ? '已上传' : '未上传' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="更新时间" width="170">
        <template #default="{ row }">{{ formatDateTime(row.updatedAt || row.createdAt) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button v-if="hasPermission(PERM.query)" link type="primary" size="small" @click="openDetail(row)">
            详情
          </el-button>
          <el-button v-if="hasPermission(PERM.query)" link type="primary" size="small" @click="openHistory(row)">
            历史
          </el-button>
          <el-button v-if="hasPermission(PERM.edit)" link type="primary" size="small" @click="openEdit(row)">
            编辑
          </el-button>
          <el-button
            v-if="hasPermission(PERM.status) && statusOptions(row).length > 0"
            link
            type="warning"
            size="small"
            @click="openStatus(row)"
          >
            状态变更
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="seal-page__pagination">
      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        @current-change="handlePageChange"
        @size-change="handleSizeChange"
      />
    </div>

    <el-drawer v-model="formVisible" :title="formMode === 'create' ? '新增印章档案' : '编辑印章档案'" size="600px" append-to-body>
      <div v-loading="formLoading" class="seal-form">
        <el-alert
          v-if="formMode === 'create'"
          class="seal-form__alert"
          type="info"
          :closable="false"
          show-icon
          title="保存后系统自动生成印章编码，编码不可手工填写或修改。"
        />
        <el-form ref="formRef" :model="form" :rules="formRules" label-width="100px" @submit.prevent>
          <el-form-item v-if="formMode === 'edit'" label="印章编码">
            <el-input v-model="form.sealCode" readonly disabled />
          </el-form-item>
          <el-form-item label="印章名称" prop="sealName">
            <el-input v-model="form.sealName" maxlength="128" show-word-limit placeholder="请输入印章名称" />
          </el-form-item>
          <el-form-item label="印章类型" prop="sealType">
            <el-select v-model="form.sealType" placeholder="请选择印章类型" style="width: 100%">
              <el-option v-for="item in SEAL_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="保管人" prop="custodianEmployeeId">
            <GadRefInput v-model="form.custodianEmployeeId" kind="employee" clearable placeholder="请选择保管员工" />
          </el-form-item>
          <el-form-item label="保管地点">
            <GadRefInput v-model="form.locationId" kind="location" clearable placeholder="请选择保管地点（可选）" />
          </el-form-item>
          <el-form-item label="印章图片">
            <div class="seal-image-field">
              <input
                ref="imageInput"
                type="file"
                accept="image/*"
                class="seal-image-field__input"
                @change="handleImageChange"
              />
              <div class="seal-image-field__actions">
                <el-button type="primary" plain size="small" :loading="imageUploading" @click="triggerImageSelect">
                  {{ form.imageFileId || form.imageFileRelationId ? '更换图片' : '上传图片' }}
                </el-button>
                <template v-if="form.imageFileId || form.imageFileRelationId">
                  <el-button link type="primary" size="small" @click="previewFormImage">预览</el-button>
                  <el-button link type="danger" size="small" @click="removeFormImage">移除</el-button>
                </template>
              </div>
              <div v-if="form.imageFileName" class="seal-image-field__name">{{ form.imageFileName }}</div>
              <div v-else class="seal-image-field__tip">支持常见图片格式，单个文件不超过 10 MB</div>
            </div>
          </el-form-item>
          <el-form-item label="备注">
            <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="请输入备注" />
          </el-form-item>
        </el-form>
      </div>
      <template #footer>
        <div class="seal-form__footer">
          <BzButton @click="formVisible = false">取 消</BzButton>
          <BzButton variant="primary" :loading="formSubmitting" @click="submitForm">保 存</BzButton>
        </div>
      </template>
    </el-drawer>

    <el-drawer v-model="detailVisible" title="印章档案详情" size="680px" append-to-body>
      <div v-loading="detailLoading">
        <template v-if="detail">
          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="印章编码">{{ detail.sealCode || '—' }}</el-descriptions-item>
            <el-descriptions-item label="印章名称">{{ detail.sealName || '—' }}</el-descriptions-item>
            <el-descriptions-item label="印章类型">{{ sealTypeLabel(detail.sealType) }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="sealStatusTagType(detail.sealStatus)" size="small">
                {{ sealStatusLabel(detail.sealStatus) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="保管人">
              <GadRefLabel kind="employee" :value="detail.custodianEmployeeId" />
            </el-descriptions-item>
            <el-descriptions-item label="保管地点">
              <GadRefLabel kind="location" :value="detail.locationId" />
            </el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ formatDateTime(detail.createdAt) }}</el-descriptions-item>
            <el-descriptions-item label="更新时间">{{ formatDateTime(detail.updatedAt) }}</el-descriptions-item>
            <el-descriptions-item label="备注" :span="2">{{ detail.remark || '—' }}</el-descriptions-item>
          </el-descriptions>
          <div class="seal-detail__section">
            <div class="seal-detail__title">印章图片</div>
            <SealAttachmentList :files="detail.sealImage ? [detail.sealImage] : []" empty-text="未上传印章图片" />
          </div>
          <div class="seal-detail__section">
            <div class="seal-detail__title">状态历史</div>
            <SealHistoryTable :rows="detailHistory" :loading="detailHistoryLoading" />
          </div>
        </template>
        <el-empty v-else-if="!detailLoading" description="暂无详情" />
      </div>
    </el-drawer>

    <el-dialog
      v-model="statusVisible"
      title="印章状态变更"
      width="480px"
      append-to-body
      :close-on-click-modal="false"
    >
      <p class="seal-status__tip">
        目标印章：{{ statusRow?.sealName || '—' }}（{{ statusRow?.sealCode || '—' }}），当前状态：
        {{ sealStatusLabel(statusRow?.sealStatus) }}
      </p>
      <el-form label-width="90px" @submit.prevent>
        <el-form-item label="目标状态" required>
          <el-select v-model="statusTarget" placeholder="请选择目标状态" style="width: 100%">
            <el-option
              v-for="item in statusOptions(statusRow)"
              :key="item"
              :label="sealStatusLabel(item)"
              :value="item"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="变更原因">
          <el-input v-model="statusReason" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="请输入状态变更原因（可选）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="statusVisible = false">取 消</BzButton>
        <BzButton variant="primary" :loading="statusSubmitting" @click="submitStatus">确认变更</BzButton>
      </template>
    </el-dialog>

    <el-dialog v-model="historyVisible" :title="`状态历史 - ${historyRow?.sealName || ''}`" width="860px" append-to-body>
      <SealHistoryTable :rows="historyRows" :loading="historyLoading" />
    </el-dialog>

    <SealFilePreviewDialog
      v-model="formImagePreviewVisible"
      :file-id="formImagePreview.fileId"
      :local-url="formImagePreview.localUrl"
      :file-name="formImagePreview.fileName"
      :mime-type="formImagePreview.mimeType"
      :file-extension="formImagePreview.fileExtension"
    />
  </div>
</template>

<style scoped>
.seal-page__alert {
  margin-bottom: 12px;
}

.seal-page__filter {
  margin-bottom: 12px;
}

.seal-page__filter :deep(.el-form-item) {
  margin-bottom: 8px;
}

.seal-page__pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.seal-form {
  padding: 0 12px;
}

.seal-form__alert {
  margin-bottom: 12px;
}

.seal-form__footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.seal-image-field {
  width: 100%;
}

.seal-image-field__input {
  display: none;
}

.seal-image-field__actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.seal-image-field__name {
  margin-top: 6px;
  font-size: 13px;
  word-break: break-all;
}

.seal-image-field__tip {
  margin-top: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.seal-detail__section {
  margin-top: 16px;
}

.seal-detail__title {
  margin-bottom: 8px;
  font-size: 14px;
  font-weight: 600;
}

.seal-status__tip {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}
</style>
