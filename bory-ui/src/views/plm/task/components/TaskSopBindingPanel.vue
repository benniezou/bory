<script setup lang="ts" name="PmTaskSopBindingPanel">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * 任务-SOP 版本绑定面板（pm-spec §8.3）
 *
 * - 绑定/释放/换版/基线冻结全部走后端命令端点；释放与换版留痕不物理删（旧行 RELEASED/SUPERSEDED）
 * - 换版必须填写原因，旧 ACTIVE 行置 SUPERSEDED 并另建 ACTIVE 行，基线冻结后须重新冻结
 * - 绑定列表默认只展示 ACTIVE，可切换包含历史留痕
 * - 无 sop:standard:list 权限或拉取失败时降级为手输 SOP/版本 ID，不影响绑定操作权限校验
 */
import { ElMessageBox } from 'element-plus'
import type { TaskSopBindForm, TaskSopBinding, TaskSopSupersedeForm } from '@/types/api/plm/task'
import {
  bindTaskSop,
  freezeTaskSop,
  listTaskSopBindings,
  releaseTaskSop,
  supersedeTaskSop,
} from '@/api/plm/task'
import { listStandard, listVersions } from '@/api/sop/standard'
import type { SopVersion } from '@/api/sop/types'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{ taskId: string }>()

const { proxy } = getCurrentInstance() as any

const canQuery = checkPermi(['pm:task:sop:query'])
const canBind = checkPermi(['pm:task:sop:bind'])
const canSopList = checkPermi(['sop:standard:list', 'sop:standard:query', 'sop:standard:edit'])

const loading = ref(false)
const includeHistory = ref(false)
const bindings = ref<TaskSopBinding[]>([])
const sopOptions = ref<Array<{ id: string; label: string }>>([])
const opsError = ref('')
const versionLoading = ref(false)
const versionOptions = ref<SopVersion[]>([])
const versionTargets = reactive<Record<string, SopVersion[]>>({})
const versionsError = reactive<Record<string, string>>({})
const sopError = ref('')

function isIdText(value?: string): boolean {
  return !!value && /^\d+$/.test(String(value).trim())
}

function fmtTime(value?: string): string {
  return value ? String(value).replace('T', ' ').replace(/\.\d+$/, '').slice(0, 19) : '-'
}

function statusLabel(status?: string): string {
  if (status === 'ACTIVE') return '生效中'
  if (status === 'RELEASED') return '已释放'
  if (status === 'SUPERSEDED') return '已换版'
  return status || '-'
}

function statusTagType(status?: string): string {
  if (status === 'ACTIVE') return 'success'
  if (status === 'SUPERSEDED') return 'warning'
  return 'info'
}

function sopLabel(sopId?: string): string {
  const hit = sopOptions.value.find((item: { id: string; label: string }) => item.id === String(sopId))
  return hit ? `${hit.label}（#${sopId}）` : `#${sopId || '-'}`
}

function versionLabel(version?: SopVersion): string {
  if (!version) return '-'
  const parts = [version.versionNo, version.versionStatus].filter(Boolean)
  const suffix = version.id ? `（#${version.id}）` : ''
  return parts.length ? `${parts.join(' / ')}${suffix}` : `#${version.id || '-'}`
}

async function loadSopOptions() {
  if (!canSopList) return
  try {
    const res: any = await listStandard({ pageNum: 1, pageSize: 100 })
    const rows = res.rows || res.data?.rows || []
    sopOptions.value = rows
      .filter((row: any) => row.id)
      .map((row: any) => ({
        id: String(row.id),
        label: [row.sopCode, row.sopName].filter(Boolean).join(' ') || `#${row.id}`,
      }))
    sopError.value = ''
  } catch {
    sopOptions.value = []
    sopError.value = 'SOP 主档列表加载失败，已降级为手工输入 SOP ID。'
  }
}

async function loadVersionsOf(sopId: string, target: 'bind' | 'supersede') {
  if (!canSopList || !isIdText(sopId)) {
    if (target === 'bind') versionOptions.value = []
    return
  }
  if (target === 'bind') versionLoading.value = true
  try {
    const res = await listVersions(sopId)
    const list = res.data || []
    versionTargets[sopId] = list
    versionsError[sopId] = ''
    if (target === 'bind') versionOptions.value = list
  } catch {
    if (target === 'bind') versionOptions.value = []
    versionTargets[sopId] = []
    versionsError[sopId] = '版本列表加载失败，已降级为手工输入版本 ID。'
  } finally {
    if (target === 'bind') versionLoading.value = false
  }
}

async function load() {
  if (!props.taskId) return
  if (!canQuery) {
    bindings.value = []
    return
  }
  loading.value = true
  try {
    const res = await listTaskSopBindings(props.taskId, includeHistory.value)
    bindings.value = res.data || []
  } finally {
    loading.value = false
  }
}

watch(
  () => props.taskId,
  () => {
    load()
  },
  { immediate: true },
)

watch(includeHistory, () => load())

/* ================= 绑定 ================= */

const bindVisible = ref(false)
const bindSubmitting = ref(false)
const bindForm = reactive<TaskSopBindForm>({
  sopId: '',
  sopVersionId: undefined,
  bindingPurpose: 'EXECUTE',
  requiredFlag: 1,
  ackRequired: 0,
  bindingReason: '',
})

function handleOpenBind() {
  bindForm.sopId = ''
  bindForm.sopVersionId = undefined
  bindForm.bindingPurpose = 'EXECUTE'
  bindForm.requiredFlag = 1
  bindForm.ackRequired = 0
  bindForm.bindingReason = ''
  versionOptions.value = []
  bindVisible.value = true
  loadSopOptions()
}

function handleBindSopChange(value: string) {
  bindForm.sopVersionId = undefined
  loadVersionsOf(value, 'bind')
}

async function submitBind() {
  if (!isIdText(bindForm.sopId)) {
    proxy?.$modal.msgWarning('请填写数字形式的 SOP 主档 ID')
    return
  }
  if (bindForm.sopVersionId && !isIdText(bindForm.sopVersionId)) {
    proxy?.$modal.msgWarning('SOP 版本 ID 必须是数字')
    return
  }
  bindSubmitting.value = true
  try {
    await bindTaskSop(props.taskId, {
      sopId: bindForm.sopId.trim(),
      sopVersionId: bindForm.sopVersionId?.trim() || undefined,
      bindingPurpose: bindForm.bindingPurpose?.trim() || undefined,
      requiredFlag: bindForm.requiredFlag,
      ackRequired: bindForm.ackRequired,
      bindingReason: bindForm.bindingReason?.trim() || undefined,
    })
    proxy?.$modal.msgSuccess('绑定成功')
    bindVisible.value = false
    load()
  } finally {
    bindSubmitting.value = false
  }
}

/* ================= 释放 ================= */

function handleRelease(row: TaskSopBinding) {
  if (!row.id) return
  ElMessageBox.prompt(
    `是否释放该 SOP 绑定（${sopLabel(row.sopId)}）？释放后置 RELEASED 留痕，可填写原因：`,
    '释放 SOP 绑定',
    {
      inputType: 'textarea',
      inputPlaceholder: '释放原因（可选）',
      inputValidator: () => true,
    },
  )
    .then(({ value }: { value: string }) => releaseTaskSop(props.taskId, row.id!, value?.trim() || undefined))
    .then(() => {
      proxy?.$modal.msgSuccess('已释放并留痕')
      load()
    })
    .catch(() => {})
}

/* ================= 换版 ================= */

const supersedeVisible = ref(false)
const supersedeSubmitting = ref(false)
const supersedeTarget = ref<TaskSopBinding>({})
const supersedeForm = reactive<TaskSopSupersedeForm>({
  newSopVersionId: '',
  newSopId: undefined,
  reason: '',
})

function handleOpenSupersede(row: TaskSopBinding) {
  supersedeTarget.value = row
  supersedeForm.newSopId = row.sopId ? String(row.sopId) : undefined
  supersedeForm.newSopVersionId = ''
  supersedeForm.reason = ''
  supersedeVisible.value = true
  loadSopOptions()
  if (row.sopId) loadVersionsOf(String(row.sopId), 'supersede')
}

function handleSupersedeSopChange(value?: string) {
  supersedeForm.newSopVersionId = ''
  if (value) loadVersionsOf(value, 'supersede')
}

const supersedeVersionOptions = computed<SopVersion[]>(() => {
  const sopId = supersedeForm.newSopId ? String(supersedeForm.newSopId) : ''
  return sopId ? versionTargets[sopId] || [] : []
})

async function submitSupersede() {
  const target = supersedeTarget.value
  if (!target.id) return
  if (!isIdText(supersedeForm.newSopVersionId)) {
    proxy?.$modal.msgWarning('请填写数字形式的新 SOP 版本 ID')
    return
  }
  if (!supersedeForm.reason?.trim()) {
    proxy?.$modal.msgWarning('换版原因必填（留痕要求）')
    return
  }
  if (supersedeForm.newSopId && !isIdText(supersedeForm.newSopId)) {
    proxy?.$modal.msgWarning('新 SOP 主档 ID 必须是数字')
    return
  }
  supersedeSubmitting.value = true
  try {
    await supersedeTaskSop(props.taskId, target.id, {
      newSopVersionId: supersedeForm.newSopVersionId.trim(),
      newSopId: supersedeForm.newSopId?.trim() || undefined,
      reason: supersedeForm.reason.trim(),
    })
    proxy?.$modal.msgSuccess('换版成功，旧绑定已置 SUPERSEDED 留痕')
    supersedeVisible.value = false
    load()
  } finally {
    supersedeSubmitting.value = false
  }
}

/* ================= 基线冻结 ================= */

const freezeVisible = ref(false)
const freezeSubmitting = ref(false)
const freezeForm = reactive({ sopVersionId: '', remark: '' })

function handleOpenFreeze() {
  freezeForm.sopVersionId = ''
  freezeForm.remark = ''
  freezeVisible.value = true
}

async function submitFreeze() {
  if (freezeForm.sopVersionId && !isIdText(freezeForm.sopVersionId)) {
    proxy?.$modal.msgWarning('冻结锁定的 SOP 版本 ID 必须是数字')
    return
  }
  freezeSubmitting.value = true
  try {
    const res = await freezeTaskSop(props.taskId, {
      sopVersionId: freezeForm.sopVersionId?.trim() || undefined,
      remark: freezeForm.remark?.trim() || undefined,
    })
    const count = Number(res.data ?? 0)
    proxy?.$modal.msgSuccess(count > 0 ? `基线冻结完成，共冻结 ${count} 条绑定` : '没有待冻结的 ACTIVE 绑定')
    freezeVisible.value = false
    load()
  } finally {
    freezeSubmitting.value = false
  }
}
</script>

<template>
  <div v-loading="loading">
    <div class="section-title">
      <span>任务-SOP 版本绑定</span>
      <span class="section-actions">
        <el-switch v-model="includeHistory" active-text="含历史留痕" size="small" />
        <el-button v-if="canBind" type="primary" size="small" plain icon="Plus" @click="handleOpenBind">绑定 SOP</el-button>
        <el-button v-if="canBind" type="warning" size="small" plain @click="handleOpenFreeze">基线冻结</el-button>
      </span>
    </div>

    <el-alert v-if="!canQuery" type="warning" :closable="false" class="mb8">
      <template #title>当前账号缺少任务-SOP 绑定查询权限（pm:task:sop:query），未发起绑定列表请求。</template>
    </el-alert>
    <template v-else>
      <el-alert type="info" :closable="false" show-icon class="mb8">
        <template #title>
          绑定阶段可暂不锁版，锁版时机为<b>基线冻结</b>（写入 sop_version_id 与 frozen_at/frozen_by）；
          换版走 SUPERSEDED 留痕并另建 ACTIVE 行，禁静默修改历史绑定；释放/换版均不物理删除。
        </template>
      </el-alert>
      <el-table :data="bindings" border size="small" empty-text="暂无任务-SOP 绑定">
        <el-table-column label="SOP 主档" min-width="190" show-overflow-tooltip>
          <template #default="scope">{{ sopLabel(scope.row.sopId) }}</template>
        </el-table-column>
        <el-table-column label="锁定 SOP 版本" min-width="150" show-overflow-tooltip>
          <template #default="scope">
            <span v-if="scope.row.sopVersionId">#{{ scope.row.sopVersionId }}</span>
            <span v-else class="muted">未锁版（待基线冻结）</span>
          </template>
        </el-table-column>
        <el-table-column label="用途" prop="bindingPurpose" width="110" align="center" />
        <el-table-column label="必需/确认" width="110" align="center">
          <template #default="scope">{{ scope.row.requiredFlag ? '必需' : '可选' }} / {{ scope.row.ackRequired ? '须确认' : '无需确认' }}</template>
        </el-table-column>
        <el-table-column label="绑定原因" prop="bindingReason" min-width="150" show-overflow-tooltip />
        <el-table-column label="状态" width="100" align="center">
          <template #default="scope">
            <el-tag size="small" :type="statusTagType(scope.row.bindingStatus) as any">{{ statusLabel(scope.row.bindingStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="基线冻结" min-width="170">
          <template #default="scope">
            <span v-if="scope.row.frozenAt">{{ fmtTime(scope.row.frozenAt) }} / {{ scope.row.frozenBy || '-' }}</span>
            <span v-else class="muted">未冻结</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" align="center" fixed="right">
          <template #default="scope">
            <template v-if="canBind && scope.row.bindingStatus === 'ACTIVE'">
              <el-button link type="warning" @click="handleOpenSupersede(scope.row)">换版</el-button>
              <el-button link type="danger" @click="handleRelease(scope.row)">释放</el-button>
            </template>
            <span v-else>-</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="form-tip">
        多绑定/历史留痕：释放后置 RELEASED、换版后旧行置 SUPERSEDED，可在“含历史留痕”中追溯；任务-SOP 执行强控与阅读确认在 ESOP 执行侧落地。
      </div>
    </template>

    <el-dialog v-model="bindVisible" title="绑定 SOP" width="640px" append-to-body>
      <el-alert v-if="!canSopList" type="info" :closable="false" show-icon class="mb8">
        <template #title>SOP 选择器列表依赖 sop:standard:list/query/edit 权限或接口可用性，当前已允许直接手工输入 SOP 与版本 ID。</template>
      </el-alert>
      <el-alert v-if="sopError" type="warning" :closable="false" show-icon class="mb8">
        <template #title>{{ sopError }}</template>
      </el-alert>
      <el-form :model="bindForm" label-width="110px">
        <el-form-item label="SOP 主档" required>
          <el-select
            v-if="canSopList && sopOptions.length > 0"
            v-model="bindForm.sopId"
            filterable
            allow-create
            default-first-option
            placeholder="选择或输入 SOP ID"
            style="width: 100%"
            @change="handleBindSopChange"
          >
            <el-option v-for="item in sopOptions" :key="item.id" :label="item.label" :value="item.id" />
          </el-select>
          <el-input v-else v-model="bindForm.sopId" placeholder="数字形式的 SOP 主档 ID" clearable />
        </el-form-item>
        <el-form-item label="SOP 版本">
          <el-select
            v-model="bindForm.sopVersionId"
            filterable
            allow-create
            default-first-option
            clearable
            :loading="versionLoading"
            placeholder="可留空（基线冻结时锁定）或输入版本ID"
            style="width: 100%"
          >
            <el-option v-for="item in versionOptions" :key="item.id!" :label="versionLabel(item)" :value="String(item.id)" />
          </el-select>
          <div class="form-tip">
            绑定期可先传目标版本，但锁版以基线冻结为准；{{ bindForm.sopId && versionsError[bindForm.sopId] ? versionsError[bindForm.sopId] : '未加载到版本列表时可直接输入数字版本ID。' }}
          </div>
        </el-form-item>
        <el-form-item label="绑定用途">
          <el-input v-model="bindForm.bindingPurpose" placeholder="缺省 EXECUTE" maxlength="50" />
        </el-form-item>
        <el-form-item label="必需 / 确认">
          <el-radio-group v-model="bindForm.requiredFlag">
            <el-radio :value="1">必需</el-radio>
            <el-radio :value="0">可选</el-radio>
          </el-radio-group>
          <el-radio-group v-model="bindForm.ackRequired" class="ml16">
            <el-radio :value="0">无需确认</el-radio>
            <el-radio :value="1">执行前须确认</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="绑定原因">
          <el-input v-model="bindForm.bindingReason" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="可选" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="bindVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="bindSubmitting" @click="submitBind">确定</BzButton>
      </template>
    </el-dialog>

    <el-dialog v-model="supersedeVisible" title="SOP 绑定换版" width="600px" append-to-body>
      <el-alert type="warning" :closable="false" show-icon class="mb8">
        <template #title>
          换版将把旧绑定置为 SUPERSEDED 并新建 ACTIVE 绑定（不修改旧行 sop_version_id）；
          基线冻结后换版的新绑定不带 frozen 信息，需重新冻结。
        </template>
      </el-alert>
      <el-form :model="supersedeForm" label-width="110px">
        <el-form-item label="原绑定">
          <span>{{ sopLabel(supersedeTarget.sopId) }} / 版本 #{{ supersedeTarget.sopVersionId || '未锁版' }}</span>
        </el-form-item>
        <el-form-item label="目标 SOP 主档">
          <el-select
            v-if="canSopList && sopOptions.length > 0"
            v-model="supersedeForm.newSopId"
            filterable
            allow-create
            default-first-option
            placeholder="默认同原 SOP"
            style="width: 100%"
            @change="handleSupersedeSopChange"
          >
            <el-option v-for="item in sopOptions" :key="item.id" :label="item.label" :value="item.id" />
          </el-select>
          <el-input v-else v-model="supersedeForm.newSopId" placeholder="数字形式的 SOP 主档 ID，默认同原 SOP" clearable />
        </el-form-item>
        <el-form-item label="新 SOP 版本" required>
          <el-select
            v-model="supersedeForm.newSopVersionId"
            filterable
            allow-create
            default-first-option
            placeholder="选择或输入新版本 ID"
            style="width: 100%"
          >
            <el-option
              v-for="item in supersedeVersionOptions"
              :key="item.id!"
              :label="versionLabel(item)"
              :value="String(item.id)"
            />
          </el-select>
          <div v-if="supersedeForm.newSopId && versionsError[String(supersedeForm.newSopId)]" class="form-tip">
            {{ versionsError[String(supersedeForm.newSopId)] }}
          </div>
        </el-form-item>
        <el-form-item label="换版原因" required>
          <el-input v-model="supersedeForm.reason" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="必填留痕" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="supersedeVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="supersedeSubmitting" @click="submitSupersede">确定</BzButton>
      </template>
    </el-dialog>

    <el-dialog v-model="freezeVisible" title="任务-SOP 基线冻结" width="560px" append-to-body>
      <el-alert type="info" :closable="false" show-icon class="mb8">
        <template #title>
          冻结仅作用于当前 ACTIVE 且未冻结的绑定行；已有锁定版本的绑定不覆盖 sop_version_id；
          传入版本 ID 仅用于填写尚未锁版的绑定行。
        </template>
      </el-alert>
      <el-form :model="freezeForm" label-width="110px">
        <el-form-item label="锁定版本ID">
          <el-input v-model="freezeForm.sopVersionId" placeholder="可留空（已锁版的绑定保持原版本）" clearable />
        </el-form-item>
        <el-form-item label="冻结说明">
          <el-input v-model="freezeForm.remark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="可选，写入留痕" />
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="freezeVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="freezeSubmitting" @click="submitFreeze">确定</BzButton>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.mb8 {
  margin-bottom: 8px;
}
.ml16 {
  margin-left: 16px;
}
.section-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-weight: 600;
  margin: 14px 0 8px;
}
.section-actions {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-weight: normal;
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
.form-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
  margin-top: 4px;
}
</style>
