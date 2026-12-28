<script setup lang="ts" name="EsopHandlerSelect">
/**
 * 处理人选择（FE-06 通用）
 *
 * - 数据源：/system/user/options 远程模糊搜索（按账号，最小字段只读选项端点）
 * - v-model 为用户ID字符串（服务端 Long 序列化为字符串，避免精度丢失）
 * - U04 口径：SOP 类默认处理人应取 sop_master.owner_user_id；owner 查询接口无载体，
 *   调用方传入 defaultHandler 时作为初始值并展示来源提示
 */
import { listUserOptions } from '@/api/system/access/user'
import type { User } from '@/types/api/system/access/user'

const props = defineProps<{
  modelValue?: string
  placeholder?: string
}>()

const emit = defineEmits<{ (e: 'update:modelValue', v?: string): void }>()

const options = ref<User[]>([])
const loading = ref(false)

function loadUsers(keyword?: string) {
  loading.value = true
  listUserOptions({ pageNum: 1, pageSize: 20, userName: keyword || undefined })
    .then((res) => {
      options.value = res.rows || []
    })
    .finally(() => {
      loading.value = false
    })
}

function handleChange(v?: string) {
  emit('update:modelValue', v)
}

watch(
  () => props.modelValue,
  (v: string | undefined) => {
    // 回显选中人但选项里没有时补拉一次（仅一次近似，失败不阻塞表单）
    if (v && !options.value.some((u: User) => String(u.userId) === v)) {
      loadUsers()
    }
  },
)

onMounted(() => loadUsers())

defineExpose({ loadUsers })
</script>

<template>
  <el-select
    :model-value="modelValue"
    filterable
    remote
    clearable
    :remote-method="loadUsers"
    :loading="loading"
    :placeholder="placeholder || '搜索账号选择处理人'"
    style="width: 100%"
    @change="handleChange"
  >
    <el-option
      v-for="u in options"
      :key="String(u.userId)"
      :label="(u.userName || '') + (u.jobCode ? '（' + u.jobCode + '）' : '')"
      :value="String(u.userId)"
    />
  </el-select>
</template>
