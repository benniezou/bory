<template>
  <div class="app-container number-designer">
    <div class="designer-header">
      <div class="title-wrap">
        <el-button link icon="ArrowLeft" @click="goBack">返回列表</el-button>
        <span class="title">{{ isEdit ? `编辑规则 ${rule.ruleCode} V${rule.version}` : '新增编码规则' }}</span>
        <el-tag v-if="rule.status !== undefined" :type="statusTagType" size="small">{{ statusLabel }}</el-tag>
      </div>
      <div class="action-wrap">
        <el-button icon="CircleCheck" @click="handleValidate">校验规则</el-button>
        <el-button type="primary" icon="DocumentChecked" @click="handleSave">保存草稿</el-button>
        <el-button type="success" icon="Upload" :disabled="!rule.id" @click="handlePublish">发布</el-button>
      </div>
    </div>

    <el-row :gutter="12">
      <!-- 左侧配置区 -->
      <el-col :span="16">
        <!-- 区域 A：基本信息 -->
        <el-card shadow="never" class="section-card">
          <template #header><span class="section-title">A · 基本信息</span></template>
          <el-form :model="rule" label-width="96px" size="default" class="compact-form">
            <el-row :gutter="12">
              <el-col :span="12">
                <el-form-item label="规则编码" required>
                  <el-input v-model="rule.ruleCode" :disabled="isEdit" placeholder="如 PURCHASE_ORDER" maxlength="64" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="规则名称" required>
                  <el-input v-model="rule.ruleName" placeholder="如 采购订单编码规则" maxlength="100" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="业务类型" required>
                  <el-select v-model="rule.businessType" filterable allow-create default-first-option
                             placeholder="如 PURCHASE_ORDER" style="width: 100%" @change="onBusinessTypeChange">
                    <el-option v-for="item in businessOptions" :key="item.value || item.code" :label="item.label" :value="item.value || item.code" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="优先级">
                  <el-input-number v-model="rule.priority" :min="0" :max="9999" controls-position="right" style="width: 100%" />
                  <div class="field-tip">数字越小优先级越高，同优先级多条规则命中会拒绝发号</div>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="生效时间">
                  <el-date-picker v-model="rule.effectiveTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss"
                                  placeholder="留空立即生效" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="失效时间">
                  <el-date-picker v-model="rule.expireTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss"
                                  placeholder="留空长期有效" style="width: 100%" />
                </el-form-item>
              </el-col>
            </el-row>

            <el-divider content-position="left">适用条件（按业务上下文自动选择规则）</el-divider>
            <el-row v-for="(cond, idx) in conditions" :key="idx" :gutter="8" class="condition-row">
              <el-col :span="8">
                <el-select v-model="cond.field" filterable placeholder="选择条件字段" style="width: 100%">
                  <el-option v-for="f in conditionFields" :key="f.field" :label="`${f.label} (${f.field})`" :value="f.field" />
                </el-select>
              </el-col>
              <el-col :span="6">
                <el-select v-model="cond.operator" style="width: 100%">
                  <el-option label="等于" value="EQ" />
                  <el-option label="不等于" value="NE" />
                  <el-option label="属于" value="IN" />
                  <el-option label="不属于" value="NOT_IN" />
                  <el-option label="为空" value="IS_NULL" />
                  <el-option label="不为空" value="NOT_NULL" />
                </el-select>
              </el-col>
              <el-col :span="8">
                <el-input v-model="cond.value" :disabled="cond.operator === 'IS_NULL' || cond.operator === 'NOT_NULL'"
                          placeholder="值（IN 用英文逗号分隔）" />
              </el-col>
              <el-col :span="2">
                <el-button link type="danger" icon="Delete" @click="conditions.splice(idx, 1)" />
              </el-col>
            </el-row>
            <el-button link type="primary" icon="Plus" @click="addCondition">添加条件</el-button>
            <div class="field-tip">留空表示无条件匹配（默认规则）；字段必须来自编码字段目录。</div>
          </el-form>
        </el-card>

        <!-- 区域 B：片段编辑器 -->
        <el-card shadow="never" class="section-card">
          <template #header>
            <div class="card-header-row">
              <span class="section-title">B · 编码片段（按顺序拼接）</span>
              <el-button type="primary" plain size="small" icon="Plus" @click="segmentDialog.visible = true">添加片段</el-button>
            </div>
          </template>
          <el-table :data="segments" border size="small" row-key="segmentCode">
            <el-table-column label="#" prop="segmentOrder" width="50" align="center" />
            <el-table-column label="类型" width="110" align="center">
              <template #default="scope">
                <el-tag size="small" :type="segmentTagType(scope.row.segmentType)">{{ labelOf(segmentTypes, scope.row.segmentType) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="参数" min-width="260">
              <template #default="scope">
                <!-- FIXED -->
                <el-input v-if="scope.row.segmentType === 'FIXED'" v-model="scope.row.segmentValue" size="small" maxlength="64" placeholder="固定文本，如 PO" />
                <!-- SEPARATOR -->
                <el-select v-else-if="scope.row.segmentType === 'SEPARATOR'" v-model="scope.row.segmentValue" size="small" style="width: 100%">
                  <el-option v-for="sep in separators" :key="sep" :label="sep" :value="sep" />
                </el-select>
                <!-- DATE -->
                <el-select v-else-if="scope.row.segmentType === 'DATE'" v-model="scope.row.formatPattern" size="small" style="width: 100%">
                  <el-option v-for="item in dateFormats" :key="item.value" :label="`${item.value} (${item.label})`" :value="item.value" />
                </el-select>
                <!-- 字段类片段 -->
                <div v-else-if="fieldSegmentTypes.includes(scope.row.segmentType)" class="param-group">
                  <el-select v-model="scope.row.sourceField" size="small" filterable placeholder="来源字段" style="width: 60%">
                    <el-option v-for="f in fieldOptions" :key="f.field" :label="`${f.label} (${f.field})`" :value="f.field" />
                  </el-select>
                  <el-button v-if="scope.row.segmentType === 'MAPPING'" link type="primary" size="small" @click="openMapping(scope.row)">映射字典</el-button>
                </div>
                <!-- SEQUENCE -->
                <span v-else-if="scope.row.segmentType === 'SEQUENCE'" class="tip-text">长度/起始/步长在区域 C 配置</span>
              </template>
            </el-table-column>
            <el-table-column label="启用" width="70" align="center">
              <template #default="scope">
                <el-switch v-model="scope.row.enabled" :active-value="1" :inactive-value="0" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="150" align="center">
              <template #default="scope">
                <el-button link icon="Top" :disabled="scope.$index === 0" @click="moveSegment(scope.$index, -1)" />
                <el-button link icon="Bottom" :disabled="scope.$index === segments.length - 1" @click="moveSegment(scope.$index, 1)" />
                <el-button link type="danger" icon="Delete" @click="removeSegment(scope.$index)" />
              </template>
            </el-table-column>
          </el-table>
          <el-alert class="mt8" type="info" :closable="false" show-icon
                    title="必须有且只有一个流水号片段；日期片段粒度不得粗于重置周期（如按月重置需包含 MM）。" />
        </el-card>

        <!-- 区域 C：流水号配置 -->
        <el-card shadow="never" class="section-card">
          <template #header><span class="section-title">C · 流水号配置</span></template>
          <el-form :model="rule" label-width="96px" size="default" class="compact-form">
            <el-row :gutter="12">
              <el-col :span="8">
                <el-form-item label="重置周期">
                  <el-select v-model="rule.resetType" style="width: 100%">
                    <el-option v-for="item in resetTypes" :key="item.code || item.value" :label="item.label" :value="item.code || item.value" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="流水范围">
                  <el-select v-model="rule.sequenceScope" style="width: 100%">
                    <el-option v-for="item in sequenceScopes" :key="item.code || item.value" :label="item.label" :value="item.code || item.value" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="起始值">
                  <el-input-number v-model="rule.sequenceStart" :min="1" controls-position="right" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="递增步长">
                  <el-input-number v-model="rule.sequenceStep" :min="1" controls-position="right" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="显示长度">
                  <el-input-number v-model="rule.sequenceLength" :min="1" :max="18" controls-position="right" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="最大值">
                  <el-input-number v-model="rule.sequenceMax" :min="1" controls-position="right"
                                   placeholder="留空不限" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="8">
                <el-form-item label="超长策略">
                  <el-select v-model="rule.overflowPolicy" style="width: 100%">
                    <el-option label="报错（ERROR）" value="ERROR" />
                    <el-option label="扩展位数（EXPAND）" value="EXPAND" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="16" v-if="rule.sequenceScope === 'CUSTOM'">
                <el-form-item label="范围字段">
                  <el-select v-model="scopeFields" multiple filterable placeholder="选择参与流水隔离的字段" style="width: 100%">
                    <el-option v-for="f in scopeFieldOptions" :key="f.field" :label="`${f.label} (${f.field})`" :value="f.field" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>
        </el-card>
      </el-col>

      <!-- 右侧预览区 -->
      <el-col :span="8">
        <el-card shadow="never" class="section-card preview-card">
          <template #header><span class="section-title">D · 实时预览（不消耗流水号）</span></template>
          <div class="preview-result">
            <span class="preview-code">{{ previewCode || '—' }}</span>
          </div>
          <el-alert v-if="previewError" type="error" :title="previewError" :closable="false" show-icon class="mt8" />

          <el-divider content-position="left">模拟业务上下文</el-divider>
          <el-form label-width="110px" size="small" class="compact-form">
            <el-form-item v-for="f in previewContextFields" :key="f.field" :label="f.label">
              <el-input v-model="contextValues[f.field]" :placeholder="`[${f.field}]`" @input="schedulePreview" />
            </el-form-item>
          </el-form>
          <div class="field-tip">未填写的字段在预览中显示为 [field] 占位符，属正常现象。</div>

          <el-divider content-position="left">片段拆解</el-divider>
          <div class="segment-pieces">
            <el-tag v-for="(piece, idx) in previewPieces" :key="idx" size="small" class="piece-tag" :type="piece.type">
              {{ piece.value }}
            </el-tag>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 添加片段对话框 -->
    <el-dialog v-model="segmentDialog.visible" title="添加编码片段" width="420px" append-to-body>
      <el-form label-width="80px">
        <el-form-item label="片段类型">
          <el-select v-model="segmentDialog.type" style="width: 100%">
            <el-option v-for="item in segmentTypes" :key="item.code" :label="`${item.label}（${item.code}）`" :value="item.code" />
          </el-select>
        </el-form-item>
        <el-alert v-if="segmentDialog.type === 'SEQUENCE' && hasSequence" type="warning" :closable="false" show-icon
                  title="已存在流水号片段，每条规则只允许一个。" />
      </el-form>
      <template #footer>
        <el-button @click="segmentDialog.visible = false">取消</el-button>
        <el-button type="primary" @click="addSegment">添加</el-button>
      </template>
    </el-dialog>

    <!-- 映射字典对话框 -->
    <el-dialog v-model="mappingDialog.visible" title="映射字典（原值 → 编码值）" width="460px" append-to-body>
      <el-table :data="mappingDialog.rows" border size="small">
        <el-table-column label="业务原值">
          <template #default="scope"><el-input v-model="scope.row.key" size="small" /></template>
        </el-table-column>
        <el-table-column label="编码值">
          <template #default="scope"><el-input v-model="scope.row.value" size="small" /></template>
        </el-table-column>
        <el-table-column width="60" align="center">
          <template #default="scope">
            <el-button link type="danger" icon="Delete" @click="mappingDialog.rows.splice(scope.$index, 1)" />
          </template>
        </el-table-column>
      </el-table>
      <el-button link type="primary" icon="Plus" class="mt8" @click="mappingDialog.rows.push({ key: '', value: '' })">添加映射</el-button>
      <template #footer>
        <el-button @click="mappingDialog.visible = false">取消</el-button>
        <el-button type="primary" @click="applyMapping">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="NumberRuleDesigner">
import { computed, onMounted, reactive, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import {
  addRule, getDateFormats, getResetTypes, getRule, getSegmentTypes, getSequenceScopes,
  listBusinessTypes, listFields, previewNumber, publishRule, updateRule, validateRule
} from '@/api/system/number';
import type { NumberCondition, NumberConditionConfig, SysNumberRule, SysNumberRuleSegment } from '@/api/system/number.types';
import { RULE_STATUS } from '@/api/system/number.types';

const route = useRoute();
const router = useRouter();
const { proxy } = getCurrentInstance();

const separators = ['-', '_', '.', '/'];
const fieldSegmentTypes = ['COMPANY', 'SITE', 'DEPARTMENT', 'CATEGORY', 'FIELD', 'MAPPING'];

const isEdit = computed(() => !!rule.id);
const ruleId = ref(route.query.id ? String(route.query.id) : '');

const rule = reactive<SysNumberRule>(defaultRule());
const segments = ref<SysNumberRuleSegment[]>([]);
const conditions = ref<NumberCondition[]>([]);
const scopeFields = ref<string[]>([]);

const segmentTypes = ref([]);
const dateFormats = ref([]);
const resetTypes = ref([]);
const sequenceScopes = ref([]);
const businessOptions = ref([]);
const fieldOptions = ref([]);

const previewCode = ref('');
const previewError = ref('');
const previewPieces = ref<Array<{ value: string; type: string }>>([]);
const contextValues = reactive<Record<string, string>>({});

const segmentDialog = reactive({ visible: false, type: 'FIXED' });
const mappingDialog = reactive({ visible: false, rows: [], target: null });

const hasSequence = computed(() => segments.value.some((s) => s.segmentType === 'SEQUENCE'));
const conditionFields = computed(() => fieldOptions.value.filter((f) => f.conditionField !== false));
const scopeFieldOptions = computed(() => fieldOptions.value.filter((f) => f.scopeField !== false));
const previewContextFields = computed(() => fieldOptions.value.slice(0, 6));
const statusLabel = computed(() => ({ 0: '草稿', 1: '启用', 2: '停用' }[rule.status] || '-'));
const statusTagType = computed(() => (rule.status === 1 ? 'success' : rule.status === 2 ? 'info' : 'warning'));

function defaultRule() {
  return {
    ruleCode: '',
    ruleName: '',
    businessType: '',
    priority: 100,
    resetType: 'MONTHLY',
    sequenceScope: 'GLOBAL',
    sequenceStart: 1,
    sequenceStep: 1,
    sequenceLength: 4,
    sequenceMax: null,
    overflowPolicy: 'ERROR',
    effectiveTime: null,
    expireTime: null
  } as SysNumberRule;
}

// ---------------- 加载 ----------------
function loadRule() {
  if (!ruleId.value) return;
  getRule(ruleId.value).then((res) => {
    Object.assign(rule, res.data);
    segments.value = res.data.segments || [];
    conditions.value = parseConditions(rule.conditionConfig);
    scopeFields.value = parseScopeFields(rule.scopeFields);
    loadFields(rule.businessType).then(() => {
      segments.value.forEach(fillDefaultField);
      schedulePreview();
    });
  });
}

function loadFields(businessType) {
  return listFields(businessType).then((res) => {
    fieldOptions.value = res.data || [];
  });
}

function onBusinessTypeChange(value) {
  loadFields(value);
  schedulePreview();
}

function parseConditions(json) {
  if (!json) return [];
  try {
    const config = JSON.parse(json) as NumberConditionConfig;
    return (config.conditions || []).map((c) => ({
      ...c,
      value: Array.isArray(c.value) ? c.value.join(',') : c.value
    }));
  } catch (e) {
    return [];
  }
}

function buildConditionJson() {
  const list = conditions.value
    .filter((c) => c.field)
    .map((c) => {
      const item: NumberCondition = { field: c.field, operator: c.operator };
      if (c.operator === 'IN' || c.operator === 'NOT_IN') {
        item.value = String(c.value || '').split(',').map((v) => v.trim()).filter(Boolean);
      } else if (c.operator !== 'IS_NULL' && c.operator !== 'NOT_NULL') {
        item.value = c.value;
      }
      return item;
    });
  return list.length ? JSON.stringify({ operator: 'AND', conditions: list }) : null;
}

function parseScopeFields(json) {
  if (!json) return [];
  try {
    return JSON.parse(json).fields || [];
  } catch (e) {
    return [];
  }
}

function buildScopeFieldsJson() {
  return rule.sequenceScope === 'CUSTOM' && scopeFields.value.length
    ? JSON.stringify({ fields: scopeFields.value })
    : null;
}

// ---------------- 片段编辑 ----------------
function addSegment() {
  const type = segmentDialog.type;
  if (type === 'SEQUENCE' && hasSequence.value) {
    proxy.$modal.msgWarning('每条规则只允许一个流水号片段');
    return;
  }
  const segment: SysNumberRuleSegment = {
    segmentCode: `S${segments.value.length + 1}_${type}`,
    segmentName: labelOf(segmentTypes.value, type),
    segmentType: type,
    segmentValue: defaultSegmentValue(type),
    formatPattern: type === 'DATE' ? 'yyyyMMdd' : null,
    sourceField: null,
    segmentOrder: segments.value.length + 1,
    enabled: 1
  };
  segments.value.push(segment);
  fillDefaultField(segment);
  segmentDialog.visible = false;
  renumber();
  schedulePreview();
}

function defaultSegmentValue(type) {
  if (type === 'FIXED') return '';
  if (type === 'SEPARATOR') return '-';
  return null;
}

function fillDefaultField(segment) {
  if (segmentSegmentNeedsField(segment) && !segment.sourceField && fieldOptions.value.length) {
    segment.sourceField = fieldOptions.value[0].field;
  }
}

function segmentSegmentNeedsField(segment) {
  return fieldSegmentTypes.includes(segment.segmentType);
}

function removeSegment(index) {
  segments.value.splice(index, 1);
  renumber();
  schedulePreview();
}

function moveSegment(index, offset) {
  const target = index + offset;
  if (target < 0 || target >= segments.value.length) return;
  const list = segments.value;
  [list[index], list[target]] = [list[target], list[index]];
  renumber();
  schedulePreview();
}

function renumber() {
  segments.value.forEach((s, idx) => { s.segmentOrder = idx + 1; });
}

function openMapping(segment) {
  let rows = [];
  try {
    const map = segment.mappingConfig ? JSON.parse(segment.mappingConfig) : {};
    rows = Object.entries(map).map(([key, value]) => ({ key, value }));
  } catch (e) { rows = []; }
  if (!rows.length) rows = [{ key: '', value: '' }];
  mappingDialog.rows = rows;
  mappingDialog.target = segment;
  mappingDialog.visible = true;
}

function applyMapping() {
  const map = {};
  mappingDialog.rows.forEach((row) => {
    if (row.key) map[row.key] = row.value;
  });
  mappingDialog.target.mappingConfig = Object.keys(map).length ? JSON.stringify(map) : null;
  mappingDialog.visible = false;
  schedulePreview();
}

function addCondition() {
  conditions.value.push({ field: '', operator: 'EQ', value: '' });
}

// ---------------- 预览 ----------------
let previewTimer = null;

function schedulePreview() {
  clearTimeout(previewTimer);
  previewTimer = setTimeout(doPreview, 500);
}

function doPreview() {
  if (!rule.ruleCode && !segments.value.length) return;
  const context = {};
  Object.keys(contextValues).forEach((key) => {
    if (contextValues[key] !== '' && contextValues[key] !== undefined) context[key] = contextValues[key];
  });
  const payloadSegments = prepareSegments();
  previewNumber({ rule: buildRulePayload(), segments: payloadSegments, context })
    .then((res) => {
      previewCode.value = res.msg;
      previewError.value = '';
      previewPieces.value = splitPieces(res.msg, payloadSegments);
    })
    .catch((err) => {
      previewError.value = err?.message || '预览失败';
    });
}

/** 按顺序把预览文本拆成片段块（展示类型与参数，近似可视化；精确拆解以渲染器为准） */
function splitPieces(code, payloadSegments) {
  if (!code) return [];
  return payloadSegments
    .filter((s) => s.enabled !== 0)
    .map((s) => ({
      value: s.segmentType === 'SEQUENCE'
        ? `#${s.segmentOrder}`
        : (s.segmentValue || s.formatPattern || s.sourceField || s.segmentType),
      type: s.segmentType === 'SEQUENCE' ? 'danger' : 'info'
    }));
}

// ---------------- 保存 / 校验 / 发布 ----------------
function buildRulePayload() {
  return {
    ...rule,
    conditionConfig: buildConditionJson(),
    scopeFields: buildScopeFieldsJson()
  };
}

function prepareSegments() {
  return segments.value.map((s, idx) => ({ ...s, segmentOrder: idx + 1, enabled: s.enabled === 0 ? 0 : 1 }));
}

function handleValidate() {
  validateRule({ rule: buildRulePayload(), segments: prepareSegments() }).then(() => {
    proxy.$modal.msgSuccess('校验通过');
  });
}

function handleSave() {
  const payload = { rule: buildRulePayload(), segments: prepareSegments() };
  const action = rule.id ? updateRule(payload) : addRule(payload);
  action.then((res) => {
    proxy.$modal.msgSuccess('保存草稿成功');
    if (!rule.id) {
      // 后端新增返回受影响行数；列表页再进入编辑。若后端返回新 id 则直接跳转。
      const newId = typeof res.data === 'object' ? res.data?.id : res.data;
      if (newId) router.push({ path: '/system/number/rule/designer', query: { id: newId } });
    } else {
      loadRule();
    }
  });
}

function handlePublish() {
  if (!rule.id) {
    proxy.$modal.msgWarning('请先保存草稿再发布');
    return;
  }
  proxy.$modal.confirm('发布后该版本立即生效且不可修改，同规则旧版本自动停用。是否继续？').then(() => publishRule(rule.id))
    .then(() => {
      proxy.$modal.msgSuccess('发布成功');
      router.push({ path: '/system/number/rule' });
    }).catch(() => {});
}

function goBack() {
  router.push({ path: '/system/number/rule' });
}

function labelOf(options, value) {
  const hit = (options || []).find((item) => String(item.code ?? item.value) === String(value));
  return hit ? hit.label : value;
}

function segmentTagType(type) {
  if (type === 'SEQUENCE') return 'danger';
  if (type === 'DATE') return 'warning';
  if (type === 'FIXED' || type === 'SEPARATOR') return '';
  return 'success';
}

watch([() => rule.resetType, () => rule.sequenceScope, () => rule.sequenceLength, () => rule.sequenceStart], schedulePreview);

onMounted(() => {
  getSegmentTypes().then((res) => { segmentTypes.value = res.data || []; });
  getDateFormats().then((res) => { dateFormats.value = res.data || []; });
  getResetTypes().then((res) => { resetTypes.value = res.data || []; });
  getSequenceScopes().then((res) => { sequenceScopes.value = res.data || []; });
  listBusinessTypes().then((res) => { businessOptions.value = res.data || []; });
  loadRule();
});
</script>

<style scoped>
.designer-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.designer-header .title { font-size: 15px; font-weight: 600; margin: 0 10px; }
.section-card { margin-bottom: 10px; }
.section-title { font-weight: 600; font-size: 13px; }
.card-header-row { display: flex; justify-content: space-between; align-items: center; }
.compact-form :deep(.el-form-item) { margin-bottom: 10px; }
.condition-row { margin-bottom: 8px; }
.field-tip { color: var(--el-text-color-secondary); font-size: 12px; line-height: 1.4; margin-top: 2px; }
.param-group { display: flex; align-items: center; gap: 8px; }
.preview-card { position: sticky; top: 10px; }
.preview-result { text-align: center; padding: 14px 6px; background: var(--el-fill-color-lighter); }
.preview-code { font-family: var(--el-font-family-mono, monospace); font-size: 22px; font-weight: 700; letter-spacing: 1.5px; word-break: break-all; }
.segment-pieces { display: flex; flex-wrap: wrap; gap: 6px; }
.piece-tag { max-width: 100%; }
.mt8 { margin-top: 8px; }
</style>
