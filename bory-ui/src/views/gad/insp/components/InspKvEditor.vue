<template>
  <div class="insp-kv-editor">
    <div v-if="rows.length === 0" class="kv-empty">暂无配置，点击下方按钮添加</div>
    <div v-for="(row, index) in rows" :key="index" class="kv-row">
      <el-input
        v-model="row.key"
        :placeholder="keyPlaceholder"
        :disabled="disabled"
        clearable
      />
      <el-select
        :model-value="row.valueType"
        class="kv-type"
        :disabled="disabled"
        @change="(value: unknown) => onTypeChange(index, value)"
      >
        <el-option v-for="item in KV_TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select
        v-if="row.valueType === 'BOOLEAN'"
        v-model="row.value"
        class="kv-value"
        :disabled="disabled"
        placeholder="请选择"
      >
        <el-option label="是 (true)" value="true" />
        <el-option label="否 (false)" value="false" />
      </el-select>
      <el-input
        v-else
        v-model="row.value"
        class="kv-value"
        :placeholder="row.valueType === 'NUMBER' ? '数值' : valuePlaceholder"
        :disabled="disabled"
        clearable
      />
      <el-button
        type="danger"
        link
        :disabled="disabled"
        @click="removeRow(index)"
      >
        删除
      </el-button>
    </div>
    <el-button type="primary" link :disabled="disabled" @click="addRow">
      + {{ addLabel }}
    </el-button>
  </div>
</template>

<script setup lang="ts">
import type { InspKvRow, KvValueType } from '../config'

const props = withDefaults(
  defineProps<{
    keyPlaceholder?: string
    valuePlaceholder?: string
    addLabel?: string
    disabled?: boolean
  }>(),
  {
    keyPlaceholder: '参数名',
    valuePlaceholder: '参数值',
    addLabel: '添加配置',
    disabled: false
  }
)

const rows = defineModel<InspKvRow[]>({ required: true })

const KV_TYPE_OPTIONS: { label: string; value: KvValueType }[] = [
  { label: '文本', value: 'TEXT' },
  { label: '数值', value: 'NUMBER' },
  { label: '布尔', value: 'BOOLEAN' }
]

function addRow(): void {
  rows.value = [...rows.value, { key: '', valueType: 'TEXT', value: '' }]
}

function removeRow(index: number): void {
  rows.value = rows.value.filter((_row: InspKvRow, idx: number) => idx !== index)
}

function onTypeChange(index: number, rawValue: unknown): void {
  const valueType = String(rawValue || 'TEXT').toUpperCase() as KvValueType
  rows.value = rows.value.map((row: InspKvRow, idx: number) => {
    if (idx !== index) return row
    let value = row.value
    if (valueType === 'BOOLEAN') {
      const normalized = String(value ?? '').trim().toLowerCase()
      if (normalized === '0' || normalized === 'false') value = 'false'
      else value = 'true'
    }
    return { ...row, valueType, value }
  })
}
</script>

<style scoped>
.insp-kv-editor {
  width: 100%;
}

.kv-empty {
  margin-bottom: 6px;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}

.kv-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 96px minmax(0, 1fr) 48px;
  gap: 8px;
  align-items: center;
  margin-bottom: 8px;
}

.kv-type,
.kv-value {
  width: 100%;
}
</style>
