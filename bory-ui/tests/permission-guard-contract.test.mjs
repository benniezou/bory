import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const uiRoot = path.resolve(__dirname, '..')

function readPage(relativePath) {
  const absolutePath = path.join(uiRoot, relativePath)
  const source = fs.readFileSync(absolutePath, 'utf8')
  assert.ok(source.length > 2000, `${relativePath} should be a real Vue page source`)
  assert.ok(source.includes('<script setup'), `${relativePath} should contain a <script setup> block`)
  return source
}

const visit = readPage('src/views/gad/visitor/visit/index.vue')
const profile = readPage('src/views/gad/visitor/profile/index.vue')
const contract = readPage('src/views/crm/contract/index.vue')
const quote = readPage('src/views/crm/quote/index.vue')
const receivable = readPage('src/views/crm/receivable/index.vue')

function extractFunction(source, name) {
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

function assertGuarded(source, name, guard, message) {
  const body = extractFunction(source, name)
  assert.match(body, guard, `${name} must contain permission guard ${guard}`)
  const firstAwait = body.indexOf('await ')
  const head = firstAwait === -1 ? body : body.slice(0, firstAwait)
  assert.match(head, guard, `${name} permission guard must run at handler entry before first await`)

  const guardIndex = body.search(guard)
  assert.notEqual(guardIndex, -1, `${name} guard index must be found`)
  const afterGuard = body.slice(guardIndex)
  const warningOffset = afterGuard.indexOf('ElMessage.warning(')
  assert.notEqual(warningOffset, -1, `${name} must call ElMessage.warning after guard`)
  const warningWindow = afterGuard.slice(warningOffset, warningOffset + 240)
  assert.ok(
    warningWindow.includes(message),
    `${name} warning must contain "${message}", got: ${warningWindow.slice(0, 120)}`
  )
  assert.match(warningWindow, /\breturn\b/, `${name} must return after permission warning`)
}

function assertGuardedMatrix(source, pageName, cases) {
  for (const [name, guard, message] of cases) {
    assertGuarded(source, name, guard, message)
  }
  assert.ok(cases.length > 0, `${pageName} guard matrix must not be empty`)
}

test('GAD 来访管理：PERM 权限码完整且写操作/弹窗确认 handler 入口二次校验', () => {
  for (const code of [
    "list: 'gad:visitor:visit:list'",
    "query: 'gad:visitor:visit:query'",
    "add: 'gad:visitor:visit:add'",
    "edit: 'gad:visitor:visit:edit'",
    "submit: 'gad:visitor:visit:submit'",
    "cancel: 'gad:visitor:visit:cancel'",
    "change: 'gad:visitor:visit:change'",
    "confirm: 'gad:visitor:visit:confirm'",
    "checkin: 'gad:visitor:visit:checkin'",
    "checkout: 'gad:visitor:visit:checkout'",
    "pass: 'gad:visitor:visit:pass'",
    "belonging: 'gad:visitor:visit:belonging'",
    "vehicle: 'gad:visitor:visit:vehicle'",
    "visitorAdd: 'gad:visitor:visit:visitor:add'"
  ]) {
    assert.ok(visit.includes(code), `visit PERM must keep ${code}`)
  }

  assertGuardedMatrix(visit, 'visit', [
    ['openCreate', /!checkPermi\(\[PERM\.add\]\)/, '当前用户没有来访单新增权限'],
    ['openWithDetail', /mode === 'edit' && !checkPermi\(\[PERM\.edit\]\)/, '当前用户没有来访单编辑权限'],
    ['openWithDetail', /mode === 'change' && !checkPermi\(\[PERM\.change\]\)/, '当前用户没有来访单变更权限'],
    ['handleFormSubmit', /formMode\.value === 'create' && !checkPermi\(\[PERM\.add\]\)/, '当前用户没有来访单新增权限'],
    ['handleFormSubmit', /formMode\.value === 'edit' && !checkPermi\(\[PERM\.edit\]\)/, '当前用户没有来访单编辑权限'],
    ['handleFormSubmit', /formMode\.value === 'change' && !checkPermi\(\[PERM\.change\]\)/, '当前用户没有来访单变更权限'],
    ['openQuickCreate', /!checkPermi\(\[PERM\.visitorAdd\]\)/, '当前用户没有访客档案快速新增权限'],
    ['submitQuickCreate', /!checkPermi\(\[PERM\.visitorAdd\]\)/, '当前用户没有访客档案快速新增权限'],
    ['openDetail', /!checkPermi\(\[PERM\.query\]\)/, '当前用户没有来访管理详情查看权限'],
    ['openDecision', /!checkPermi\(\[PERM\.confirm\]\)/, '当前用户没有来访单审核权限'],
    ['submitDecision', /!checkPermi\(\[PERM\.confirm\]\)/, '当前用户没有来访单审核权限'],
    ['openCheckin', /!checkPermi\(\[PERM\.checkin\]\)/, '当前用户没有入访登记权限'],
    ['submitCheckin', /!checkPermi\(\[PERM\.checkin\]\)/, '当前用户没有入访登记权限'],
    [
      'openReason',
      /mode === 'reject' \|\| mode === 'abnormal'[\s\S]*?checkPermi\(\[PERM\.checkin\]\)/,
      '当前用户没有入访登记权限'
    ],
    ['openReason', /else if \(!checkPermi\(\[PERM\.pass\]\)\)/, '当前用户没有通行证管理权限'],
    [
      'submitReason',
      /reasonDialog\.mode === 'reject' \|\| reasonDialog\.mode === 'abnormal'[\s\S]*?checkPermi\(\[PERM\.checkin\]\)/,
      '当前用户没有入访登记权限'
    ],
    ['submitReason', /else if \(!checkPermi\(\[PERM\.pass\]\)\)/, '当前用户没有通行证管理权限'],
    ['openCheckout', /!checkPermi\(\[PERM\.checkout\]\)/, '当前用户没有离访登记权限'],
    ['submitCheckout', /!checkPermi\(\[PERM\.checkout\]\)/, '当前用户没有离访登记权限'],
    ['handleSubmitVisit', /!checkPermi\(\[PERM\.submit\]\)/, '当前用户没有来访单提交权限'],
    ['handleEnter', /!checkPermi\(\[PERM\.checkin\]\)/, '当前用户没有入访登记权限'],
    ['handleCancel', /!checkPermi\(\[PERM\.cancel\]\)/, '当前用户没有来访单取消权限'],
    ['handleReturnPass', /!checkPermi\(\[PERM\.pass\]\)/, '当前用户没有通行证管理权限'],
    ['openPassIssue', /!checkPermi\(\[PERM\.pass\]\)/, '当前用户没有通行证管理权限'],
    ['submitPassIssue', /!checkPermi\(\[PERM\.pass\]\)/, '当前用户没有通行证管理权限'],
    ['openPassExtend', /!checkPermi\(\[PERM\.pass\]\)/, '当前用户没有通行证管理权限'],
    ['submitPassExtend', /!checkPermi\(\[PERM\.pass\]\)/, '当前用户没有通行证管理权限'],
    ['openBelongingDialog', /!checkPermi\(\[PERM\.belonging\]\)/, '当前用户没有物品登记/核对权限'],
    ['submitBelonging', /!checkPermi\(\[PERM\.belonging\]\)/, '当前用户没有物品登记/核对权限'],
    ['handleApproveBelonging', /!checkPermi\(\[PERM\.belonging\]\)/, '当前用户没有物品登记/核对权限'],
    ['openBelongingCheck', /!checkPermi\(\[PERM\.belonging\]\)/, '当前用户没有物品登记/核对权限'],
    ['submitBelongingCheck', /!checkPermi\(\[PERM\.belonging\]\)/, '当前用户没有物品登记/核对权限'],
    ['openVehicleDialog', /!checkPermi\(\[PERM\.vehicle\]\)/, '当前用户没有车辆登记/核对权限'],
    ['submitVehicle', /!checkPermi\(\[PERM\.vehicle\]\)/, '当前用户没有车辆登记/核对权限'],
    ['handleVehicleEntry', /!checkPermi\(\[PERM\.vehicle\]\)/, '当前用户没有车辆登记/核对权限'],
    ['handleVehicleExit', /!checkPermi\(\[PERM\.vehicle\]\)/, '当前用户没有车辆登记/核对权限'],
    ['openVehicleParking', /!checkPermi\(\[PERM\.vehicle\]\)/, '当前用户没有车辆登记/核对权限'],
    ['submitVehicleParking', /!checkPermi\(\[PERM\.vehicle\]\)/, '当前用户没有车辆登记/核对权限']
  ])

  assert.ok(visit.includes('v-if="checkPermi([PERM.add])"'), 'visit 新增按钮必须保留权限显隐')
  assert.ok(visit.includes('v-if="checkPermi([PERM.query])"'), 'visit 详情按钮必须保留权限显隐')
  assert.ok(visit.includes("v-if=\"checkPermi([PERM.pass])\""), 'visit 通行证区块必须保留权限显隐')
  assert.ok(visit.includes("v-if=\"checkPermi([PERM.belonging])\""), 'visit 物品区块必须保留权限显隐')
  assert.ok(visit.includes("v-if=\"checkPermi([PERM.vehicle])\""), 'visit 车辆区块必须保留权限显隐')
})

test('GAD 访客档案：详情组合权限、分类/导入导出/日志/资质/联系人 handler 二次校验', () => {
  for (const code of [
    "list: 'gad:visitor:profile:list'",
    "query: 'gad:visitor:profile:query'",
    "visitList: 'gad:visitor:visit:list'",
    "visitQuery: 'gad:visitor:visit:query'",
    "edit: 'gad:visitor:profile:edit'",
    "merge: 'gad:visitor:profile:merge'",
    "remove: 'gad:visitor:profile:remove'",
    "identityReveal: 'gad:visitor:identity:reveal'",
    "qualificationManage: 'gad:visitor:qualification:manage'",
    "contactManage: 'gad:visitor:contact:manage'",
    "categoryManage: 'gad:visitor:category:manage'",
    "dataAccessList: 'gad:visitor:dataaccess:list'",
    "importManage: 'gad:visitor:import:manage'",
    "exportManage: 'gad:visitor:export:manage'"
  ]) {
    assert.ok(profile.includes(code), `profile PERM must keep ${code}`)
  }

  const canViewDetailIndex = profile.indexOf('const canViewDetail = computed<boolean>')
  assert.notEqual(canViewDetailIndex, -1, 'profile must define canViewDetail computed')
  const canViewDetailBlock = profile.slice(canViewDetailIndex, canViewDetailIndex + 260)
  assert.ok(canViewDetailBlock.includes('checkPermi([PERM.query])'))
  assert.ok(canViewDetailBlock.includes('checkPermi([PERM.visitList])'))
  assert.ok(canViewDetailBlock.includes('checkPermi([PERM.visitQuery])'))

  assertGuardedMatrix(profile, 'profile', [
    ['getList', /!checkPermi\(\[PERM\.list\]\)/, '当前用户没有访客档案查询权限'],
    ['openEdit', /!checkPermi\(\[PERM\.edit\]\)/, '当前用户没有访客档案编辑权限'],
    ['handleEditSave', /!checkPermi\(\[PERM\.edit\]\)/, '当前用户没有访客档案编辑权限'],
    ['openMerge', /!checkPermi\(\[PERM\.merge\]\)/, '当前用户没有访客档案合并权限'],
    ['handleMerge', /!checkPermi\(\[PERM\.merge\]\)/, '当前用户没有访客档案合并权限'],
    ['handleRemove', /!checkPermi\(\[PERM\.remove\]\)/, '当前用户没有访客档案删除权限'],
    ['openDetail', /!canViewDetail\.value/, '当前用户没有访客档案详情查看权限'],
    ['handleRevealMobile', /!checkPermi\(\[PERM\.identityReveal\]\)/, '当前用户没有查看明文身份信息权限'],
    ['handleRevealIdentity', /!checkPermi\(\[PERM\.identityReveal\]\)/, '当前用户没有查看明文身份信息权限'],
    ['openContactCreate', /!checkPermi\(\[PERM\.contactManage\]\)/, '当前用户没有单位联系人管理权限'],
    ['openContactEdit', /!checkPermi\(\[PERM\.contactManage\]\)/, '当前用户没有单位联系人管理权限'],
    ['handleContactSave', /!checkPermi\(\[PERM\.contactManage\]\)/, '当前用户没有单位联系人管理权限'],
    ['handleContactRemove', /!checkPermi\(\[PERM\.contactManage\]\)/, '当前用户没有单位联系人管理权限'],
    ['openQualCreate', /!checkPermi\(\[PERM\.qualificationManage\]\)/, '当前用户没有访客资质管理权限'],
    ['openQualEdit', /!checkPermi\(\[PERM\.qualificationManage\]\)/, '当前用户没有访客资质管理权限'],
    ['handleQualSave', /!checkPermi\(\[PERM\.qualificationManage\]\)/, '当前用户没有访客资质管理权限'],
    ['handleQualRemove', /!checkPermi\(\[PERM\.qualificationManage\]\)/, '当前用户没有访客资质管理权限'],
    ['loadCategories', /!checkPermi\(\[PERM\.list\]\)/, '当前用户没有访客档案查询权限'],
    [
      'openCategoryDialog',
      /!checkPermi\(\[PERM\.categoryManage\]\) && !checkPermi\(\[PERM\.list\]\)/,
      '当前用户没有分类管理或访客档案查询权限'
    ],
    ['openCategoryCreate', /!checkPermi\(\[PERM\.categoryManage\]\)/, '当前用户没有访客分类管理权限'],
    ['openCategoryEdit', /!checkPermi\(\[PERM\.categoryManage\]\)/, '当前用户没有访客分类管理权限'],
    ['handleCategorySave', /!checkPermi\(\[PERM\.categoryManage\]\)/, '当前用户没有访客分类管理权限'],
    ['loadImportBatches', /!checkPermi\(\[PERM\.importManage\]\)/, '当前用户没有访客导入管理权限'],
    ['openImportDialog', /!checkPermi\(\[PERM\.importManage\]\)/, '当前用户没有访客导入管理权限'],
    ['loadImportDetail', /!checkPermi\(\[PERM\.importManage\]\)/, '当前用户没有访客导入管理权限'],
    ['openImportDetail', /!checkPermi\(\[PERM\.importManage\]\)/, '当前用户没有访客导入管理权限'],
    ['handleConfirmImport', /!checkPermi\(\[PERM\.importManage\]\)/, '当前用户没有访客导入管理权限'],
    ['handleCancelImport', /!checkPermi\(\[PERM\.importManage\]\)/, '当前用户没有访客导入管理权限'],
    ['openImportCreate', /!checkPermi\(\[PERM\.importManage\]\)/, '当前用户没有访客导入管理权限'],
    ['handleImportCreate', /!checkPermi\(\[PERM\.importManage\]\)/, '当前用户没有访客导入管理权限'],
    ['loadExportTasks', /!checkPermi\(\[PERM\.exportManage\]\)/, '当前用户没有访客导出管理权限'],
    ['openExportDialog', /!checkPermi\(\[PERM\.exportManage\]\)/, '当前用户没有访客导出管理权限'],
    ['openExportCreate', /!checkPermi\(\[PERM\.exportManage\]\)/, '当前用户没有访客导出管理权限'],
    ['handleExportCreate', /!checkPermi\(\[PERM\.exportManage\]\)/, '当前用户没有访客导出管理权限'],
    ['handleOpenExportResult', /!checkPermi\(\[PERM\.exportManage\]\)/, '当前用户没有访客导出管理权限'],
    ['loadAccessLogs', /!checkPermi\(\[PERM\.dataAccessList\]\)/, '当前用户没有敏感数据访问日志查看权限'],
    ['openAccessDialog', /!checkPermi\(\[PERM\.dataAccessList\]\)/, '当前用户没有敏感数据访问日志查看权限']
  ])

  assert.ok(
    profile.includes('<el-button v-if="canViewDetail" link type="primary" @click="openDetail(scope.row.id)">详情</el-button>'),
    'profile 列表详情按钮必须使用 canViewDetail 守卫'
  )
  assert.ok(profile.includes('v-if="checkPermi([PERM.importManage])"'), 'profile 导入弹窗按钮必须按 importManage 显隐')
  assert.ok(profile.includes('v-if="checkPermi([PERM.exportManage])"'), 'profile 导出弹窗按钮必须按 exportManage 显隐')
  assert.ok(
    profile.includes("v-if=\"checkPermi([PERM.importManage]) && scope.row.batchStatus === 'PRECHECKED'\""),
    'profile 确认导入按钮必须按 importManage 显隐'
  )
  assert.ok(
    profile.includes("v-if=\"checkPermi([PERM.exportManage]) && scope.row.exportStatus === 'COMPLETED'\""),
    'profile 查看导出结果按钮必须按 exportManage 显隐'
  )
})

test('CRM 合同：CRM-P2-1 add/edit 权限拆分保留，详情/变更/生效/创建 handler 二次校验', () => {
  assert.ok(contract.includes("add: 'crm:contract:add'"), 'contract PERM.add 必须保留')
  assert.ok(contract.includes("edit: 'crm:contract:edit'"), 'contract PERM.edit 必须保留')
  const permsIndex = contract.indexOf('const perms = reactive({')
  assert.notEqual(permsIndex, -1, 'contract must define perms reactive')
  const permsBlock = contract.slice(permsIndex, permsIndex + 240)
  assert.ok(permsBlock.includes('list: hasPerm(PERM.list)'))
  assert.ok(permsBlock.includes('add: hasPerm(PERM.add)'))
  assert.ok(permsBlock.includes('edit: hasPerm(PERM.edit)'))

  const canActionBody = extractFunction(contract, 'canAction')
  assert.ok(
    /if \(code === 'EDIT' \|\| code === 'SUBMIT'\) return perms\.edit/.test(canActionBody),
    'contract canAction EDIT/SUBMIT 必须使用 perms.edit'
  )
  assert.ok(
    /if \(code === 'APPROVE' \|\| code === 'REJECT' \|\| code === 'ACTIVATE'\) return perms\.approve/.test(canActionBody),
    'contract canAction 审批动作必须使用 perms.approve'
  )
  assert.ok(/if \(code === 'CHANGE'\) return perms\.change/.test(canActionBody))

  const attachmentIndex = contract.indexOf('const canManageAttachment = computed')
  assert.notEqual(attachmentIndex, -1)
  const attachmentBlock = contract.slice(attachmentIndex, attachmentIndex + 220)
  assert.ok(attachmentBlock.includes('(perms.add || perms.edit) && Boolean(current.id)'))
  assert.ok(contract.includes(':readonly="!canManageAttachment"'))
  assert.ok(contract.includes(':show-upload="canManageAttachment"'))

  assertGuardedMatrix(contract, 'contract', [
    ['loadList', /!perms\.list/, '当前用户没有合同查询权限'],
    ['loadChanges', /!perms\.list/, '当前用户没有合同查询权限'],
    ['loadDetailById', /!perms\.list/, '当前用户没有合同详情查看权限'],
    ['openDetailById', /!perms\.list/, '当前用户没有合同详情查看权限'],
    ['openActionDialog', /code === 'SUBMIT' && !perms\.edit/, '当前用户没有合同编辑/提交权限'],
    ['openActionDialog', /\(code === 'APPROVE' \|\| code === 'REJECT'\) && !perms\.approve/, '当前用户没有合同审批权限'],
    ['submitActionDialog', /code === 'SUBMIT' && !perms\.edit/, '当前用户没有合同编辑/提交权限'],
    ['submitActionDialog', /\(code === 'APPROVE' \|\| code === 'REJECT'\) && !perms\.approve/, '当前用户没有合同审批权限'],
    ['openActivateDialog', /!perms\.approve/, '当前用户没有合同生效审批权限'],
    ['submitActivate', /!perms\.approve/, '当前用户没有合同生效审批权限'],
    ['openChangeActionDialog', /code === 'SUBMIT' && !perms\.change/, '当前用户没有合同变更权限'],
    ['openChangeActionDialog', /\(code === 'APPROVE' \|\| code === 'REJECT'\) && !perms\.approve/, '当前用户没有合同审批权限'],
    ['submitChangeActionDialog', /code === 'SUBMIT' && !perms\.change/, '当前用户没有合同变更权限'],
    ['submitChangeActionDialog', /\(code === 'APPROVE' \|\| code === 'REJECT'\) && !perms\.approve/, '当前用户没有合同审批权限'],
    ['handleApplyChange', /!perms\.change/, '当前用户没有合同变更权限'],
    ['openCreateContractDialog', /!perms\.add/, '当前用户没有合同新增权限'],
    ['openEditContractDialog', /!perms\.edit/, '当前用户没有合同编辑权限'],
    ['submitContractDialog', /contractDialogMode\.value === 'create' && !perms\.add/, '当前用户没有合同新增权限'],
    ['submitContractDialog', /contractDialogMode\.value === 'edit' && !perms\.edit/, '当前用户没有合同编辑权限'],
    ['openFromQuoteDialog', /!perms\.add/, '当前用户没有合同新增权限'],
    ['queryAvailability', /!perms\.list/, '当前用户没有合同查询权限'],
    ['submitFromQuote', /!perms\.add/, '当前用户没有合同新增权限'],
    ['openChangeDialog', /!perms\.change/, '当前用户没有合同变更权限'],
    ['submitChangeDialog', /!perms\.change/, '当前用户没有合同变更权限']
  ])

  const addButtonCount = (contract.match(/v-if="perms\.add"/g) || []).length
  assert.ok(addButtonCount >= 2, 'contract 新建合同/从报价版本按钮必须保留 perms.add 守卫')
  assert.ok(contract.includes('v-if="perms.list"'), 'contract 列表详情按钮必须保留 perms.list 守卫')
  assert.ok(contract.includes("v-if=\"canAction('EDIT')\""))
  assert.ok(contract.includes("v-if=\"canAction('SUBMIT')\""))
  assert.ok(contract.includes("v-if=\"canAction('APPROVE')\""))
  assert.ok(contract.includes("v-if=\"canAction('CHANGE')\""))

  assert.doesNotMatch(contract, /if \(!perms\.(add|edit|approve|change)\) return/)
  assert.doesNotMatch(contract, /if \(code === 'SUBMIT' && !perms\.(edit|change)\) return/)
})

test('CRM 报价：CRM-P2-1 contractAdd 拆分保留，列表/详情/动作/转合同 handler 二次校验', () => {
  assert.ok(quote.includes("contractAdd: 'crm:contract:add'"), 'quote PERM.contractAdd 必须保留')
  assert.doesNotMatch(quote, /contractList/, 'quote 不应回退为 contractList')
  assert.doesNotMatch(quote, /crm:contract:list/, 'quote 不应回退为 crm:contract:list')
  const permsIndex = quote.indexOf('const perms = reactive({')
  assert.notEqual(permsIndex, -1)
  const permsBlock = quote.slice(permsIndex, permsIndex + 240)
  assert.ok(permsBlock.includes('list: hasPerm(PERM.list)'))
  assert.ok(permsBlock.includes('submit: hasPerm(PERM.submit)'))
  assert.ok(permsBlock.includes('confirm: hasPerm(PERM.confirm)'))
  assert.ok(permsBlock.includes('contractAdd: hasPerm(PERM.contractAdd)'))

  const convertIndex = quote.indexOf('const canConvertSelected = computed')
  assert.notEqual(convertIndex, -1)
  const convertBlock = quote.slice(convertIndex, convertIndex + 260)
  assert.ok(convertBlock.includes('perms.contractAdd'))
  assert.doesNotMatch(convertBlock, /perms\.contractList/)

  assertGuardedMatrix(quote, 'quote', [
    ['loadList', /!perms\.list/, '当前用户没有报价查询权限'],
    ['loadDetailById', /!perms\.list/, '当前用户没有报价详情查看权限'],
    ['openDetail', /!perms\.list/, '当前用户没有报价详情查看权限'],
    ['openActionDialog', /code === 'CONFIRM' && !perms\.confirm/, '当前用户没有报价客户确认权限'],
    ['openActionDialog', /\(code === 'SUBMIT' \|\| code === 'REJECT'\) && !perms\.submit/, '当前用户没有报价提交/拒绝权限'],
    ['submitActionDialog', /code === 'CONFIRM' && !perms\.confirm/, '当前用户没有报价客户确认权限'],
    ['submitActionDialog', /\(code === 'SUBMIT' \|\| code === 'REJECT'\) && !perms\.submit/, '当前用户没有报价提交/拒绝权限'],
    ['openCreateQuoteDialog', /!perms\.submit/, '当前用户没有报价提交权限'],
    ['openNewVersionDialog', /!perms\.submit/, '当前用户没有报价提交权限'],
    ['handleRowCreateVersion', /!perms\.submit/, '当前用户没有报价提交权限'],
    ['handleCreateVersionFromDetail', /!perms\.submit/, '当前用户没有报价提交权限'],
    ['openEditVersionDialog', /!perms\.submit/, '当前用户没有报价提交权限'],
    ['submitVersionDialog', /!perms\.submit/, '当前用户没有报价提交权限'],
    ['openConvertDialog', /!perms\.contractAdd/, '当前用户没有合同新增权限，无法转为合同'],
    ['submitConvert', /!perms\.contractAdd/, '当前用户没有合同新增权限，无法转为合同']
  ])

  assert.ok(
    quote.includes('<el-button v-if="perms.list" link type="primary" size="small" @click="openDetail(row)">详情</el-button>'),
    'quote 列表详情按钮必须保留 perms.list 守卫'
  )
  assert.ok(quote.includes('v-if="perms.submit"'), 'quote 新建/提交按钮必须保留 perms.submit 守卫')
  assert.ok(quote.includes('v-if="canConvertSelected"'), 'quote 转为合同按钮必须保留 canConvertSelected 守卫')

  assert.doesNotMatch(quote, /if \(!perms\.(list|submit|contractAdd)\) return/)
})

test('CRM 应收：列表/详情/调整/付款申报/催收跟进 handler 二次校验且不误守卫跨域选项加载', () => {
  assert.ok(receivable.includes("import { ElMessage, ElMessageBox } from 'element-plus'"))
  assert.ok(receivable.includes("import { checkPermi } from '@/utils/permission'"))
  assert.ok(receivable.includes("list: 'crm:receivable:list'"))
  assert.ok(receivable.includes("adjust: 'crm:receivable:adjust'"))
  const permsIndex = receivable.indexOf('const perms = reactive({')
  assert.notEqual(permsIndex, -1, 'receivable must define perms reactive')
  const permsBlock = receivable.slice(permsIndex, permsIndex + 220)
  assert.ok(permsBlock.includes('list: checkPermi([PERM.list])'))
  assert.ok(permsBlock.includes('adjust: checkPermi([PERM.adjust])'))

  assertGuardedMatrix(receivable, 'receivable', [
    ['getPlanList', /!perms\.list/, '当前用户没有应收查询权限'],
    ['loadPlanDetail', /!perms\.list/, '当前用户没有应收计划详情查看权限'],
    ['openPlanDetail', /!perms\.list/, '当前用户没有应收计划详情查看权限'],
    ['openPlanCreate', /!perms\.adjust/, '当前用户没有应收调整权限'],
    ['openPlanEdit', /!perms\.adjust/, '当前用户没有应收调整权限'],
    ['submitPlan', /!perms\.adjust/, '当前用户没有应收调整权限'],
    ['openAdjustCreate', /!perms\.adjust/, '当前用户没有应收调整权限'],
    ['submitAdjustment', /!perms\.adjust/, '当前用户没有应收调整权限'],
    ['getAdjustmentList', /!perms\.list/, '当前用户没有应收查询权限'],
    ['loadAdjustmentDetail', /!perms\.list/, '当前用户没有计划调整详情查看权限'],
    ['openAdjustmentDetail', /!perms\.list/, '当前用户没有计划调整详情查看权限'],
    ['openAdjustmentApprove', /!perms\.adjust/, '当前用户没有应收调整权限'],
    ['submitAdjustmentApprove', /!perms\.adjust/, '当前用户没有应收调整权限'],
    ['handleApplyAdjustment', /!perms\.adjust/, '当前用户没有应收调整权限'],
    ['getPaymentList', /!perms\.list/, '当前用户没有应收查询权限'],
    ['openPaymentCreate', /!perms\.list/, '当前用户没有付款申报权限'],
    ['submitPayment', /!perms\.list/, '当前用户没有付款申报权限'],
    ['getFollowupList', /!perms\.list/, '当前用户没有应收查询权限'],
    ['openFollowupCreate', /!perms\.list/, '当前用户没有催收跟进权限'],
    ['submitFollowup', /!perms\.list/, '当前用户没有催收跟进权限'],
    ['getOverdueList', /!perms\.list/, '当前用户没有应收查询权限'],
    ['getReceiptList', /!perms\.list/, '当前用户没有应收查询权限'],
    ['getAllocationList', /!perms\.list/, '当前用户没有应收查询权限']
  ])

  assert.ok(
    receivable.includes(
      '<el-button link type="primary" icon="View" v-hasPermi="[\'crm:receivable:list\']" @click="openPlanDetail(row)">详情</el-button>'
    ),
    'receivable 应收计划详情按钮必须补上 crm:receivable:list 守卫'
  )
  assert.ok(
    receivable.includes(
      '<el-button link type="primary" icon="View" v-hasPermi="[\'crm:receivable:list\']" @click="openAdjustmentDetail(row)">详情</el-button>'
    ),
    'receivable 调整单详情按钮必须补上 crm:receivable:list 守卫'
  )
  assert.ok(
    receivable.includes('v-hasPermi="[\'crm:receivable:adjust\']" @click="openPlanCreate"'),
    'receivable 新增计划按钮必须保留 adjust 守卫'
  )
  assert.ok(
    receivable.includes('v-hasPermi="[\'crm:receivable:list\']" @click="openPaymentCreate"'),
    'receivable 付款申报按钮必须保留 list 守卫'
  )
  assert.ok(
    receivable.includes('v-hasPermi="[\'crm:receivable:list\']" @click="openFollowupCreate"'),
    'receivable 新增跟进按钮必须保留 list 守卫'
  )

  for (const optionLoader of ['loadCustomerOptions', 'loadContractOptions']) {
    const body = extractFunction(receivable, optionLoader)
    assert.ok(!body.includes('!perms.list'), `${optionLoader} 跨域客户/合同选项不应误用应收权限守卫`)
    assert.ok(!body.includes('!perms.adjust'), `${optionLoader} 跨域客户/合同选项不应误用调整权限守卫`)
  }
})
