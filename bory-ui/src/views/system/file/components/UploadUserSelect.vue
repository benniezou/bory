<template>
  <el-select
    v-model="value"
    filterable
    remote
    reserve-keyword
    clearable
    :placeholder="placeholder"
    :disabled="disabled"
    :remote-method="remoteSearch"
    :loading="loading"
    style="width: 100%"
    @visible-change="handleVisible"
  >
    <el-option
      v-for="user in options"
      :key="user.userId"
      :label="displayLabel(user)"
      :value="user.userId"
    />
  </el-select>
</template>

<script setup lang="ts">
import { adminSearchUploadUsers, type FileUploadUserOptionVO } from '@/api/common/file'

/**
 * 文件上传人员远程选择器：按姓名/工号搜索 sys_user，值为 userId。
 * 选项展示「姓名（工号）」，重名用户可通过工号区分；不过滤账号状态以覆盖历史上传人。
 */
const props = withDefaults(
  defineProps<{
    placeholder?: string
    disabled?: boolean
  }>(),
  { placeholder: '输入姓名或工号搜索', disabled: false }
)

const model = defineModel<string | null | undefined>()

const options = ref<FileUploadUserOptionVO[]>([])
const loading = ref(false)

const value = computed({
  get: () => model.value ?? undefined,
  set: (val: string | undefined) => {
    model.value = val || undefined
  }
})

let debounceTimer: ReturnType<typeof setTimeout> | undefined
let searchSeq = 0

function displayLabel(user: FileUploadUserOptionVO): string {
  const name = (user.cnName || '').trim()
  const jobCode = (user.jobCode || '').trim()
  if (name && jobCode) return `${name}（${jobCode}）`
  return name || jobCode || user.userId
}

function mergeOptions(rows: FileUploadUserOptionVO[]): FileUploadUserOptionVO[] {
  const merged: FileUploadUserOptionVO[] = []
  const seen = new Set<string>()
  const selected = options.value.find((user: FileUploadUserOptionVO) => user.userId === model.value)
  if (selected) {
    seen.add(selected.userId)
    merged.push(selected)
  }
  for (const row of rows) {
    if (!seen.has(row.userId)) {
      seen.add(row.userId)
      merged.push(row)
    }
  }
  return merged
}

async function doSearch(keyword: string): Promise<void> {
  const kw = keyword.trim()
  const seq = ++searchSeq
  loading.value = true
  try {
    const rows = await adminSearchUploadUsers(kw)
    if (seq !== searchSeq) return
    options.value = mergeOptions(rows)
  } catch {
    if (seq === searchSeq && options.value.length === 0) {
      options.value = []
    }
  } finally {
    if (seq === searchSeq) loading.value = false
  }
}

function remoteSearch(keyword: string): void {
  if (debounceTimer) clearTimeout(debounceTimer)
  debounceTimer = setTimeout(() => {
    void doSearch(keyword)
  }, 300)
}

function handleVisible(visible: boolean): void {
  if (visible && options.value.length === 0) {
    void doSearch('')
  }
}

onBeforeUnmount(() => {
  if (debounceTimer) clearTimeout(debounceTimer)
})
</script>
