/**
 * T-22～T-25 服务门面 · 契约测试（node --test）
 * 覆盖：延迟绑定、未注册可诊断、语义分离（messageBox↔confirm）、单例可复位、值源单点。
 */
import { describe, it, beforeEach, afterEach } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { BORY_UI_ROOT } from './helpers.ts'
import {
  BZ_SERVICE_METHODS,
  bzMessage,
  bzNotify,
  confirm,
  getBzServiceAdapter,
  loading,
  messageBox,
  registerBzServiceAdapter,
  resetBzServiceAdapter,
  type BzConfirmOptions,
  type BzServiceAdapter,
} from '../../src/design-system/services/bz-service.ts'

type Call = [string, unknown]

function recordingAdapter(cancel: boolean): { adapter: BzServiceAdapter; calls: Call[] } {
  const calls: Call[] = []
  const adapter: BzServiceAdapter = {
    message: (opt) => calls.push(['message', opt]),
    notify: (opt) => calls.push(['notify', opt]),
    messageBox: async (opt) => {
      calls.push(['messageBox', opt.message])
      return !cancel
    },
    confirm: async (opt) => {
      calls.push(['confirm', opt.message])
      if (cancel) throw new Error('cancel')
      return true
    },
    loading: (text) => {
      calls.push(['loading', text])
      return {
        close: () => calls.push(['loading:close', null]),
        setText: (next) => calls.push(['loading:setText', next]),
      }
    },
  }
  return { adapter, calls }
}

const CONFIRM: BzConfirmOptions = { title: '提示', message: '是否提交？' }

describe('服务门面 · 延迟绑定与可诊断', () => {
  beforeEach(() => resetBzServiceAdapter())
  afterEach(() => resetBzServiceAdapter())

  it('未注册时五个入口都抛可诊断错误（不静默无操作）', () => {
    assert.equal(getBzServiceAdapter(), null)
    const cases: Array<[string, () => unknown]> = [
      ['bzMessage', () => bzMessage('x')],
      ['bzNotify', () => bzNotify({ message: 'x' })],
      ['messageBox', () => messageBox(CONFIRM)],
      ['confirm', () => confirm(CONFIRM)],
      ['loading', () => loading()],
    ]
    for (const [name, fn] of cases) {
      assert.throws(fn, (err: Error) => {
        assert.match(err.message, new RegExp(name), `${name} 的错误信息应指明调用方`)
        assert.match(err.message, /registerBzServiceAdapter/)
        assert.match(err.message, /installBzServiceBridge/)
        return true
      }, `${name} 未抛错`)
    }
  })

  it('注册后按契约转发；重复注册以最后一次为准', () => {
    const first = recordingAdapter(false)
    registerBzServiceAdapter(first.adapter)
    bzMessage('saved')
    assert.deepEqual(first.calls, [['message', 'saved']])

    const second = recordingAdapter(false)
    registerBzServiceAdapter(second.adapter)
    bzMessage('again')
    assert.equal(first.calls.length, 1, '旧适配器不应再收到调用')
    assert.deepEqual(second.calls, [['message', 'again']])
  })

  it('reset 后回到未注册态（单例可复位）', () => {
    registerBzServiceAdapter(recordingAdapter(false).adapter)
    assert.notEqual(getBzServiceAdapter(), null)
    resetBzServiceAdapter()
    assert.equal(getBzServiceAdapter(), null)
    assert.throws(() => bzMessage('x'), /registerBzServiceAdapter/)
  })
})

describe('服务门面 · 语义分离', () => {
  beforeEach(() => resetBzServiceAdapter())
  afterEach(() => resetBzServiceAdapter())

  it('取消时：messageBox → resolve(false)，confirm → reject', async () => {
    registerBzServiceAdapter(recordingAdapter(true).adapter)
    assert.equal(await messageBox(CONFIRM), false)
    await assert.rejects(() => confirm(CONFIRM), /cancel/)
  })

  it('确认时：两者都 resolve(true)', async () => {
    registerBzServiceAdapter(recordingAdapter(false).adapter)
    assert.equal(await messageBox(CONFIRM), true)
    assert.equal(await confirm(CONFIRM), true)
  })

  it('loading 句柄 close 可调用，setText 为可选能力（不得假装存在）', () => {
    const { adapter, calls } = recordingAdapter(false)
    registerBzServiceAdapter(adapter)
    const handle = loading('处理中')
    handle.setText?.('即将完成')
    handle.close()
    assert.deepEqual(calls, [
      ['loading', '处理中'],
      ['loading:setText', '即将完成'],
      ['loading:close', null],
    ])
  })

  it('setText 是可选项：只给 close 的实现同样合法', () => {
    const { adapter } = recordingAdapter(false)
    registerBzServiceAdapter({ ...adapter, loading: () => ({ close: () => {} }) })
    const handle = loading()
    assert.equal(typeof handle.close, 'function')
    assert.equal(handle.setText, undefined)
    assert.equal(BZ_SERVICE_METHODS.includes('loading'), true)
  })
})

describe('服务门面 · 值源单点（不新建第三套）', () => {
  it('门面本体不 import element-plus（实现由启动层注入）', () => {
    const source = readFileSync(
      join(BORY_UI_ROOT, 'src/design-system/services/bz-service.ts'),
      'utf8',
    )
    assert.equal(/from ['"]element-plus['"]/.test(source), false)
  })

  it('桥接文件只经 $modal 落值源，不直接调 EP', () => {
    const source = readFileSync(join(BORY_UI_ROOT, 'src/plugins/bz-service-bridge.ts'), 'utf8')
    assert.match(source, /import modal from '\.\/modal'/)
    assert.equal(/from ['"]element-plus['"]/.test(source), false)
    assert.match(source, /installBzServiceBridge/)
  })

  it('$modal 在启动层仍挂载，且桥接在同一处安装', () => {
    const source = readFileSync(join(BORY_UI_ROOT, 'src/plugins/index.ts'), 'utf8')
    assert.match(source, /globalProperties\.\$modal = modal/)
    assert.match(source, /installBzServiceBridge\(\)/)
  })

  // 批准动作②（2027-01-01）落地后的静态钉：默认注册必须是 BZ 原生适配器，
  // 且 $modal 桥接整体保留为可一行回退的路径 —— 两条都断，缺任何一条就红。
  it('门面默认注册 BZ 原生适配器，$modal 桥接保留为回滚路径', () => {
    const source = readFileSync(join(BORY_UI_ROOT, 'src/plugins/bz-service-bridge.ts'), 'utf8')
    assert.match(
      source,
      /export function installBzServiceBridge\(\s*mode: BzServiceBridgeMode = 'native'\s*\)/,
      'installBzServiceBridge 的默认档不是 native',
    )
    assert.match(source, /registerBzNativeServiceAdapter\(\)/, '默认分支未注册原生适配器')
    assert.match(
      source,
      /registerBzServiceAdapter\(bzBridgeServiceAdapter\)/,
      '$modal 桥接适配器丢失，回滚路径不存在',
    )
    const native = readFileSync(
      join(BORY_UI_ROOT, 'src/design-system/services/bz-native-service-adapter.ts'),
      'utf8',
    )
    assert.equal(/from ['"]element-plus['"]/.test(native), false, '原生适配器引入了 element-plus')
    assert.match(native, /import \{ showBzMessage/, '原生适配器未接 BzMessage 原生实现')
  })
})
