import test from 'node:test'
import assert from 'node:assert/strict'
import {
  LOGIN_MODULES,
  LOGIN_MODULE_GROUPS,
  DEFAULT_LOGIN_MODULES,
  resolveLoginRedirect
} from '../src/views/loginModules.ts'

test('登录页模块清单覆盖顶栏全部 15 个真实顶层模块且路由唯一', () => {
  assert.equal(LOGIN_MODULES.length, 15, '登录页应展示全部 15 个顶层模块')

  const expected = [
    ['customer', '客户管理', 'business', '/customer/info'],
    ['crm', '客户关系', 'business', '/crm/customer'],
    ['hrm', '人事管理', 'business', '/hrm/organization'],
    ['purchase', '采购管理', 'supply', '/purchase/requisition'],
    ['inv', '仓库管理', 'supply', '/inv/dashboard'],
    ['scm', '供应链管理', 'supply', '/scm/supplier/info'],
    ['qms', '质量管理', 'supply', '/qms/workbench'],
    ['fms', '财务管理', 'governance', '/fms/category'],
    ['eam', '设备管理', 'supply', '/eam/dashboard'],
    ['production', '生产管理', 'supply', '/production/pmc/demand'],
    ['system', '系统管理', 'governance', '/system/user'],
    ['monitor', '系统监控', 'governance', '/monitor/online'],
    ['project', '项目管理', 'business', '/project/info'],
    ['print', '打印中心', 'governance', '/print/template'],
    ['gad', '行政管理', 'governance', '/gad/base/info']
  ]

  assert.deepEqual(
    LOGIN_MODULES.map(({ key, label, group, redirect }) => [key, label, group, redirect]),
    expected,
    '模块名称、分组与跳转路径应与真实菜单一致'
  )

  assert.equal(new Set(LOGIN_MODULES.map((item) => item.key)).size, LOGIN_MODULES.length, '模块 key 不得重复')
  assert.equal(new Set(LOGIN_MODULES.map((item) => item.redirect)).size, LOGIN_MODULES.length, '模块跳转路径不得重复')
  for (const item of LOGIN_MODULES) {
    assert.ok(item.redirect.startsWith('/'), `${item.label} 的跳转路径必须是绝对路径`)
  }
})

test('登录页模块分组为三组且默认只露出 6 个核心胶囊', () => {
  assert.deepEqual(
    LOGIN_MODULE_GROUPS.map((group) => group.label),
    ['业务协同', '供应链与制造', '财务与治理'],
    '分组标签应符合业务协同、供应链与制造、财务与治理三组'
  )

  const counts = Object.fromEntries(
    LOGIN_MODULE_GROUPS.map((group) => [
      group.key,
      LOGIN_MODULES.filter((item) => item.group === group.key).length
    ])
  )
  assert.deepEqual(counts, { business: 4, supply: 6, governance: 5 }, '三组模块数量应覆盖全部 15 个模块')

  assert.equal(DEFAULT_LOGIN_MODULES.length, 6, '默认应展示核心 6 个胶囊')
  assert.ok(DEFAULT_LOGIN_MODULES.every((item) => item.featured === true), '默认胶囊必须来自核心模块')
  for (const key of ['customer', 'crm', 'hrm']) {
    assert.ok(DEFAULT_LOGIN_MODULES.some((item) => item.key === key), `顶栏可见模块 ${key} 应在默认核心胶囊中`)
  }
})

test('登录跳转按所选模块、query redirect、首页顺序回退', () => {
  assert.equal(
    resolveLoginRedirect('/customer/info', '/purchase/requisition'),
    '/customer/info',
    '用户点击模块后应优先直达所选模块'
  )
  assert.equal(
    resolveLoginRedirect(undefined, '/purchase/requisition'),
    '/purchase/requisition',
    '未选择模块时应回退 query redirect'
  )
  assert.equal(
    resolveLoginRedirect('   ', '/purchase/requisition'),
    '/purchase/requisition',
    '空白选择不得覆盖有效 query redirect'
  )
  assert.equal(resolveLoginRedirect(undefined, undefined), '/index', '无任何重定向目标时应回退首页')
})
