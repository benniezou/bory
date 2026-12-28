import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const uiRoot = path.resolve(__dirname, '..')

function read(rel) {
  return fs.readFileSync(path.join(uiRoot, rel), 'utf8')
}

test('左侧菜单接入 lucide-vue-next 并按语义封装图标映射', async () => {
  const pkg = JSON.parse(read('package.json'))
  assert.ok(pkg.dependencies?.['lucide-vue-next'], 'package.json 必须声明 lucide-vue-next 依赖')

  const source = read('src/layout/menu-icons.ts')
  assert.match(source, /from ['"]lucide-vue-next['"]/, '图标映射必须从 lucide-vue-next 按需导入')
  assert.doesNotMatch(source, /import\s+\*\s+as\s+\w+\s+from\s+['"]lucide-vue-next['"]/, '图标映射不得整包导入 lucide-vue-next')
  assert.ok(!source.includes('@element-plus/icons-vue'), '菜单图标映射不得依赖 Element Plus 图标包')
  for (const token of ['MENU_ICON_MAP', 'resolveMenuIcon']) {
    assert.ok(source.includes(token), `menu-icons.ts 缺少导出契约 ${token}`)
  }

  const expected = {
    hr: 'IdCard',
    org: 'Building2',
    rank: 'Layers',
    post: 'Briefcase',
    headcount: 'Network',
    employee: 'Users',
    jobCategory: 'Tags',
    employment: 'UserCheck',
    job: 'BadgeCheck',
    assignment: 'History',
    jobGrade: 'SlidersHorizontal',
    change: 'ArrowLeftRight',
    contract: 'FileSignature',
    skill: 'Award',
    attachment: 'Paperclip',
    team: 'Wrench',
    seq: 'Hash',
    extension: 'FileText',
    more: 'LayoutGrid'
  }
  for (const [key, component] of Object.entries(expected)) {
    assert.match(source, new RegExp(`\\b${key}:\\s*${component}\\b`), `语义映射 ${key} 应指向 ${component}`)
  }

  const mod = await import(pathToFileURL(path.join(uiRoot, 'src/layout/menu-icons.ts')).href)
  assert.ok(mod.MENU_ICON_MAP, 'menu-icons.ts 必须导出 MENU_ICON_MAP')
  assert.equal(typeof mod.resolveMenuIcon, 'function', 'menu-icons.ts 必须导出 resolveMenuIcon')

  const cases = [
    ['/hrm', 'hr'],
    ['/hrm/organization', 'org'],
    ['/hrm/job-level', 'rank'],
    ['/hrm/position', 'post'],
    ['/hrm/org-position', 'headcount'],
    ['/hrm/employee', 'employee'],
    ['/hrm/job-category', 'jobCategory'],
    ['/hrm/employment', 'employment'],
    ['/hrm/job', 'job'],
    ['/hrm/assignment', 'assignment'],
    ['/hrm/job-grade', 'jobGrade'],
    ['/hrm/change', 'change'],
    ['/hrm/contract', 'contract'],
    ['/hrm/skill', 'skill'],
    ['/hrm/attachment', 'attachment'],
    ['/hrm/team-assignment', 'team'],
    ['/hrm/no-sequence', 'seq'],
    ['/hrm/extension', 'extension']
  ]
  for (const [routePath, key] of cases) {
    const resolved = mod.resolveMenuIcon({ meta: {} }, routePath)
    assert.equal(resolved, mod.MENU_ICON_MAP[key], `${routePath} 应映射到 ${key}`)
  }
  assert.equal(
    mod.resolveMenuIcon({ meta: {} }, '/hrm/employee/'),
    mod.MENU_ICON_MAP.employee,
    '路径末尾斜杠不应影响菜单图标解析'
  )

  const titleCases = [
    ['职务类别', 'jobCategory'],
    ['职务管理', 'job'],
    ['职等管理', 'jobGrade']
  ]
  for (const [title, key] of titleCases) {
    const resolved = mod.resolveMenuIcon({ meta: { title } }, '/unknown')
    assert.equal(resolved, mod.MENU_ICON_MAP[key], `标题「${title}」应映射到 ${key}`)
  }

  const unknown = mod.resolveMenuIcon({ meta: { title: '未知菜单', icon: 'not-a-menu-icon' } }, '/unknown')
  assert.equal(unknown, null, '未映射图标应返回 null 以回退旧 svg-icon')
})

test('顶部 4 个域菜单同步 lucide 图标并保留旧图标回退', async () => {
  const source = read('src/layout/menu-icons.ts')
  const expected = {
    customer: 'UserCheck',
    crm: 'Handshake',
    hrm: 'IdCard',
    more: 'LayoutGrid'
  }
  for (const [key, component] of Object.entries(expected)) {
    assert.match(source, new RegExp(`\\b${key}:\\s*${component}\\b`), `顶部菜单映射 ${key} 应指向 ${component}`)
  }

  const mod = await import(pathToFileURL(path.join(uiRoot, 'src/layout/menu-icons.ts')).href)
  assert.ok(mod.TOP_MENU_ICON_MAP, 'menu-icons.ts 必须导出 TOP_MENU_ICON_MAP')
  assert.equal(typeof mod.resolveTopMenuIcon, 'function', 'menu-icons.ts 必须导出 resolveTopMenuIcon')

  const cases = [
    [{ label: '客户管理' }, 'customer'],
    [{ label: '客户关系' }, 'crm'],
    [{ label: '人事管理' }, 'hrm'],
    [{ label: '更多' }, 'more'],
    [{ path: '/customer' }, 'customer'],
    [{ path: '/crm' }, 'crm'],
    [{ path: '/hrm' }, 'hrm']
  ]
  for (const [item, key] of cases) {
    assert.equal(
      mod.resolveTopMenuIcon(item),
      mod.TOP_MENU_ICON_MAP[key],
      `顶部菜单 ${JSON.stringify(item)} 应映射到 ${key}`
    )
  }
  assert.equal(
    mod.resolveTopMenuIcon({ label: '采购管理', path: '/purchase' }),
    null,
    '未配置的顶部域菜单应返回 null 以回退旧 svg-icon'
  )

  const topNav = read('src/layout/components/TopNav/index.vue')
  for (const token of [
    "import { resolveTopMenuIcon } from '@/layout/menu-icons'",
    'resolveTopMenuIcon(item)',
    'resolveTopMenuIcon({ label: \'更多\' })',
    'class="arems-topbar-icon"',
    ':size="14"',
    ':stroke-width="1.75"',
    '<svg-icon v-else-if="item.icon"'
  ]) {
    assert.ok(topNav.includes(token), `TopNav.vue 缺少顶部 Lucide 图标契约 ${token}`)
  }
  assert.ok(!topNav.includes('@element-plus/icons-vue'), 'TopNav 不应继续依赖 Element Plus 图标包')
  assert.ok(!topNav.includes('<ArrowDown'), '顶栏“更多”应使用 LayoutGrid 替代旧下拉箭头')

  const topBar = read('src/layout/components/TopBar/index.vue')
  assert.ok(!topBar.includes('use-lucide-icons'), '本轮不得改动 TopBar 图标，navType=3 保持旧图标')
  assert.ok(!topBar.includes('resolveTopMenuIcon'), 'TopBar 不接入顶部域菜单 Lucide 映射')

  const styles = read('src/assets/styles/topbar.scss')
  const iconStyle = styles.match(/\.arems-topbar-icon\s*\{([\s\S]*?)\n\s*\}/)
  assert.ok(iconStyle, 'topbar.scss 必须定义 .arems-topbar-icon 样式')
  assert.match(iconStyle[1], /width:\s*14px/, '顶部 Lucide 图标宽度需为 14px')
  assert.match(iconStyle[1], /height:\s*14px/, '顶部 Lucide 图标高度需为 14px')
  assert.match(iconStyle[1], /color:\s*currentColor/, '顶部 Lucide 图标需继承当前文字颜色')
})

test('左侧菜单启用 lucide 图标并保留旧图标回退', () => {
  const sidebarItem = read('src/layout/components/Sidebar/SidebarItem.vue')
  for (const token of [
    "import { resolveMenuIcon } from '@/layout/menu-icons'",
    'useLucideIcons',
    'type: Boolean',
    'default: false',
    'function lucideIconFor',
    'class="arems-menu-icon"',
    ':size="15"',
    ':stroke-width="1.75"',
    '<svg-icon v-else',
    ':use-lucide-icons="useLucideIcons"'
  ]) {
    assert.ok(sidebarItem.includes(token), `SidebarItem.vue 缺少左侧菜单 lucide 契约 ${token}`)
  }
  assert.match(sidebarItem, /<component[\s\S]*?:is="lucideIconFor\(onlyOneChild, item\)"/, '单菜单项应渲染解析后的 Lucide 图标组件')
  assert.match(sidebarItem, /<component[\s\S]*?:is="lucideIconFor\(item\)"/, '子菜单标题应渲染解析后的 Lucide 图标组件')

  const sidebar = read('src/layout/components/Sidebar/index.vue')
  assert.ok(sidebar.includes(':use-lucide-icons="true"'), '左侧菜单必须显式启用 lucide 图标')

  const topBar = read('src/layout/components/TopBar/index.vue')
  assert.ok(!topBar.includes('use-lucide-icons'), '本轮不得改动顶栏图标，TopBar 保持旧图标')

  const styles = read('src/assets/styles/sidebar.scss')
  assert.match(styles, /\.arems-menu-icon\s*\{[^}]*width:\s*15px;[^}]*height:\s*15px;[^}]*margin-right:\s*10px;[^}]*flex-shrink:\s*0;[^}]*opacity:\s*0?\.78;/, '侧栏 Lucide 图标需 15px、固定不收缩、默认透明度 0.78')
  assert.match(styles, /\.el-menu-item\.is-active\s+\.arems-menu-icon[\s\S]*?opacity:\s*1;/, '激活菜单图标需恢复满透明度')
  assert.match(styles, /\.hideSidebar[\s\S]*?\.arems-menu-icon\s*\{[^}]*margin-left:\s*20px;/, '折叠侧栏时 Lucide 图标需与旧图标同样对齐')
})
