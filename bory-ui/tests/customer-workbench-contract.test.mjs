import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const uiRoot = path.resolve(__dirname, '..')

function read(rel) {
  return fs.readFileSync(path.join(uiRoot, rel), 'utf8')
}

test('壳层品牌统一为 arems 且顶栏不再重复渲染侧栏 Logo', () => {
  for (const env of ['.env.development', '.env.staging', '.env.production']) {
    const source = read(env)
    assert.match(source, /^VITE_APP_TITLE\s*=\s*arems\s*$/m, `${env} 页面标题必须统一为 arems`)
    assert.ok(!/aerps管理系统/i.test(source), `${env} 不得残留旧品牌旧文案`)
  }
  const html = read('index.html')
  assert.ok(html.includes('BORY · AREMS'), 'index.html 品牌副标必须为 BORY · AREMS')
  assert.ok(!html.includes('BORY · AERPS'), 'index.html 不得残留旧品牌副标')
  assert.ok(html.includes('window.__AERPS_BOOT__'), '内部启动标记必须保留，避免破坏既有契约')

  const login = read('src/views/login.vue')
  assert.ok(login.includes('BORY · AREMS'), '登录页品牌副标必须为 BORY · AREMS')
  const pkg = JSON.parse(read('package.json'))
  assert.equal(pkg.description, 'arems')

  const navbar = read('src/layout/components/Navbar.vue')
  assert.ok(!navbar.includes('aerps-topbar__brand-link'), '顶栏不得重复渲染品牌链接')
  assert.ok(!navbar.includes('@/assets/logo/logo.png'), '顶栏不得再引入侧栏 Logo 图片')
  assert.ok(navbar.includes('settingsStore.navType == 3'), '仅纯顶部导航模式保留 Logo')
  assert.ok(navbar.includes('<logo'), '顶部导航模式仍需保留 Logo 入口')

  const bootstrap = read('src/components/AppBootstrapOverlay.vue')
  assert.ok(bootstrap.includes('正在连接 arems 业务服务'), '启动骨架文案必须统一为 arems')
  assert.ok(!bootstrap.includes('正在连接 aerps'), '启动骨架不得残留旧品牌')
})

test('页签栏右侧操作区聚合收紧并保住滚动区宽度', () => {
  const source = read('src/layout/components/TagsView/index.vue')
  for (const token of [
    'class="tags-actions"',
    'tags-refresh-btn',
    '<el-dropdown-item command="refresh"',
    'aria-label="刷新当前页"'
  ]) {
    assert.ok(source.includes(token), `TagsView 缺少紧凑操作区契约 ${token}`)
  }
  assert.ok(!source.includes('tags-action-label'), '刷新按钮应收敛为纯图标')
  assert.ok(!source.includes('tags-close-all-btn'), '关闭全部快捷按钮应收敛进操作菜单')
  assert.ok(!source.includes('closeAllFromButton'), '移除旧快捷按钮处理函数')

  const wrapperStyle = source.match(/\.tags-view-wrapper\s*\{([\s\S]*?)\n\s*\}/)
  assert.ok(wrapperStyle, 'TagsView 必须定义 .tags-view-wrapper')
  assert.match(wrapperStyle[1], /flex:\s*1\s+1\s+0/, '页签滚动区必须以 0 为基准收缩')
  assert.match(wrapperStyle[1], /min-width:\s*0/, '页签滚动区必须允许收缩到 0')

  const actionsStyle = source.match(/\.tags-actions\s*\{([\s\S]*?)\n\s*\}/)
  assert.ok(actionsStyle, 'TagsView 必须定义 .tags-actions 聚合容器')
  assert.match(actionsStyle[1], /flex:\s*0\s+0\s+auto/, '右侧操作区不得参与压缩')
  assert.match(actionsStyle[1], /flex-shrink:\s*0/, '右侧操作区必须显式声明 flex-shrink: 0')
  assert.match(actionsStyle[1], /white-space:\s*nowrap/, '右侧操作区不得折行')
  assert.match(actionsStyle[1], /gap:\s*6px/, '右侧按钮之间必须保持固定间距')
  assert.match(actionsStyle[1], /padding:\s*0\s+8px/, '右侧操作区需保留稳定内边距避免贴边')

  const actionBtnStyle = source.match(/\.tags-action-btn\s*\{([\s\S]*?)\n\s*\}/)
  assert.ok(actionBtnStyle, 'TagsView 必须定义 .tags-action-btn 按钮壳')
  assert.match(actionBtnStyle[1], /width:\s*26px/, '右侧按钮需统一 26px 宽度')
  assert.match(actionBtnStyle[1], /height:\s*26px/, '右侧按钮需统一 26px 高度')
  assert.match(actionBtnStyle[1], /border:\s*1px\s+solid\s+t\.\$border/, '按钮需使用令牌描边保持可见轮廓')
  assert.match(actionBtnStyle[1], /border-radius:\s*t\.\$radius-card/, '按钮圆角需复用卡片圆角令牌')
  assert.match(actionBtnStyle[1], /background:\s*t\.\$surface/, '按钮底色需复用表面令牌')
  assert.match(actionBtnStyle[1], /color:\s*t\.\$text-2/, '按钮图标需提高对比度至次要文字令牌')
  assert.match(actionBtnStyle[1], /display:\s*inline-grid/, '按钮需使用稳定网格居中图标')
  assert.match(actionBtnStyle[1], /place-items:\s*center/, '按钮图标需在壳内居中')
  assert.ok(!/#[0-9a-fA-F]{3,8}/.test(actionsStyle[1] + actionBtnStyle[1]), '右侧操作区不得硬编码十六进制色值')
})

test('客户管理筛选区采用紧凑栅格并让查询重置贴边对齐', () => {
  const source = read('src/views/crm/customer/index.vue')
  assert.ok(source.includes('class="customer-filter"'), '筛选表单必须使用 customer-filter 栅格')
  assert.ok(!source.includes(':inline="true"'), '筛选表单不得继续使用会换行的 inline 模式')
  assert.ok(source.includes('label-position="top"'), '筛选标签需统一上置，避免行内宽度阶梯')
  for (const label of ['关键词', '客户类型', '客户状态', '客户等级', '重点客户']) {
    assert.ok(source.includes(`label="${label}"`), `筛选区缺少字段 ${label}`)
  }
  const filterStyle = source.match(/\.customer-filter\s*\{([\s\S]*?)\n\s*\}/)
  assert.ok(filterStyle, '客户页必须定义 .customer-filter 样式')
  assert.match(filterStyle[1], /display:\s*grid/, '筛选区必须为 CSS Grid 单行栅格')
  assert.match(filterStyle[1], /grid-template-columns:[^;]*auto/, '栅格需为查询/重置预留贴边列')
  const actionStyle = source.match(/\.customer-filter__actions\s*\{([\s\S]*?)\n\s*\}/)
  assert.ok(actionStyle, '客户页必须定义 .customer-filter__actions 样式')
  assert.match(actionStyle[1], /justify-content:\s*flex-end/, '查询/重置必须右对齐')
})

test('客户主档表格收紧列宽、等宽编号、固定操作列并具备工作台状态条', () => {
  const source = read('src/views/crm/customer/index.vue')
  assert.ok(source.includes('class="aerps-grid-table customer-grid"'), '客户表格必须复用工作台网格规范')
  assert.ok(source.includes('erp-code customer-code'), '客户编号必须使用等宽编号样式')
  assert.ok(source.includes('label="客户编号" prop="customerCode" width="116"'))
  assert.ok(source.includes('label="客户类型" width="80"'), '客户类型列需收紧以适配 1280 视口')
  assert.ok(source.includes('label="客户等级" width="80"'), '客户等级列需收紧以适配 1280 视口')
  assert.ok(source.includes('label="创建时间" width="132" align="right"'), '创建时间列需右对齐等宽并避免被固定操作列遮挡')
  assert.ok(source.includes('label="操作" width="152" fixed="right"'), '操作列必须固定右侧并收紧宽度')
  assert.ok(source.includes('class="customer-action-group"'), '操作列按钮需聚合避免换行')
  assert.ok(source.includes('class="workbench-bar"'), '表头需提供单据工作台状态条')
  assert.ok(source.includes('exportCurrentPage'), '状态条需提供真实的本页导出入口')
  assert.ok(source.includes('仅导出当前页已加载数据'), '本页导出需明确范围，避免误导为全量导出')

  const tableStart = source.indexOf('class="aerps-grid-table customer-grid"')
  const tableEnd = source.indexOf('</el-table>', tableStart)
  const tableMarkup = source.slice(tableStart, tableEnd)
  const columnWidths = [...tableMarkup.matchAll(/<el-table-column[^>]*?\b(?:min-)?width="(\d+)"/g)].map((match) =>
    Number(match[1])
  )
  assert.equal(columnWidths.length, 10, '主表格列宽契约需覆盖全部 10 列')
  const totalWidth = columnWidths.reduce((sum, width) => sum + width, 0)
  assert.ok(totalWidth <= 1006, `主表格列宽合计 ${totalWidth}px 必须适配 1280 视口表格画布（约 1006px）`)
})
