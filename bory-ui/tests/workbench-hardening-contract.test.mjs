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

test('冷启动页包含骨架屏、5 秒超时兜底与网关诊断入口', () => {
  const html = read('index.html')
  for (const token of [
    'name="bory-api-base"',
    'class="skeleton"',
    'id="boot-actions"',
    '重试初始化',
    '查看网关状态',
    'BORY_BOOT_TIMEOUT_MS',
    'window.__AERPS_BOOT__',
    'is-slow'
  ]) {
    assert.ok(html.includes(token), `index.html 缺少冷启动兜底契约 ${token}`)
  }
})

test('应用挂载后等待路由就绪再移除首屏加载页', () => {
  const source = read('src/main.ts')
  assert.match(source, /router\.isReady\(\)/, 'main.ts 必须等待 router.isReady() 再隐藏首屏')
  assert.ok(!/app\.mount\([^)]*\)\s*\n\s*\/\/[^\n]*\n?\s*const appLoading/.test(source), '不得在 mount 后立即隐藏首屏')
  const readyIndex = source.indexOf('router.isReady()')
  const hideIndex = source.indexOf('finishBoot')
  assert.ok(readyIndex > -1 && hideIndex > readyIndex, '首屏隐藏应发生在 router.isReady() 之后')
})

test('菜单路由缓存支持网络失败降级且鉴权失败不降级', () => {
  const source = read('src/store/modules/permission.ts')
  for (const token of [
    'ROUTE_CACHE_KEY',
    'routeCacheDegraded',
    'readRouteCache',
    'writeRouteCache',
    'clearRouteCache'
  ]) {
    assert.ok(source.includes(token), `permission store 缺少菜单缓存降级实现 ${token}`)
  }
  assert.ok(source.includes('isAuthFailure'), '鉴权失败不得走缓存降级')
})

test('字典缓存优先内存与本地缓存并支持网络失败降级、setDict 去重', () => {
  const dictUtil = read('src/utils/dict.ts')
  const dictStore = read('src/store/modules/dict.ts')
  assert.ok(dictUtil.includes('readDictCache'), 'useDict 必须读取本地字典缓存')
  assert.ok(dictUtil.includes('writeDictCache'), '字典请求成功后必须写入缓存')
  assert.ok(dictUtil.includes('.catch('), '字典请求失败必须降级处理')
  assert.ok(!/this\.dict\.push\(/.test(dictStore), 'setDict 不得重复 push 同一字典类型')
  assert.ok(dictStore.includes('splice') || dictStore.includes('findIndex'), 'setDict 应替换既有字典项')
})

test('刷新库存调拨页首次激活不重复拉取，仅消费失效标记后重拉', () => {
  const source = read('src/views/erp/inv/operation/transfer/index.vue')
  for (const token of [
    'INV_TRANSFER_LIST_KEY',
    'skipFirstActivate',
    'onActivated',
    'consumeInvalidated',
    'useTagsViewStore',
    'makeListKey'
  ]) {
    assert.ok(source.includes(token), `库存调拨页缺少激活对齐契约 ${token}`)
  }
})

test('HTTP 401 与业务 401 共享单飞会话过期处理，不重复弹窗', () => {
  const source = read('src/utils/request.ts')
  assert.ok(source.includes('handleSessionExpired'), 'request.ts 必须抽取 handleSessionExpired 单飞处理器')
  assert.ok(source.includes('response?.status === 401') || source.includes('response.status === 401'), 'HTTP 错误拦截器必须识别 401')
  const occurrences = (source.match(/handleSessionExpired\(/g) || []).length
  assert.ok(occurrences >= 3, '业务 401 与 HTTP 401 必须调用同一个 handleSessionExpired')
})

test('移除 RuoYi /redirect 残留并改用本地刷新令牌/实例版本', () => {
  const router = read('src/router/index.ts')
  const tab = read('src/plugins/tab.ts')
  const breadcrumb = read('src/components/Breadcrumb/index.vue')
  assert.ok(!router.includes("'/redirect'"), 'router 不得残留 /redirect 路由')
  assert.ok(!tab.includes("'/redirect'"), 'plugins/tab 不得残留 /redirect 跳转')
  assert.ok(!breadcrumb.includes("'/redirect/'"), 'Breadcrumb 不得残留 /redirect 判断')
  assert.ok(tab.includes('requestRefresh'), 'refreshPage 应优先走本地 refreshTokens')
  assert.ok(tab.includes('bumpViewVersion'), '无订阅者刷新应通过实例版本重建组件')
})

test('页签 dirty 持久化并在浏览器 beforeunload 统一拦截', () => {
  const tagsView = read('src/store/modules/tagsView.ts')
  const app = read('src/App.vue')
  assert.match(tagsView, /saveVisitedViews[\s\S]*dirty/, 'saveVisitedViews 必须保存 dirty 状态')
  assert.match(tagsView, /setViewDirty[\s\S]*saveVisitedViews/, 'setViewDirty 变更后必须持久化')
  assert.ok(app.includes('beforeunload'), 'App.vue 必须注册全局 beforeunload 门禁')
  assert.ok(app.includes('preventDefault'), 'beforeunload 存在 dirty 页签时必须阻止离开')
})

test('员工抽屉与调拨弹窗接入遮罩契约、关闭前 dirty 确认与临时句柄清理', () => {
  const employee = read('src/views/hrm/common/components/EmployeeFormDrawer.vue')
  const transfer = read('src/views/erp/inv/operation/transfer/TransferFormDialog.vue')
  for (const token of ['modal-class="aerps-drawer-mask"', 'class="aerps-detail-drawer"', ':before-close', 'dirty', 'revokeUrl']) {
    assert.ok(employee.includes(token), `员工抽屉缺少 ${token}`)
  }
  assert.ok(employee.includes('setViewDirty'), '员工抽屉 dirty 应与页签 dirty 门禁对齐')
  assert.ok(employee.includes('cleanupTemporaryPhoto') || employee.includes('discardTemporaryPhoto'), '关闭未保存抽屉应清理临时照片句柄')
  for (const token of [':before-close', 'dirty', 'setViewDirty', 'msgbox']) {
    assert.ok(transfer.includes(token), `调拨弹窗缺少 ${token}`)
  }
})

test('员工表单抽屉与调拨弹窗不得绕过统一遮罩层级', () => {
  const employee = read('src/views/hrm/common/components/EmployeeFormDrawer.vue')
  const transfer = read('src/views/erp/inv/operation/transfer/TransferFormDialog.vue')
  assert.ok(employee.includes('modal-class="aerps-drawer-mask"'))
  assert.ok(transfer.includes('modal-class="aerps-modal-mask"'))
})

test('销售发货弹窗关闭前进行 dirty 确认并清理页签脏标记', () => {
  const delivery = read('src/views/erp/sales/delivery/DeliveryFormDialog.vue')
  for (const token of [
    'ElMessageBox as msgbox',
    'useTagsViewStore',
    'resolveViewIdentity',
    ':before-close="handleBeforeClose"',
    'dirty',
    'setViewDirty',
    'clearDirty',
    'requestClose',
    'msgbox.confirm'
  ]) {
    assert.ok(delivery.includes(token), `销售发货弹窗缺少草稿清理契约 ${token}`)
  }
  assert.ok(delivery.includes('@click="requestClose"'), '取消按钮必须走统一的 dirty 确认门禁')
  assert.match(delivery, /clearDirty\(\)[\s\S]{0,160}visible\.value = false/, '保存成功关闭弹窗必须清除 dirty')
})

test('工作台遮罩层级低于顶栏且从固定页眉下方起算', () => {
  const tokens = read('src/assets/styles/tokens.scss')
  const topbar = read('src/assets/styles/topbar.scss')
  const value = (name) => {
    const match = tokens.match(new RegExp(`${name}:\\s*(\\d+)`))
    assert.ok(match, `tokens.scss 缺少 ${name}`)
    return Number(match[1])
  }
  const topbarZ = value('--z-shell-topbar')
  assert.ok(value('--z-drawer-backdrop') < topbarZ, '抽屉遮罩层级必须低于顶栏')
  assert.ok(value('--z-drawer-panel') < topbarZ, '抽屉面板层级必须低于顶栏')
  assert.ok(value('--z-modal-backdrop') < topbarZ, '弹窗遮罩层级必须低于顶栏')
  assert.ok(value('--z-modal-panel') < topbarZ, '弹窗面板层级必须低于顶栏')
  assert.ok(topbar.includes('--shell-overlay-top'), '遮罩必须按固定页眉高度计算起始位置')
  assert.match(
    topbar,
    /\.el-overlay\.aerps-drawer-mask,[\s\S]{0,120}\.el-overlay\.aerps-modal-mask,[\s\S]{0,160}top:\s*var\(--shell-overlay-top/,
    '抽屉与弹窗遮罩必须从页眉下方开始'
  )
  assert.match(
    topbar,
    /\.el-overlay\.aerps-modal-mask\s+\.el-overlay-dialog/,
    '弹窗内部 fixed 滚动容器也必须从页眉下方开始'
  )
  assert.match(topbar, /body:has\(\.fixed-header\)/, '固定页眉存在时遮罩起始位置应跳过顶栏')
  assert.match(topbar, /body:has\(\.fixed-header\s+\.tags-view-container\)/, '页签栏存在时遮罩起始位置应包含页签栏高度')
})
