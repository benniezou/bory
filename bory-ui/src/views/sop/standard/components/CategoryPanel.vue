<script setup lang="ts" name="SopCategoryPanel">
import BzButton from '@/components/Bz/BzButton/BzButton.vue'
/**
 * SOP 分类目录管理（标准页页内 tab；菜单未注册，见交付报告菜单项建议）
 * 多级树 + 同级排序；同父同名由 Service 层防护；接口返回平铺列表，树由前端按 parentId 组装。
 */
import type { SopCategory } from '@/api/sop/types'
import { addCategory, delCategory, listCategory, updateCategory } from '@/api/sop/category'
import { buildCategoryTree } from '../../shared'

const { proxy } = getCurrentInstance() as any
const { sop_category_status } = useDict('sop_category_status')

const loading = ref(false)
const flat = ref<SopCategory[]>([])
const tree = computed(() => buildCategoryTree(flat.value))
const filterText = ref('')
const treeRef = ref()

function load() {
  loading.value = true
  listCategory()
    .then((res) => (flat.value = res.data || []))
    .finally(() => (loading.value = false))
}
load()

watch(filterText, (v: string) => treeRef.value?.filter(v))
function filterNode(value: string, data: any) {
  if (!value) return true
  return String(data.label).includes(value)
}

// ===== 新增 / 编辑 =====
const formVisible = ref(false)
const formRef = ref()
const submitting = ref(false)
const form = reactive<SopCategory>({
  id: undefined,
  version: undefined,
  categoryCode: undefined,
  categoryName: undefined,
  parentId: undefined,
  sortNo: 1,
  status: 'ENABLED',
})
const rules = {
  categoryCode: [{ required: true, message: '分类编码必填（全局唯一）', trigger: 'blur' }],
  categoryName: [{ required: true, message: '分类名称必填', trigger: 'blur' }],
}
function openAdd(parent?: SopCategory) {
  Object.assign(form, { id: undefined, version: undefined, categoryCode: undefined, categoryName: undefined, parentId: parent?.id, sortNo: 1, status: 'ENABLED' })
  formVisible.value = true
  nextTick(() => formRef.value?.clearValidate())
}
function openEdit(node: SopCategory) {
  Object.assign(form, { ...node })
  formVisible.value = true
  nextTick(() => formRef.value?.clearValidate())
}
async function submitForm() {
  const valid = await formRef.value.validate().then(() => true).catch(() => false)
  if (!valid) return
  submitting.value = true
  try {
    if (form.id) {
      await updateCategory({ ...form })
      proxy?.$modal.msgSuccess('分类已更新')
    } else {
      await addCategory({ ...form })
      proxy?.$modal.msgSuccess('分类已新增')
    }
    formVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}
function handleDelete(node: SopCategory) {
  proxy?.$modal
    .confirm(`确认删除分类「${node.categoryName}」？（逻辑删除；子节点与在用 SOP 由服务端校验）`)
    .then(() => delCategory(node.id!))
    .then(() => {
      proxy?.$modal.msgSuccess('已删除')
      load()
    })
    .catch(() => {})
}
</script>

<template>
  <el-row :gutter="16">
    <el-col :span="14">
      <el-input v-model="filterText" placeholder="过滤分类名/编码" clearable style="margin-bottom: 8px" />
      <el-tree
        ref="treeRef"
        v-loading="loading"
        :data="tree"
        node-key="id"
        :props="{ label: 'label', children: 'children' }"
        :filter-node-method="filterNode"
        default-expand-all
        highlight-current
      >
        <template #default="{ data }">
          <span class="tree-node">
            <span>{{ data.label }}</span>
            <el-tag v-if="data.raw.status !== 'ENABLED'" size="small" type="info">停用</el-tag>
            <span class="tree-ops">
              <el-button v-hasPermi="['sop:standard:add']" link type="primary" @click.stop="openAdd(data.raw)">加子级</el-button>
              <el-button v-hasPermi="['sop:standard:edit']" link type="primary" @click.stop="openEdit(data.raw)">编辑</el-button>
              <el-button v-hasPermi="['sop:standard:edit']" link type="danger" @click.stop="handleDelete(data.raw)">删除</el-button>
            </span>
          </span>
        </template>
      </el-tree>
    </el-col>
    <el-col :span="10">
      <el-alert type="info" :closable="false" show-icon title="分类为多级树（作业/检验/安全/设备…），非固定 6 值字典；同级排序 sortNo，仅启用节点可被 SOP 选用；分类+风险是审核策略三层解析的输入。" />
    </el-col>

    <el-dialog v-model="formVisible" :title="form.id ? '编辑分类' : '新增分类'" width="480px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="父分类">
          <el-tree-select
            v-model="form.parentId"
            :data="tree"
            :props="{ label: 'label', children: 'children' }"
            node-key="id"
            check-strictly
            clearable
            placeholder="留空为顶级"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="分类编码" prop="categoryCode">
          <el-input v-model="form.categoryCode" placeholder="全局唯一" maxlength="64" />
        </el-form-item>
        <el-form-item label="分类名称" prop="categoryName">
          <el-input v-model="form.categoryName" placeholder="同父同名将被服务端拒绝" maxlength="100" />
        </el-form-item>
        <el-form-item label="同级排序">
          <el-input-number v-model="form.sortNo" :min="0" />
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option v-for="d in sop_category_status" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <BzButton @click="formVisible = false">取消</BzButton>
        <BzButton variant="primary" :loading="submitting" @click="submitForm">保存</BzButton>
      </template>
    </el-dialog>
  </el-row>
</template>

<style scoped>
.tree-node {
  display: flex;
  align-items: center;
  gap: 6px;
  width: 100%;
}
.tree-ops {
  margin-left: auto;
  padding-right: 8px;
}
</style>
