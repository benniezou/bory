import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const uiRoot = path.resolve(__dirname, '..')
const pagePath = path.join(uiRoot, 'src/views/hrm/position/index.vue')
const source = fs.readFileSync(pagePath, 'utf8')

function extractFunction(name) {
  const lines = source.split('\n')
  const start = lines.findIndex((line) =>
    new RegExp(`^(?:async\\s+)?function\\s+${name}\\s*\\(`).test(line)
  )
  assert.notEqual(start, -1, `missing top-level function ${name}`)
  let end = start + 1
  while (end < lines.length && !lines[end].startsWith('}')) end += 1
  assert.ok(end < lines.length, `unterminated top-level function ${name}`)
  return lines.slice(start, end + 1).join('\n')
}

test('HRM 岗位页：不存在静默 catch', () => {
  assert.ok(source.includes('<script setup'), 'position page should contain <script setup>')
  assert.doesNotMatch(source, /\.catch\(\s*\(\s*\)\s*=>\s*\{\s*\}\s*\)/, 'must not contain .catch(() => {})')
  assert.doesNotMatch(source, /catch\s*\([^)]*\)\s*\{\s*\}/, 'must not contain empty catch blocks')
})

test('HRM 岗位页：辅助选项/组织树加载失败提示且不清空已有选项', () => {
  const loadPositionOptions = extractFunction('loadPositionOptions')
  assert.match(loadPositionOptions, /ElMessage\.error\(/, 'loadPositionOptions must notify via ElMessage.error')
  assert.match(loadPositionOptions, /errorMessage\(error\)/, 'loadPositionOptions must use errorMessage')
  assert.match(extractFunction('fetchPositionOptions'), /positionOptions\.value = res\.rows \|\| \[\]/)
  assert.doesNotMatch(extractFunction('fetchPositionOptions'), /positionOptions\.value = \[\]/)

  const loadReferenceOptions = extractFunction('loadReferenceOptions')
  assert.match(loadReferenceOptions, /Promise\.allSettled\(/, 'batch reference loading must aggregate failures')
  assert.match(loadReferenceOptions, /ElMessage\.error\(/, 'batch reference loading failure must notify once')
  assert.match(loadReferenceOptions, /errorMessage\(/, 'batch reference loading must use errorMessage')
  for (const label of ['职务类别', '职务', '职级', '职等', '组织树', '岗位选项']) {
    assert.ok(loadReferenceOptions.includes(label), `batch load must include ${label}`)
  }
})

test('HRM 岗位页：组织归属/上下级关系加载失败保留旧数据并支持重试', () => {
  const loadAffiliationRecords = extractFunction('loadAffiliationRecords')
  assert.match(loadAffiliationRecords, /affiliationLoadFailed\.value = true/)
  assert.match(loadAffiliationRecords, /affiliationLoadFailed\.value = false/)
  assert.match(loadAffiliationRecords, /ElMessage\.error\(/)
  assert.match(loadAffiliationRecords, /errorMessage\(error\)/)
  assert.match(loadAffiliationRecords, /affiliationLoading\.value = false/)
  assert.doesNotMatch(loadAffiliationRecords, /affiliationRecords\.value = \[\]/)
  assert.match(extractFunction('retryLoadAffiliationRecords'), /loadAffiliationRecords\(form\.id\)/)

  const loadRelationRecords = extractFunction('loadRelationRecords')
  assert.match(loadRelationRecords, /relationLoadFailed\.value = true/)
  assert.match(loadRelationRecords, /relationLoadFailed\.value = false/)
  assert.match(loadRelationRecords, /ElMessage\.error\(/)
  assert.match(loadRelationRecords, /errorMessage\(error\)/)
  assert.match(loadRelationRecords, /relationLoading\.value = false/)
  assert.doesNotMatch(loadRelationRecords, /relationRecords\.value = \[\]/)
  assert.match(extractFunction('retryLoadRelationRecords'), /loadRelationRecords\(form\.id\)/)
})

test('HRM 岗位页：模板包含失败态与重试入口', () => {
  assert.match(source, /relationLoadFailed/, 'template must render relationLoadFailed state')
  assert.match(source, /@click="retryLoadRelationRecords"/, 'template must provide relation retry action')
  assert.match(source, /@click="retryLoadAffiliationRecords"/, 'template must provide affiliation retry action')
  assert.match(source, /：重试|>重试<\/el-button>/, 'retry button label must be visible')
})

test('HRM 岗位页：删除确认区分取消与真实失败', () => {
  const isCancel = extractFunction('isCancel')
  assert.match(isCancel, /error === 'cancel'/)
  assert.match(isCancel, /error === 'close'/)

  const handleDelete = extractFunction('handleDelete')
  assert.match(handleDelete, /if \(isCancel\(error\)\) return/, 'cancel/close must not alert')
  assert.match(handleDelete, /ElMessage\.error\(/, 'real delete failure must notify via ElMessage.error')
  assert.match(handleDelete, /errorMessage\(error\)/, 'delete failure must use errorMessage')
})
