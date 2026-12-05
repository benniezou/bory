# 统一业务编码引擎 · 前端接入说明

本目录是「系统管理 → 编码规则管理」的前端交付代码，按 RuoYi-Vue3（Vue 3 + TypeScript + Element Plus + Vite）工程约定编写。
仓库本身不含前端工程，请将下列文件拷贝到你的 RuoYi-Vue3 前端工程（如 `bory-ui`）对应位置后即可使用。

## 1. 文件落位

| 本目录文件 | 拷贝到前端工程的目标位置 | 说明 |
| --- | --- | --- |
| `types.ts` | `src/api/system/number.types.ts` | 类型定义与常量（RULE_STATUS 等） |
| `api.ts` | `src/api/system/number.ts` | 全部接口封装，内部 `import request from '@/utils/request'` |
| `views/rule/index.vue` | `src/views/system/number/rule/index.vue` | 规则列表页 |
| `views/rule/designer.vue` | `src/views/system/number/rule/designer.vue` | 规则设计器（四区域 + 实时预览） |
| `views/log/index.vue` | `src/views/system/number/log/index.vue` | 编码生成日志页 |
| `views/field/index.vue` | `src/views/system/number/field/index.vue` | 编码字段目录页 |

拷贝后需确认的两处相对导入：

- `api.ts` 里的 `import type { ... } from './number.types'` 与目标文件名一致；
- 4 个 `.vue` 里的 `@/api/system/number`、`@/api/system/number.types` 与目标文件名一致。

## 2. 路由与菜单

菜单由后端脚本 `sql/number_engine/02_menu_permission.sql` 已插入（父菜单：系统管理，parent_id = 1）：

| menu_id | 菜单 | 前端 component 路径（相对 `src/views/`） |
| --- | --- | --- |
| 3650 | 编码规则管理（目录） | - |
| 3651 | 编码规则列表 | `system/number/rule/index` |
| 3652 | 编码规则设计器 | `system/number/rule/designer`（hidden，从列表跳转，携带 `?id=`） |
| 3653 | 编码生成日志 | `system/number/log/index` |
| 3654 | 编码字段目录 | `system/number/field/index` |

权限标识（按钮级，已随脚本写入）：

```
system:numberRule:list / query / add / edit / remove / publish
system:numberLog:list / query
```

页面跳转方式：列表页「新增 / 编辑」跳转设计器时使用
`router.push({ path: '/system/number/rule/designer', query: { id } })`，新增不传 `id`。

## 3. 依赖的 RuoYi-Vue3 全局能力

| 能力 | 用途 | 说明 |
| --- | --- | --- |
| `@/utils/request` | 全部 HTTP 请求 | axios 实例，自动携带 token、统一错误提示 |
| `proxy.$modal` | `msgSuccess / msgWarning / msgError / confirm` | 挂载在 `getCurrentInstance()` 上 |
| `v-hasPermi` | 按钮权限 | 指令由 RuoYi 工程全局注册 |
| `pagination` 组件 | 分页 | RuoYi 工程全局组件，`v-model:page` / `v-model:limit` |
| Element Plus 图标 | 按钮 icon | RuoYi 已全局注册图标组件 |

## 4. 接口约定要点（对接时必看）

1. **预览接口返回值在 `res.msg` 而不是 `res.data`**
   后端 `AjaxResult.success(String)` 的重载会把字符串放进 `msg` 字段，前端已按 `res.msg` 取值，改造后端返回结构时需同步调整。
2. **枚举目录只从后端读取**
   片段类型、日期格式、重置周期、流水范围均来自 `GET /system/number/field/*`，前端不维护死枚举；新增片段类型时后端加实现即可，前端自动出现选项。
3. **字段下拉只来自字段目录**
   条件字段、片段来源字段、CUSTOM 流水范围字段均通过 `GET /system/number/field/list?businessType=` 获取，禁止自由文本录入，保证条件字段与后端安全目录一致。
4. **预览占位符**
   未填写的模拟上下文字段在预览中出现 `[fieldName]` 属正常现象，用于提示该片段动态依赖了什么字段。
5. **JSON 配置字段**
   后端以字符串形式返回 `conditionConfig` / `scopeFields` / `mappingConfig`，前端负责 `JSON.parse` / `JSON.stringify`（设计器中已有 `parseConditions` / `buildConditionJson` / `parseScopeFields` / `buildScopeFieldsJson` / 映射字典对话框）。

## 5. 本地联调

1. 启动后端 `bory-admin`（默认 8080，见 `application.yml`）；
2. 前端 `npm run dev`，Vite 代理 `/dev-api` → 后端；
3. 用 `admin / admin123` 登录，进入「系统管理 → 编码规则管理 → 编码规则列表」；
4. 打开已迁移规则（如 `PURCHASE_ORDER` V1）→ 编辑 → 右侧实时预览应显示类似 `PO-202612-00016` 的编码；
5. 新建规则时依次：填基本信息 → 添加片段 → 配置流水 → 校验 → 保存草稿 → 发布。

## 6. 常见问题

| 现象 | 原因 | 处理 |
| --- | --- | --- |
| 预览显示 `—` | 规则未保存（无 id）或片段为空 | 先保存草稿再预览；新增流程允许空片段预览 |
| 预览报 “日期格式粒度不得粗于重置周期” | 如 MONTHLY 重置但日期片段只有 `yyyy` | 增大日期粒度（`yyyyMM` 及以上）或改重置周期 |
| 发布按钮灰置 | 尚未保存成功或未通过校验 | 先「校验规则」通过再「保存草稿」 |
| 下拉无字段 | 未选择业务类型或该业务类型无目录 | 选择业务类型后重新加载；字段目录由后端维护 |
| 操作按钮全部不可见 | 缺少按钮权限 | 检查 `sys_role_menu` 是否已分配 3651-3658 按钮 |
