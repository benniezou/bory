#!/usr/bin/env node
/**
 * 本地打印代理（零依赖）
 *
 * 轮询服务端待打印任务 → 认领 → 下载 PDF → 调本机打印命令 → 上报结果。
 * 服务端通道需开启：application.yml 的 bory.print.agent-enabled 置 true，且本机
 * 代理已在管理端注册（一机一令，BORY-12-0325）：BORY_PRINT_TOKEN 填注册时一次性
 * 下发的令牌，BORY_PRINT_AGENT_CODE 必须与注册编码一致，且打印机的 agent_code
 * 填本脚本的 BORY_PRINT_AGENT_CODE。
 *
 * 环境变量：
 *   BORY_SERVER_URL       服务端地址，默认 http://localhost:8080
 *   BORY_PRINT_TOKEN      代理令牌（必填，对应 X-Print-Token）
 *   BORY_PRINT_AGENT_CODE 代理编码（必填，对应 print_printer.agent_code）
 *   BORY_PRINT_CMD        打印命令模板，占位符 {file} {copies} {printer} {jobNo}
 *                         默认 macOS: lp -d {printer} -n {copies} {file}
 *   BORY_PRINT_DIR        临时 PDF 目录，默认系统临时目录下 bory-print-agent
 *   BORY_PRINT_INTERVAL_MS 轮询间隔，默认 5000
 *
 * 用法：BORY_PRINT_TOKEN=xxx BORY_PRINT_AGENT_CODE=agent1 node print-agent.mjs
 */
import { exec } from 'node:child_process'
import { mkdir, mkdtemp, rm, writeFile } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import path from 'node:path'
import process from 'node:process'

const SERVER = (process.env.BORY_SERVER_URL || 'http://localhost:8080').replace(/\/+$/, '')
const TOKEN = process.env.BORY_PRINT_TOKEN || ''
const AGENT = process.env.BORY_PRINT_AGENT_CODE || ''
const INTERVAL = Math.max(1000, Number(process.env.BORY_PRINT_INTERVAL_MS || 5000))
const CMD_TEMPLATE =
  process.env.BORY_PRINT_CMD ||
  (process.platform === 'darwin' ? 'lp -d {printer} -n {copies} {file}' : 'lpr -P {printer} -n {copies} {file}')
const WORK_DIR = process.env.BORY_PRINT_DIR || path.join(tmpdir(), 'bory-print-agent')

if (!TOKEN || !AGENT) {
  console.error('[print-agent] 缺少 BORY_PRINT_TOKEN / BORY_PRINT_AGENT_CODE')
  process.exit(1)
}
await mkdir(WORK_DIR, { recursive: true })

let stopped = false
process.on('SIGINT', () => {
  stopped = true
  console.log('[print-agent] 收到停止信号，当前轮结束后退出')
})

function log(...args) {
  console.log(new Date().toISOString(), '[print-agent]', ...args)
}

function shellQuote(value) {
  return `'${String(value).replace(/'/g, `'\\''`)}'`
}

async function api(method, url, options = {}) {
  const response = await fetch(`${SERVER}${url}`, {
    ...options,
    method,
    headers: { 'X-Print-Token': TOKEN, ...(options.headers || {}) }
  })
  if (!response.ok) {
    const text = await response.text()
    throw new Error(`${method} ${url} HTTP ${response.status}: ${text.slice(0, 300)}`)
  }
  return response
}

async function apiJson(method, url, body) {
  const response = await api(method, url, {
    headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body)
  })
  return response.json()
}

/** RuoYi 响应包：code=200 成功，否则抛业务错误 */
function ensureOk(payload, action) {
  if (payload && payload.code !== undefined && payload.code !== 200) {
    throw new Error(`${action}失败: ${payload.msg || 'code ' + payload.code}`)
  }
  return payload?.data
}

async function printFile(job, file) {
  const command = CMD_TEMPLATE.replaceAll('{file}', shellQuote(file))
    .replaceAll('{copies}', String(job.copies ?? 1))
    .replaceAll('{printer}', shellQuote(job.printerCode ?? ''))
    .replaceAll('{jobNo}', shellQuote(job.jobNo ?? ''))
  log('执行打印命令:', command)
  await new Promise((resolve, reject) => {
    exec(command, { timeout: 120000 }, (error, stdout, stderr) => {
      if (error) {
        reject(new Error((stderr || stdout || error.message).trim().slice(0, 300)))
      } else {
        resolve()
      }
    })
  })
}

async function processJob(job) {
  const claimed = ensureOk(
    await apiJson('POST', `/print/agent/claim/${job.id}?agentCode=${encodeURIComponent(AGENT)}`),
    '认领任务'
  )
  log(`已认领 ${claimed?.jobNo}`)

  const pdfResponse = await api(
    'GET',
    `/print/agent/pdf/${job.id}?agentCode=${encodeURIComponent(AGENT)}`
  )
  const pdfBytes = Buffer.from(await pdfResponse.arrayBuffer())
  const dir = await mkdtemp(path.join(WORK_DIR, path.sep))
  const file = path.join(dir, `${job.jobNo || job.id}.pdf`)
  await writeFile(file, pdfBytes)
  log(`已下载 PDF ${file}（${pdfBytes.length} 字节）`)

  try {
    await printFile(claimed ?? job, file)
    ensureOk(
      await apiJson('POST', `/print/agent/report/${job.id}?agentCode=${encodeURIComponent(AGENT)}`, {
        status: '2'
      }),
      '上报成功'
    )
    log(`打印成功 ${job.jobNo}`)
  } catch (error) {
    log(`打印失败 ${job.jobNo}: ${error.message}`)
    await apiJson('POST', `/print/agent/report/${job.id}?agentCode=${encodeURIComponent(AGENT)}`, {
      status: '3',
      errorMsg: String(error.message).slice(0, 500)
    }).catch((reportError) => log('失败上报也失败:', reportError.message))
  } finally {
    await rm(dir, { recursive: true, force: true }).catch(() => {})
  }
}

async function tick() {
  const jobs = ensureOk(
    await apiJson(
      'GET',
      `/print/agent/jobs?agentCode=${encodeURIComponent(AGENT)}&limit=10`
    ),
    '拉取任务'
  )
  if (!Array.isArray(jobs) || jobs.length === 0) {
    return
  }
  log(`发现 ${jobs.length} 个待打印任务`)
  for (const job of jobs) {
    if (stopped) return
    try {
      await processJob(job)
    } catch (error) {
      log(`任务 ${job.jobNo || job.id} 处理异常: ${error.message}`)
    }
  }
}

log(`代理 ${AGENT} 启动，服务端 ${SERVER}，轮询间隔 ${INTERVAL}ms`)
while (!stopped) {
  try {
    await tick()
  } catch (error) {
    log('轮询异常:', error.message)
  }
  if (!stopped) {
    await new Promise((resolve) => setTimeout(resolve, INTERVAL))
  }
}
log('代理已退出')
