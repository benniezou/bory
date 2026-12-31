<script setup name="GadInspRectification" lang="ts">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  addInspRectificationFile,
  assignInspRectification,
  cancelInspRectification,
  getInspRectification,
  listInspRectifications,
  progressInspRectification,
  reviewInspRectification,
  submitInspRectification
} from '@/api/eam/insp'
import {
  DOMAIN_OPTIONS,
  LEVEL_OPTIONS,
  OBJECT_TYPE_OPTIONS,
  RECT_STATUS_OPTIONS,
  optionLabel,
  optionTagType,
  type InspRow
} from '@/types/eam/insp'
import { checkPermi } from '@/utils/permission'
import { detailRecord, notifyError } from '../shared'

const PERM = {
  list: 'eam:insp:rectification:list',
  query: 'eam:insp:rectification:query',
  assign: 'eam:insp:rectification:assign',
  handle: 'eam:insp:rectification:handle',
  submit: 'eam:insp:rectification:submit',
  review: 'eam:insp:rectification:review',
  cancel: 'eam:insp:rectification:cancel'
} as const

const loading = ref(false)
const rows = ref<InspRow[]>([])
const total = ref(0)
const query = reactive<Record<string, any>>({
  pageNum: 1,
  pageSize: 10,
  businessDomain: '',
  status: '',
  sourceType: '',
  abnormalLevel: '',
  responsibleUserId: '',
  objectType: '',
  objectId: '',
  keyword: ''
})

function can(code: string): boolean {
  return checkPermi([code])
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const page = await listInspRectifications(query)
    rows.value = page.rows
    total.value = page.total
  } catch (error) {
    rows.value = []
    total.value = 0
    notifyError(error)
  } finally {
    loading.value = false
  }
}

function search(): void {
  query.pageNum = 1
  void load()
}

function resetQuery(): void {
  Object.assign(query, {
    pageNum: 1,
    businessDomain: '',
    status: '',
    sourceType: '',
    abnormalLevel: '',
    responsibleUserId: '',
    objectType: '',
    objectId: '',
    keyword: ''
  })
  void load()
}

// ---------------------------------------------------------------- 详情
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<InspRow>({})
const reviews = ref<InspRow[]>([])
const files = ref<InspRow[]>([])
const logs = ref<InspRow[]>([])

async function openDetail(row: InspRow): Promise<void> {
  detailVisible.value = true
  detailLoading.value = true
  try {
    const data = detailRecord(await getInspRectification(row.id))
    detail.value = detailRecord(data.rectification)
    reviews.value = Array.isArray(data.reviews) ? (data.reviews as InspRow[]) : []
    files.value = Array.isArray(data.files) ? (data.files as InspRow[]) : []
    logs.value = Array.isArray(data.logs) ? (data.logs as InspRow[]) : []
  } catch (error) {
    notifyError(error)
  } finally {
    detailLoading.value = false
  }
}

// ---------------------------------------------------------------- 动作弹窗
type ActionMode = 'assign' | 'progress' | 'submit' | 'review' | 'file'
const actionVisible = ref(false)
const actionSaving = ref(false)
const actionMode = ref<ActionMode>('assign')
const actionTarget = ref<InspRow>({})
const actionForm = reactive<Record<string, any>>({})

const ACTION_TITLES: Record<ActionMode, string> = {
  assign: '指派/调整整改责任',
  progress: '更新整改进展',
  submit: '提交整改复查',
  review: '整改复查',
  file: '登记整改附件'
}

function resetActionForm(): void {
  Object.assign(actionForm, {
    responsibleDepartmentId: '',
    responsibleDepartmentName: '',
    responsibleUserId: '',
    responsibleUserName: '',
    reviewerUserId: '',
    reviewerUserName: '',
    dueAt: '',
    dueChangeReason: '',
    requirement: '',
    measure: '',
    completionDescription: '',
    reviewResult: 'PASS',
    reviewRemark: '',
    fileId: '',
    fileRole: 'RECTIFICATION',
    fileName: '',
    fileIdsText: '',
    remark: ''
  })
}

function openAction(row: InspRow, mode: ActionMode): void {
  actionTarget.value = row
  actionMode.value = mode
  resetActionForm()
  actionForm.measure = row.rectificationMeasure || ''
  actionForm.completionDescription = row.completionDescription || ''
  actionForm.requirement = row.rectificationRequirement || ''
  actionVisible.value = true
}

async function submitAction(): Promise<void> {
  actionSaving.value = true
  try {
    const id = actionTarget.value.id
    if (actionMode.value === 'assign') {
      const payload: Record<string, any> = {}
      if (actionForm.responsibleDepartmentId !== '') payload.responsibleDepartmentId = actionForm.responsibleDepartmentId
      if (actionForm.responsibleDepartmentName) payload.responsibleDepartmentName = actionForm.responsibleDepartmentName
      if (actionForm.responsibleUserId !== '') payload.responsibleUserId = actionForm.responsibleUserId
      if (actionForm.responsibleUserName) payload.responsibleUserName = actionForm.responsibleUserName
      if (actionForm.reviewerUserId !== '') payload.reviewerUserId = actionForm.reviewerUserId
      if (actionForm.reviewerUserName) payload.reviewerUserName = actionForm.reviewerUserName
      if (actionForm.dueAt) payload.dueAt = actionForm.dueAt
      if (actionForm.dueChangeReason) payload.dueChangeReason = actionForm.dueChangeReason
      if (actionForm.requirement) payload.requirement = actionForm.requirement
      if (actionForm.remark) payload.remark = actionForm.remark
      await assignInspRectification(id, payload)
    } else if (actionMode.value === 'progress') {
      await progressInspRectification(id, {
        measure: actionForm.measure || null,
        completionDescription: actionForm.completionDescription || null,
        remark: actionForm.remark || null
      })
    } else if (actionMode.value === 'submit') {
      const payload: Record<string, any> = {
        measure: actionForm.measure || null,
        completionDescription: actionForm.completionDescription || null,
        remark: actionForm.remark || null
      }
      const fileIds = String(actionForm.fileIdsText || '').split(',').map((s) => s.trim()).filter(Boolean)
      if (fileIds.length > 0) payload.fileIds = fileIds
      await submitInspRectification(id, payload)
    } else if (actionMode.value === 'review') {
      await reviewInspRectification(id, {
        reviewResult: actionForm.reviewResult,
        reviewRemark: actionForm.reviewRemark || null
      })
    } else {
      await addInspRectificationFile(id, {
        fileId: actionForm.fileId,
        fileRole: actionForm.fileRole,
        fileName: actionForm.fileName || null
      })
    }
    ElMessage.success('操作成功')
    actionVisible.value = false
    await load()
    if (detailVisible.value && detail.value.id) {
      await openDetail(detail.value)
    }
  } catch (error) {
    notifyError(error)
  } finally {
    actionSaving.value = false
  }
}

async function cancelRect(row: InspRow): Promise<void> {
  try {
    const result = await ElMessageBox.prompt('请输入取消原因', '取消整改单', {
      inputPlaceholder: '取消原因',
      confirmButtonText: '确认取消',
      cancelButtonText: '返回'
    })
    await cancelInspRectification(row.id, result.value || '')
    ElMessage.success('整改单已取消')
    detailVisible.value = false
    await load()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') notifyError(error)
  }
}

onMounted(load)
</script>

<template>
  <div class="app-container">
    <el-form :inline="true" class="query-form">
      <el-form-item label="业务域">
        <el-select v-model="query.businessDomain" clearable placeholder="全部" style="width: 110px">
          <el-option v-for="o in DOMAIN_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" clearable placeholder="全部" style="width: 120px">
          <el-option v-for="o in RECT_STATUS_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="来源">
        <el-select v-model="query.sourceType" clearable placeholder="全部" style="width: 120px">
          <el-option label="巡检" value="INSPECTION" />
          <el-option label="保养" value="MAINTENANCE" />
        </el-select>
      </el-form-item>
      <el-form-item label="异常等级">
        <el-select v-model="query.abnormalLevel" clearable placeholder="全部" style="width: 110px">
          <el-option v-for="o in LEVEL_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="责任人ID">
        <el-input v-model="query.responsibleUserId" clearable style="width: 140px" />
      </el-form-item>
      <el-form-item label="对象类型">
        <el-select v-model="query.objectType" clearable placeholder="全部" style="width: 110px">
          <el-option v-for="o in OBJECT_TYPE_OPTIONS" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="关键字">
        <el-input v-model="query.keyword" clearable placeholder="编号/标题/对象" style="width: 170px" @keyup.enter="search" />
      </el-form-item>
      <el-form-item>
        <BzButton variant="primary" @click="search">查询</BzButton>
        <BzButton @click="resetQuery">重置</BzButton>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="rectificationCode" label="整改编号" width="160" />
      <el-table-column prop="abnormalTitle" label="异常标题" min-width="160" show-overflow-tooltip />
      <el-table-column label="业务域" width="90">
        <template #default="{ row }">{{ optionLabel(DOMAIN_OPTIONS, row.businessDomain) }}</template>
      </el-table-column>
      <el-table-column label="来源" width="80">
        <template #default="{ row }">{{ row.sourceType === 'MAINTENANCE' ? '保养' : '巡检' }}</template>
      </el-table-column>
      <el-table-column prop="objectNameSnapshot" label="对象" width="130" />
      <el-table-column prop="itemNameSnapshot" label="项目" width="130" />
      <el-table-column label="等级" width="80">
        <template #default="{ row }">
          <el-tag :type="optionTagType(LEVEL_OPTIONS, row.abnormalLevel)">
            {{ optionLabel(LEVEL_OPTIONS, row.abnormalLevel) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="responsibleUserNameSnapshot" label="责任人" width="100" />
      <el-table-column prop="currentDueAt" label="当前截止" width="165" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="optionTagType(RECT_STATUS_OPTIONS, row.rectificationStatus)">
            {{ optionLabel(RECT_STATUS_OPTIONS, row.rectificationStatus) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="270" fixed="right">
        <template #default="{ row }">
          <el-button v-if="can(PERM.query)" link type="primary" @click="openDetail(row)">详情</el-button>
          <el-button v-if="can(PERM.assign) && ['PENDING', 'IN_PROGRESS'].includes(row.rectificationStatus)" link type="primary" @click="openAction(row, 'assign')">指派</el-button>
          <el-button v-if="can(PERM.handle) && ['PENDING', 'IN_PROGRESS'].includes(row.rectificationStatus)" link type="warning" @click="openAction(row, 'progress')">进展</el-button>
          <el-button v-if="can(PERM.submit) && ['PENDING', 'IN_PROGRESS'].includes(row.rectificationStatus)" link type="success" @click="openAction(row, 'submit')">提交复查</el-button>
          <el-button v-if="can(PERM.review) && row.rectificationStatus === 'PENDING_REVIEW'" link type="success" @click="openAction(row, 'review')">复查</el-button>
          <el-button v-if="can(PERM.cancel) && !['CLOSED', 'CANCELLED'].includes(row.rectificationStatus)" link type="danger" @click="cancelRect(row)">取消</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      class="pager"
      v-model:current-page="query.pageNum"
      v-model:page-size="query.pageSize"
      :total="total"
      layout="total, sizes, prev, pager, next"
      @current-change="load"
      @size-change="search"
    />

    <el-dialog v-model="detailVisible" title="整改单详情" width="980px" top="5vh">
      <div v-loading="detailLoading">
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="整改编号">{{ detail.rectificationCode }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ optionLabel(RECT_STATUS_OPTIONS, detail.rectificationStatus) }}</el-descriptions-item>
          <el-descriptions-item label="异常等级">{{ optionLabel(LEVEL_OPTIONS, detail.abnormalLevel) }}</el-descriptions-item>
          <el-descriptions-item label="业务域">{{ optionLabel(DOMAIN_OPTIONS, detail.businessDomain) }}</el-descriptions-item>
          <el-descriptions-item label="来源">{{ detail.sourceType }}</el-descriptions-item>
          <el-descriptions-item label="对象">{{ detail.objectNameSnapshot }} {{ detail.objectCodeSnapshot }}</el-descriptions-item>
          <el-descriptions-item label="项目">{{ detail.itemNameSnapshot }} {{ detail.itemCodeSnapshot }}</el-descriptions-item>
          <el-descriptions-item label="责任人">{{ detail.responsibleUserNameSnapshot || '-' }}</el-descriptions-item>
          <el-descriptions-item label="复查人">{{ detail.reviewerUserNameSnapshot || '-' }}</el-descriptions-item>
          <el-descriptions-item label="原定截止">{{ detail.originalDueAt || '-' }}</el-descriptions-item>
          <el-descriptions-item label="当前截止">{{ detail.currentDueAt || '-' }}</el-descriptions-item>
          <el-descriptions-item label="延期原因">{{ detail.dueChangeReason || '-' }}</el-descriptions-item>
          <el-descriptions-item label="异常标题" :span="3">{{ detail.abnormalTitle || '-' }}</el-descriptions-item>
          <el-descriptions-item label="异常描述" :span="3">{{ detail.abnormalDescription || '-' }}</el-descriptions-item>
          <el-descriptions-item label="整改要求" :span="3">{{ detail.rectificationRequirement || '-' }}</el-descriptions-item>
          <el-descriptions-item label="整改措施" :span="3">{{ detail.rectificationMeasure || '-' }}</el-descriptions-item>
          <el-descriptions-item label="完成说明" :span="3">{{ detail.completionDescription || '-' }}</el-descriptions-item>
        </el-descriptions>

        <div class="section-title">复查记录</div>
        <el-table :data="reviews" border size="small" max-height="180">
          <el-table-column prop="reviewNo" label="轮次" width="70" />
          <el-table-column prop="reviewResult" label="结果" width="80" />
          <el-table-column prop="reviewRemark" label="意见" min-width="160" />
          <el-table-column prop="reviewerNameSnapshot" label="复查人" width="100" />
          <el-table-column prop="reviewedAt" label="时间" width="165" />
        </el-table>

        <div class="section-title">附件
          <el-button v-if="can(PERM.handle)" link type="primary" @click="openAction(detail, 'file')">登记附件</el-button>
        </div>
        <el-table :data="files" border size="small" max-height="160">
          <el-table-column prop="fileId" label="文件ID" width="170" />
          <el-table-column prop="fileRole" label="角色" width="110" />
          <el-table-column prop="fileNameSnapshot" label="文件名" min-width="160" />
          <el-table-column prop="createTime" label="时间" width="165" />
        </el-table>

        <div class="section-title">操作日志</div>
        <el-table :data="logs" border size="small" max-height="160">
          <el-table-column prop="actionType" label="动作" width="90" />
          <el-table-column prop="remark" label="说明" min-width="180" />
          <el-table-column prop="operatorNameSnapshot" label="操作人" width="100" />
          <el-table-column prop="createTime" label="时间" width="165" />
        </el-table>
      </div>
      <template #footer>
        <BzButton @click="detailVisible = false">关闭</BzButton>
        <BzButton v-if="can(PERM.assign) && ['PENDING', 'IN_PROGRESS'].includes(detail.rectificationStatus)" @click="openAction(detail, 'assign')">指派</BzButton>
        <BzButton v-if="can(PERM.handle) && ['PENDING', 'IN_PROGRESS'].includes(detail.rectificationStatus)" @click="openAction(detail, 'progress')">更新进展</BzButton>
        <BzButton v-if="can(PERM.submit) && ['PENDING', 'IN_PROGRESS'].includes(detail.rectificationStatus)" variant="primary" @click="openAction(detail, 'submit')">提交复查</BzButton>
        <el-button v-if="can(PERM.review) && detail.rectificationStatus === 'PENDING_REVIEW'" type="success" @click="openAction(detail, 'review')">复查</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="actionVisible" :title="ACTION_TITLES[actionMode]" width="640px">
      <el-form label-width="130px">
        <template v-if="actionMode === 'assign'">
          <el-row :gutter="12">
            <el-col :span="12"><el-form-item label="责任部门ID"><el-input v-model="actionForm.responsibleDepartmentId" /></el-form-item></el-col>
            <el-col :span="12"><el-form-item label="责任部门名称"><el-input v-model="actionForm.responsibleDepartmentName" /></el-form-item></el-col>
            <el-col :span="12"><el-form-item label="责任人ID"><el-input v-model="actionForm.responsibleUserId" /></el-form-item></el-col>
            <el-col :span="12"><el-form-item label="责任人姓名"><el-input v-model="actionForm.responsibleUserName" /></el-form-item></el-col>
            <el-col :span="12"><el-form-item label="复查人ID"><el-input v-model="actionForm.reviewerUserId" /></el-form-item></el-col>
            <el-col :span="12"><el-form-item label="复查人姓名"><el-input v-model="actionForm.reviewerUserName" /></el-form-item></el-col>
            <el-col :span="12"><el-form-item label="截止时间"><el-date-picker v-model="actionForm.dueAt" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" /></el-form-item></el-col>
            <el-col :span="12"><el-form-item label="延期原因"><el-input v-model="actionForm.dueChangeReason" /></el-form-item></el-col>
            <el-col :span="24"><el-form-item label="整改要求"><el-input v-model="actionForm.requirement" type="textarea" :rows="2" /></el-form-item></el-col>
          </el-row>
        </template>
        <template v-else-if="actionMode === 'progress' || actionMode === 'submit'">
          <el-form-item label="整改措施"><el-input v-model="actionForm.measure" type="textarea" :rows="3" /></el-form-item>
          <el-form-item label="完成说明"><el-input v-model="actionForm.completionDescription" type="textarea" :rows="3" /></el-form-item>
          <el-form-item v-if="actionMode === 'submit'" label="附件ID列表"><el-input v-model="actionForm.fileIdsText" placeholder="逗号分隔" /></el-form-item>
        </template>
        <template v-else-if="actionMode === 'review'">
          <el-form-item label="复查结果">
            <el-radio-group v-model="actionForm.reviewResult">
              <el-radio value="PASS">通过</el-radio>
              <el-radio value="FAIL">退回</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="复查意见"><el-input v-model="actionForm.reviewRemark" type="textarea" :rows="3" /></el-form-item>
        </template>
        <template v-else>
          <el-form-item label="文件ID"><el-input v-model="actionForm.fileId" /></el-form-item>
          <el-form-item label="文件角色">
            <el-select v-model="actionForm.fileRole" style="width: 100%">
              <el-option label="整改" value="RECTIFICATION" />
              <el-option label="复查" value="REVIEW" />
              <el-option label="其他" value="OTHER" />
            </el-select>
          </el-form-item>
          <el-form-item label="文件名"><el-input v-model="actionForm.fileName" /></el-form-item>
        </template>
        <el-form-item v-if="actionMode === 'assign' || actionMode === 'progress' || actionMode === 'submit'" label="备注">
          <el-input v-model="actionForm.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="actionVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="actionSaving" @click="submitAction">确定</BzButton>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.query-form { margin-bottom: 8px; }
.pager { margin-top: 12px; justify-content: flex-end; }
.section-title { font-weight: 600; margin: 12px 0 6px; }
</style>
