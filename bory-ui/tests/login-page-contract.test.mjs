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

const loginVue = read('src/views/login.vue')
const template = loginVue.slice(0, loginVue.indexOf('<script setup'))
const script = loginVue.slice(loginVue.indexOf('<script setup'), loginVue.indexOf('<style'))

test('登录页验证码按钮提供可读提示与无障碍标签', () => {
  assert.match(
    template,
    /<button[\s\S]*?class="captcha-box"[\s\S]*?type="button"|class="captcha-box"[\s\S]*?aria-label="验证码，点击刷新"/,
    '验证码刷新按钮必须带 aria-label'
  )
  assert.match(
    template,
    /class="captcha-box"[\s\S]*?aria-label="验证码，点击刷新"[\s\S]*?aria-describedby="captcha-refresh-tip"/,
    '验证码刷新按钮必须关联可见刷新提示'
  )
  assert.match(template, /id="captcha-refresh-tip"[^>]*>[^<]*点击刷新/, '验证码下方必须有可见的“点击刷新”提示')
  assert.match(template, /alt="算术验证码，点击刷新"/, '验证码图片 alt 需说明用途与刷新操作')
})

test('登录失败自动刷新验证码并清空旧验证码输入', () => {
  const clearSection = script.match(/function clearCaptchaInput\(\): void \{([\s\S]*?)\n\}/)
  assert.ok(clearSection, '必须提供 clearCaptchaInput 统一清空验证码输入')
  assert.match(clearSection[1], /loginForm\.value\.code\s*=\s*""/, '清空逻辑必须重置验证码输入')

  const loginSection = script.slice(script.indexOf('userStore.login(loginForm.value)'), script.indexOf('function getCode'))
  assert.match(loginSection, /\.catch\([\s\S]*?clearCaptchaInput\(\)/, '登录失败分支必须清空旧验证码输入')
  assert.match(loginSection, /\.catch\([\s\S]*?getCode\(\)/, '登录失败分支必须自动重新获取验证码')

  const getCodeSection = script.slice(script.indexOf('function getCode'), script.indexOf('function getCookie'))
  assert.match(getCodeSection, /\.catch\(/, '验证码刷新失败不能产生未处理拒绝')
  assert.match(getCodeSection, /\.finally\(/, '验证码请求结束后必须复位加载状态')
  assert.ok(script.includes('data:image/jpeg;base64,'), '后端返回 JPEG，data URI 必须声明 image/jpeg')
})

test('登录页为账号、密码和验证码输入框声明自动填充语义', () => {
  const inputTag = (model) => {
    const modelIndex = template.indexOf(`v-model="${model}"`)
    assert.ok(modelIndex > -1, `缺少 v-model="${model}" 输入框`)
    const start = template.lastIndexOf('<el-input', modelIndex)
    const end = template.indexOf('>', modelIndex)
    return template.slice(start, end + 1)
  }

  assert.match(inputTag('loginForm.username'), /autocomplete="username"/, '账号框应声明 username 自动填充语义')
  assert.match(inputTag('loginForm.password'), /autocomplete="current-password"/, '密码框应声明 current-password 自动填充语义')
  assert.match(inputTag('loginForm.code'), /autocomplete="one-time-code"/, '验证码框应声明一次性验证码语义')
  assert.ok(!/auto-complete="off"/.test(template), '不得再用 auto-complete="off" 硬关闭自动填充')
})

test('登录页覆盖浏览器自动填充白底并保持深色输入框与可读文字', () => {
  assert.match(loginVue, /\$surface-input:\s*#0f172a/, '输入框底座应使用不透明深色，避免半透明叠加出白块')
  assert.match(loginVue, /background-color:\s*\$surface-input/, '输入框容器必须使用统一的深色底座')
  assert.match(loginVue, /:-webkit-autofill/, '缺少浏览器自动填充覆盖规则')
  assert.match(loginVue, /-webkit-text-fill-color:\s*\$input-text\s*!important/, '自动填充文字必须强制保持浅色可读')
  assert.match(loginVue, /caret-color:\s*#7cc4fa/, '自动填充光标需使用亮蓝色保持可见')
  assert.match(
    loginVue,
    /-webkit-box-shadow:\s*0 0 0 1000px \$surface-input inset !important/,
    '自动填充必须用不透明深色内阴影强制覆盖浏览器默认白底'
  )
  assert.match(
    loginVue,
    /box-shadow:\s*0 0 0 1000px \$surface-input inset !important/,
    '标准 box-shadow 也需强制覆盖'
  )
  assert.match(
    loginVue,
    /transition:\s*background-color 99999s ease-in-out 0s,\s*color 99999s ease-in-out 0s/,
    '自动填充需用超长过渡抑制浏览器闪白'
  )
  assert.match(
    loginVue,
    /:has\(input:-webkit-autofill\)\.is-focus/,
    '自动填充聚焦态需同步高亮输入框边框'
  )
})

test('登录页品牌文案收口且不虚假声明服务运行状态', () => {
  assert.ok(loginVue.includes('汽车制造一体化协同平台'), '副标题应改为更干练的定位语')
  assert.ok(!loginVue.includes('汽车制造 · 管理生产'), '旧副标题应移除')
  assert.ok(!loginVue.includes('服务运行正常'), '未接真实健康探活时不得静态声明服务运行正常')
  assert.ok(loginVue.includes('内网环境 · 授权账号访问'), '底部应改为可验证的环境与访问范围说明')
  const statusDot = loginVue.match(/\.status-dot\s*\{([\s\S]*?)\}/)
  assert.ok(statusDot, '缺少状态角标样式')
  assert.ok(!/t\.\$success/.test(statusDot[1]), '静态角标不得使用表示服务健康的绿色成功色')
})

test('登录页左侧展示全部模块面板并默认折叠为核心胶囊', () => {
  const style = loginVue.slice(loginVue.indexOf('<style'))

  assert.match(
    script,
    /import\s*\{[\s\S]*?LOGIN_MODULES[\s\S]*?LOGIN_MODULE_GROUPS[\s\S]*?DEFAULT_LOGIN_MODULES[\s\S]*?resolveLoginRedirect[\s\S]*?\}\s*from\s*['"]@\/views\/loginModules['"]/,
    '登录页应引用统一的真实模块配置与跳转解析函数'
  )
  assert.match(template, /class="module-panel"/, '左侧应提供全部模块面板')
  assert.match(template, /全部模块/, '面板标题应明确为全部模块')
  assert.match(template, /\{\{\s*LOGIN_MODULES\.length\s*\}\}/, '模块数量应从真实清单计算为 15')
  assert.match(template, /modulesExpanded \? '收起模块' : '展开全部模块'/, '应提供展开/收起全部模块的开关')
  assert.match(template, /:aria-expanded="modulesExpanded"/, '展开开关应声明 aria-expanded')
  assert.match(template, /v-for="group in LOGIN_MODULE_GROUPS"/, '展开后应提供业务分组 Tab')
  assert.match(template, /role="tablist"/, '分组切换应为可访问的 tablist')
  assert.match(template, /v-for="item in visibleModules"/, '模块列表应受折叠与分组状态控制')
  assert.match(template, /@click="handleModuleSelect\(item\)"/, '模块胶囊应可点击记录跳转目标')
  assert.match(template, /selectedRedirect === item\.redirect/, '模块胶囊应展示选中状态')

  const expandedScript = script.match(/const modulesExpanded = ref\(([^)]*)\)/)
  assert.ok(expandedScript, '缺少 modulesExpanded 折叠状态')
  assert.equal(expandedScript[1].trim(), 'false', '默认必须处于折叠状态，只展示核心 6 个胶囊')

  const visibleModulesSection = script.match(/const visibleModules = computed<LoginModuleItem\[\]>\(\(\) => \{([\s\S]*?)\n\}\)/)
  assert.ok(visibleModulesSection, '缺少 visibleModules 计算逻辑')
  assert.match(visibleModulesSection[1], /DEFAULT_LOGIN_MODULES/, '折叠状态下必须展示核心 6 个胶囊')
  assert.match(visibleModulesSection[1], /LOGIN_MODULES/, '展开状态下必须可展示全部 15 个模块')

  assert.match(
    style,
    /\.module-grid\s*\{[\s\S]*?grid-template-columns:\s*repeat\(3,\s*minmax\(0,\s*1fr\)\)/,
    '模块区应使用三列网格控制高度'
  )
  assert.match(
    style,
    /\.module-panel\.is-expanded\s+\.module-grid\s*\{[\s\S]*?max-height:[^;]+;[\s\S]*?overflow-y:\s*auto/,
    '展开后的模块区必须限制高度并支持内部滚动，避免把登录按钮挤出视口'
  )
})

test('登录页模块点击暂存 selectedRedirect 且登录优先直达所选模块', () => {
  assert.match(
    script,
    /const selectedRedirect = ref<string \| undefined>\(undefined\)/,
    '必须维护 selectedRedirect 状态'
  )

  const selectSection = script.match(/function handleModuleSelect\(item: LoginModuleItem\): void \{([\s\S]*?)\n\}/)
  assert.ok(selectSection, '缺少 handleModuleSelect 处理函数')
  assert.match(selectSection[1], /selectedRedirect\.value = item\.redirect/, '点击模块必须记录目标路由')

  const loginSection = script.slice(script.indexOf('userStore.login(loginForm.value)'), script.indexOf('function getCode'))
  assert.match(
    loginSection,
    /const targetPath = resolveLoginRedirect\(selectedRedirect\.value,\s*redirect\.value\)/,
    '登录成功后必须优先使用所选模块，再回退 query redirect / 首页'
  )
  assert.match(loginSection, /router\.resolve\(targetPath\)/, '最终跳转目标必须经过路由解析')
})
