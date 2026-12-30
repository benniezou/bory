/**
 * BZ 组件测试公共 setup
 * 契约：每个 spec 必须显式初始化外观（BZ 无默认密度）；本文件只做清理，不代设密度。
 */
import { beforeEach, afterEach } from 'vitest'
import { resetBzDiagnosticLog } from '../../src/design-system/runtime/diagnostics.ts'

beforeEach(() => {
  // 每个用例从「未初始化」开始：显式清掉属性，禁止用例之间互相传递状态
  delete document.documentElement.dataset.bzTheme
  delete document.documentElement.dataset.bzDensity
  resetBzDiagnosticLog()
})

afterEach(() => {
  document.body.innerHTML = ''
})
