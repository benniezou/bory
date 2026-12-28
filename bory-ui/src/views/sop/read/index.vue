<script setup lang="ts" name="SopRead">
/**
 * SOP 阅读签收（FE-01 交付：查看与签收记录）——菜单 component: sop/read/index，权限 sop:read:ack。
 *
 * 基线口径：
 * - W04：员工身份一律取服务端登录态，请求体自报无效（本页不传员工ID）；
 * - 四表分离：阅读记录 sop_read_record 与签收 sop_read_ack 分离，本页分 tab 呈现；
 * - 阅读上报/签收仅允许当前 EFFECTIVE 版本（后端强校验）；
 * - 内容按 sop_content_snapshot 快照还原展示（验收 7），不读当前最新内容。
 *
 * 支持 URL 参数直达：?versionId=xxx（ESOP 现场页跳转场景）。
 */
import type { SopReadAck, SopReadRecord } from '@/api/sop/types'
import { ackVersion, getReadVersionContent, listMyAcks, listPendingAcks, listReadRecords, listReadStandards, reportView, type SopReadStandardOption } from '@/api/sop/read'
import { parseContentSnapshot } from '../shared'
import SnapshotViewer from '../components/SnapshotViewer.vue'
import { checkPermi } from '@/utils/permission'
import { useRoute } from 'vue-router'

const { proxy } = getCurrentInstance() as any
const route = useRoute()
const { sop_ack_status, sop_read_channel, sop_ack_expire_reason } = useDict('sop_ack_status', 'sop_read_channel', 'sop_ack_expire_reason')

const activeTab = ref('view')
const canManageRead = computed(() => checkPermi(['sop:standard:list']))

// ===== 版本选择（员工侧只读接口：仅 ACTIVE 主档 + EFFECTIVE 当前有效版本） =====
const candidates = ref<SopReadStandardOption[]>([])
const pickedVersionId = ref<string>('')
const versionLabel = computed(() => {
  const hit = candidates.value.find((c: SopReadStandardOption) => c.currentEffectiveVersionId === pickedVersionId.value)
  return hit ? `${hit.sopCode} ${hit.sopName || ''}（${hit.currentVersionNo || ''}）` : pickedVersionId.value
})
const channel = ref('PC')

function loadCandidates() {
  listReadStandards()
    .then((res) => {
      candidates.value = res.data || []
      if (!pickedVersionId.value) {
        const fromQuery = typeof route.query.versionId === 'string' ? route.query.versionId : ''
        pickedVersionId.value = fromQuery || candidates.value[0]?.currentEffectiveVersionId || ''
        if (pickedVersionId.value) openVersion()
      }
    })
    .catch(() => {
      candidates.value = []
    })
}

// ===== 内容查看 + 阅读上报 =====
const contentLoading = ref(false)
const snapshot = ref<any>(null)
const ackState = ref<SopReadAck | null>(null)
const ackSubmitting = ref(false)

async function openVersion() {
  if (!pickedVersionId.value) return
  contentLoading.value = true
  snapshot.value = null
  ackState.value = null
  try {
    const res = await getReadVersionContent(pickedVersionId.value)
    snapshot.value = res.data || null
    // 阅读上报（isAuthenticated 即可；仅 EFFECTIVE 可上报，失败不打断查看）
    await reportView({ versionId: pickedVersionId.value, channel: channel.value }).catch(() => null)
    const ackRes = await listMyAcks({ pageNum: 1, pageSize: 100 })
    ackState.value = (ackRes.rows || []).find((a: SopReadAck) => a.sopVersionId === pickedVersionId.value) || null
  } catch {
    proxy?.$modal.msgWarning('无法加载版本内容快照：仅当前生效版本可查看，或该版本尚未生成快照。')
  } finally {
    contentLoading.value = false
  }
}

const snapshotParsed = computed(() => parseContentSnapshot(snapshot.value?.content))

async function handleAck() {
  if (!pickedVersionId.value) return
  ackSubmitting.value = true
  try {
    const res = await ackVersion({ versionId: pickedVersionId.value, channel: channel.value })
    ackState.value = res.data || null
    proxy?.$modal.msgSuccess('签收成功（身份取服务端登录态，W04）')
  } finally {
    ackSubmitting.value = false
  }
}

// ===== 我的签收 =====
const acksLoading = ref(false)
const acks = ref<SopReadAck[]>([])
const acksTotal = ref(0)
const acksQuery = reactive({ pageNum: 1, pageSize: 10, ackStatus: '' })
function loadAcks() {
  acksLoading.value = true
  listMyAcks({ ...acksQuery, ackStatus: acksQuery.ackStatus || undefined })
    .then((res) => {
      acks.value = res.rows || []
      acksTotal.value = res.total || 0
    })
    .finally(() => (acksLoading.value = false))
}

// ===== 阅读记录（管理侧，sop:standard:list） =====
const recLoading = ref(false)
const records = ref<SopReadRecord[]>([])
const recTotal = ref(0)
const recQuery = reactive<Record<string, any>>({ pageNum: 1, pageSize: 10, sopVersionId: '', channel: '' })
function loadRecords() {
  recLoading.value = true
  listReadRecords({ ...recQuery, sopVersionId: recQuery.sopVersionId || undefined, channel: recQuery.channel || undefined })
    .then((res) => {
      records.value = res.rows || []
      recTotal.value = res.total || 0
    })
    .finally(() => (recLoading.value = false))
}

// ===== 未签收监控 =====
const pendLoading = ref(false)
const pending = ref<SopReadAck[]>([])
const pendTotal = ref(0)
const pendVersion = ref('')
const pendQuery = reactive({ pageNum: 1, pageSize: 10 })
function loadPending() {
  if (!pendVersion.value) {
    pending.value = []
    pendTotal.value = 0
    return
  }
  pendLoading.value = true
  listPendingAcks(pendVersion.value, { ...pendQuery })
    .then((res) => {
      pending.value = res.rows || []
      pendTotal.value = res.total || 0
    })
    .finally(() => (pendLoading.value = false))
}

watch(activeTab, (tab: string) => {
  if (tab === 'my') loadAcks()
  if (tab === 'records') loadRecords()
  if (tab === 'pending' && pendVersion.value) loadPending()
})

loadCandidates()
</script>

<template>
  <div class="app-container">
    <el-tabs v-model="activeTab">
      <el-tab-pane label="查看与签收" name="view">
        <el-form inline>
          <el-form-item label="生效版本">
            <el-select v-model="pickedVersionId" filterable placeholder="选择当前生效版本" style="width: 320px" @change="openVersion">
              <el-option v-for="c in candidates" :key="c.currentEffectiveVersionId" :label="`${c.sopCode} ${c.sopName}（${c.currentVersionNo || ''}）`" :value="c.currentEffectiveVersionId!" />
            </el-select>
          </el-form-item>
          <el-form-item label="渠道">
            <el-select v-model="channel" style="width: 130px">
              <el-option v-for="d in sop_read_channel" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button
              v-hasPermi="['sop:read:ack']"
              type="primary"
              :disabled="!pickedVersionId || ackState?.ackStatus === 'ACKED'"
              :loading="ackSubmitting"
              @click="handleAck"
            >
              {{ ackState?.ackStatus === 'ACKED' ? '已签收' : '签收确认' }}
            </el-button>
          </el-form-item>
        </el-form>
        <el-alert type="info" :closable="false" show-icon style="margin-bottom: 10px" title="进入查看即自动上报阅读记录（仅当前生效版本）；签收与阅读分表记录（四表分离），互不代写。" />
        <div v-loading="contentLoading">
          <el-descriptions v-if="snapshotParsed" :column="3" border size="small" style="margin-bottom: 10px">
            <el-descriptions-item label="版本">{{ versionLabel }}</el-descriptions-item>
            <el-descriptions-item label="内容哈希">{{ snapshot?.contentHash || '-' }}</el-descriptions-item>
            <el-descriptions-item label="签收状态">
              <dict-tag v-if="ackState" :options="sop_ack_status" :value="ackState.ackStatus" />
              <el-tag v-else type="warning" size="small">待签收</el-tag>
            </el-descriptions-item>
          </el-descriptions>
          <SnapshotViewer :snapshot="snapshot" />
        </div>
      </el-tab-pane>

      <el-tab-pane label="我的签收" name="my">
        <el-form inline>
          <el-form-item label="状态">
            <el-select v-model="acksQuery.ackStatus" clearable placeholder="全部" style="width: 120px" @change="((acksQuery.pageNum = 1), loadAcks())">
              <el-option v-for="d in sop_ack_status" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
        </el-form>
        <el-table v-loading="acksLoading" :data="acks" border size="small">
          <el-table-column label="SOP 版本" prop="sopVersionId" min-width="150" show-overflow-tooltip />
          <el-table-column label="状态" width="90" align="center">
            <template #default="scope"><dict-tag :options="sop_ack_status" :value="scope.row.ackStatus" /></template>
          </el-table-column>
          <el-table-column label="签收时间" prop="ackedTime" width="160" align="center" />
          <el-table-column label="渠道" width="100" align="center">
            <template #default="scope"><dict-tag :options="sop_read_channel" :value="scope.row.channel" /></template>
          </el-table-column>
          <el-table-column label="过期时间" prop="expiredAt" width="160" align="center">
            <template #default="scope">{{ scope.row.expiredAt || '-' }}</template>
          </el-table-column>
          <el-table-column label="过期原因" width="110" align="center">
            <template #default="scope">
              <dict-tag v-if="scope.row.expireReason" :options="sop_ack_expire_reason" :value="scope.row.expireReason" />
              <span v-else>-</span>
            </template>
          </el-table-column>
        </el-table>
        <pagination v-show="acksTotal > 0" v-model:page="acksQuery.pageNum" v-model:limit="acksQuery.pageSize" :total="acksTotal" @pagination="loadAcks" />
      </el-tab-pane>

      <el-tab-pane v-if="canManageRead" label="阅读记录" name="records">
        <el-form inline>
          <el-form-item label="版本ID">
            <el-input v-model="recQuery.sopVersionId" placeholder="可选" clearable style="width: 180px" @keyup.enter="((recQuery.pageNum = 1), loadRecords())" />
          </el-form-item>
          <el-form-item label="渠道">
            <el-select v-model="recQuery.channel" clearable placeholder="全部" style="width: 130px">
              <el-option v-for="d in sop_read_channel" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="((recQuery.pageNum = 1), loadRecords())">查询</el-button>
          </el-form-item>
        </el-form>
        <el-table v-loading="recLoading" :data="records" border size="small">
          <el-table-column label="员工" prop="employeeId" width="130" show-overflow-tooltip />
          <el-table-column label="阅读日期" prop="readDate" width="110" align="center" />
          <el-table-column label="首次" prop="firstViewAt" width="160" align="center" />
          <el-table-column label="最近" prop="lastViewAt" width="160" align="center" />
          <el-table-column label="次数" prop="viewCount" width="70" align="center" />
          <el-table-column label="渠道" width="100" align="center">
            <template #default="scope"><dict-tag :options="sop_read_channel" :value="scope.row.channel" /></template>
          </el-table-column>
          <el-table-column label="版本ID" prop="sopVersionId" min-width="140" show-overflow-tooltip />
        </el-table>
        <pagination v-show="recTotal > 0" v-model:page="recQuery.pageNum" v-model:limit="recQuery.pageSize" :total="recTotal" @pagination="loadRecords" />
      </el-tab-pane>

      <el-tab-pane v-if="canManageRead" label="未签收监控" name="pending">
        <el-form inline>
          <el-form-item label="生效版本">
            <el-select v-model="pendVersion" filterable placeholder="选择版本" style="width: 320px" @change="((pendQuery.pageNum = 1), loadPending())">
              <el-option v-for="c in candidates" :key="c.currentEffectiveVersionId" :label="`${c.sopCode} ${c.sopName}（${c.currentVersionNo || ''}）`" :value="c.currentEffectiveVersionId!" />
            </el-select>
          </el-form-item>
        </el-form>
        <el-table v-loading="pendLoading" :data="pending" border size="small">
          <el-table-column label="员工" prop="employeeId" min-width="140" show-overflow-tooltip />
          <el-table-column label="状态" width="90" align="center">
            <template #default="scope"><dict-tag :options="sop_ack_status" :value="scope.row.ackStatus" /></template>
          </el-table-column>
          <el-table-column label="过期时限" prop="expiredAt" width="160" align="center">
            <template #default="scope">{{ scope.row.expiredAt || '-' }}</template>
          </el-table-column>
        </el-table>
        <pagination v-show="pendTotal > 0" v-model:page="pendQuery.pageNum" v-model:limit="pendQuery.pageSize" :total="pendTotal" @pagination="loadPending" />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>
