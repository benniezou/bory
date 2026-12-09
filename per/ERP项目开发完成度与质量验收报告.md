# ERP 项目开发完成度与质量验收报告

- 报告日期：2026-12-09
- 验收对象：benerp 线 —— 后端 `bory`（Spring Boot 4.1.2 / Java 25 / MyBatis-Plus）、前端 `bory-ui`（Vue 3 + TypeScript）、数据库 `aerps`（MySQL 9.7.1，utf8mb4_0900_ai_ci）
- 被测产物：`bory-admin.jar`，SHA-256 `1857e600f2729aeec190593f8582b41f9c0818fad7531679ccc3a2b498c90eae`；jar 内 `PmProjectPhaseServiceImpl.class` / `PmClosureServiceImpl.class` 哈希与本轮 `target/classes` 完全一致（被测物即当前源码）
- 验收执行：自动化验收脚本 114 项断言（PM-001~015 + 10 类异常 + 跨项目/跨模块 + 性能），**103 通过 / 11 失败**；另做 13 个 PM 页面运行态巡检、DDL 漂移比对、种子双跑幂等、备份恢复演练
- 复验产物（P1-1 / P2-5 修复后）：SHA-256 `343c67982ece96183cfe3ce5411857fe62a346c0dee773fa917c3f544422726f`；全量回归 **112 通过 / 5 失败**（脚本新增 E8-e/f/g 正向授权对照后为 117 项断言），新增通过 E8-b、E8-c、E8-e、E8-f、E8-g，无新增失败（详见第九节）
- P1-5 复验（2026-12-09）：菜单 `route_name` 修复后 `/pm/change` 页面恢复；run8 全量回归（`per/pm_accept.py`）**112 通过 / 5 失败 / 117 断言**，失败集与 run7 完全一致（详见第九节）
- 前端 IA 重建（2026-12-09）：按"驾驶舱 + 项目档案 + 计划执行 + 预算成本 + 风险质量 + 项目文件"落地 `/project/*` 43 条路由；逐页巡检 0 error、任务创建→看板→甘特端到端通过（详见第十节）

## 结论（先行）

**未达到上线条件。**

- P0：0 项
- P1（阻断上线）：**3 项待修**，P1-7、P1-1、P1-5、P1-6 已于 2026-12-09 修复并回归/巡检通过 —— 结项缺"任务完成"门禁、并发结项不幂等、阶段顺序门禁缺失（P1-6 甘特/看板已随前端 IA 重建落地）
- P2（上线前应修）：**4 项待修**，P2-1、P2-3、P2-5 已于 2026-12-09 修复并回归通过 —— BOM 版本不校验、成本超预算无规则、零单元测试、PM 代码未入库
- P3（建议）：3 项 —— 82 个字段缺注释、01 DDL 不可重放、编号序列已前进需起号决策

核心流程、多负责人、依赖环、时间倒挂、跨项目阻断、结项后只读、预算并发、DDL/种子一致性、备份恢复均通过。**上线阻断集中在三项后端门禁/幂等（结项任务门禁、并发结项、阶段顺序）；权限隔离（P1-1/P2-5）、项目变更页（P1-5）与甘特/看板（P1-6）已于 2026-12-09 补齐，前端信息架构已重建为 `/project/*` 并逐页验证。**

---

## 一、项目管理模块专项检查

### 1.1 数据库检查

| 检查项目 | 结果 | 证据 |
|---|---|---|
| 表结构完整、与最终 DDL 一致 | 通过 | 活库 32 张 `pm_*` 表；在临时库重放 `sql/pm/01_pm_v1_tables.sql` 后，32/32 张 `SHOW CREATE TABLE` 与活库逐字节一致（漂移 0） |
| 主键 Snowflake、JSON 字符串输出 | 通过 | PM-001a 实测 `id=2130338853366554626 type=str`；全链路 Long 序列化为字符串 |
| 字段类型/长度/默认值 | 部分通过 | 结构与 DDL 一致；但 6 张后补表共 82 个非主键列无 `COMMENT`（见 P3-1） |
| 索引/唯一键 | 通过 | 任务成员唯一（task_id+user_id+active_flag）、单主责生成列唯一键、预算分配唯一、项目编号公司内唯一、单项目单 ACTIVE BOM 等均实测生效（PM-002c/E4-c/PM-008a/INT-2b） |
| 关联关系（项目/阶段/任务/预算/文件） | 通过 | 全流程 E2E 中关联字段回读正确；无 FK（本仓既定风格），由服务层保证 |
| 数据完整性 | 通过 | 必填、状态字典、金额约束实测生效；时间倒挂（E3）、重复成员/依赖被拒 |
| MySQL 兼容（JSON/生成列/排序规则） | 通过 | MySQL 9.7.1 上 4 个 JSON 列、`active_flag`/`primary_task_key`/`phase_key`/`period_month_key` 生成列全部可用；DDL 实跑成功 |
| 特别表：多共同负责人 | 通过 | PM-005a 实测 2 名 RESPONSIBLE 并存、`isPrimary` 仅 1 条标记，未被限制为单人 |
| 特别表：任务日志/工时/预算分配/关卡评审/结项 | 通过 | PM-007/PM-008/PM-009/PM-013/PM-014 全链路写入并回读 |

### 1.2 后端代码检查

| 检查范围 | 结果 | 证据 |
|---|---|---|
| Controller 分层（无复杂业务） | 通过 | 19 个 PM Controller、158 端点、1874 行；0 处 Mapper 直用，统一 `startPage()/getDataTable()`；无 Lombok（源码 0 引用） |
| 权限注解 | 通过 | 158/158 端点均带 `@PreAuthorize`；73 个权限码与 `sys_menu` 种子 73 个 distinct 完全一致 |
| 操作日志 | 通过 | 85 个写端点全部 `@Log`；结项/状态/文件访问审计实测落库 |
| ID / 分页 / 条件查询 | 通过 | PM-001a、PERF-1 及各 list 接口实测 |
| 权限（成员/负责人/部门数据权限） | 通过（2026-12-09 修复后） | RBAC + 项目级数据范围：项目列表按负责人/ACTIVE 成员过滤（管理员/全量数据权限除外）；文件读/下载按项目成员身份或 `pm_file_permission` 授权（USER/DEPT/ROLE，目录继承+有效期，VIEW<DOWNLOAD<EDIT<MANAGE）判定。E8-b/c 实测 403（P1-1/P2-5） |
| 结项后禁止修改 | 通过 | PM-015 任务/预算/文件/成员/问题/阶段 6 类修改全部返回"项目已结项，数据只读" |
| 事务一致性 | 部分通过 | 83 处 `@Transactional`；结项拒绝记录采用 `noRollbackFor=ServiceException` 属有意设计；未做逐接口故障注入 |
| 并发控制 | 部分通过 | 预算并发 E9-a 实测一成一败（200 + 409）；结项并发 E10-a 失败（见 P1-3） |
| 跨项目越权 | 通过（2026-12-09 修复后） | 跨项目依赖、按 ID 移动任务均被拒（INT-1c/1d）；项目级读权限已补齐（E8-b/c 403） |
| 重复分配负责人 | 通过 | 任务成员唯一键 + 服务层"任务成员重复"校验；项目成员同角色重复被拒 |
| 异常提示 | 通过（2026-12-09 修复后） | 结构化业务提示；阶段未评审完成已返回业务提示（P2-3） |
| Lombok | 通过 | 0 使用，保持纯 Java 风格 |

### 1.3 前端代码检查

| 检查项 | 结果 | 证据 |
|---|---|---|
| 13 个 PM 页面可达性 | 通过（2026-12-09 修复后） | `/pm/change` 路由重名修复后补验：内置浏览器 13/13 页面正常渲染；`/pm/change` 渲染列表与操作按钮（P1-5），`/pmc/change` 亦正常 |
| 页面请求正确性 | 通过 | 逐页巡检：新增 XHR/fetch 均 <400，控制台无 error |
| TypeScript 完整性 | 通过 | `type-check` 14 条基线错误均在非 PM 代码，PM 0 条；`build:prod` 退出码 0 |
| 分页/筛选/表单校验一致性 | 部分通过 | 列表分页参数、日期倒挂/枚举校验前后端一致；未做逐表单 UI 输入回归 |
| 按钮权限 | 通过 | 页面 `checkPermi/v-hasPermi`；E8-d 实测无权限码访问被 403 |
| 工业紧凑 UI | 通过 | 计算样式：按钮圆角 3px/高 24px/字号 12px，输入框圆角 3px、表头 12px —— 与房内紧凑工业标准一致 |
| 甘特图 | **未通过** | 方案 8.4 要求"列表/甘特图/看板三种视图"，实测任务页仅"任务列表"单 Tab；`listProjectTasks` 接口已备但无甘特渲染（P1-6） |
| 看板 | **未通过** | 同上，无看板视图 |

---

## 二、核心业务流程测试（PM-001 ~ PM-015）

脚本：`per/pm_accept.py`（审计时位于 `/tmp/pm_accept.py`）；最终结果：`/tmp/pm_accept_run3.log`、`/tmp/pm_accept_results.json`（两者已随 /tmp 清理）

| 编号 | 场景 | 结果 | 实测证据 |
|---|---|---|---|
| PM-001 | 创建项目/编号/提交 | 通过 | `PRJ-202612-00005`，雪花 ID 字符串，手工 projectNo 被覆盖；DRAFT→ACTIVE，状态日志 CREATE/SUBMIT |
| PM-002 | 添加成员 | 通过 | 2 人、1 主成员；重复同角色被拒 |
| PM-003 | 创建阶段/顺序 | 通过 | 自动序号 1/2；启动/完成正常 |
| PM-004 | 创建任务 | 通过 | 编号 `TSK-` 正常生成 |
| PM-005 | 一任务多负责人 | 通过 | 2 名共同负责人均显示，`isPrimary` 仅 1 条 |
| PM-006 | 任务依赖 | 通过 | FS 依赖建立；环/自依赖/重复均拒绝（E4） |
| PM-007 | 登记工时 | 通过 | 确认后列表归属任务/人员正确；项目 ID 缺省由任务回填 |
| PM-008 | 修改预算 | 通过 | 10000→12000，变更记录 from/to=1/2、前后金额正确 |
| PM-009 | 阶段预算分配 | 通过 | 阶段分配 6000 归属正确；超额分配被拒 |
| PM-010 | 登记成本 | 通过 | CST 编号、确认状态 CONFIRMED |
| PM-011 | 文件上传/版本/授权/审计 | 通过 | PENDING→禁止下载→CLEAN→下载字节一致；授权/重复授权拒绝；v2 上传递增；审计含 SUCCESS/DENIED |
| PM-012 | 问题流转 | 通过 | OPEN→IN_PROGRESS→RESOLVED→CLOSED |
| PM-013 | 阶段关卡 | 通过（2026-12-09 修复后） | FAIL 评审拒绝、PASS 后完成、放行标记回写均通过；未评审直接完成返回业务提示"阶段需要评审且评审结果为 PASS/CONDITIONAL_PASS 才能完成"（P2-3 已修复） |
| PM-014 | 项目结项 | **部分失败** | 五门禁检查、REJECTED 留痕、关闭问题/交付物后结项、CLOSED 状态、CLOSE 日志、重开均通过；**但未完成任务的 T2（IN_PROGRESS）未阻止结项**（P1-2），且并发结项重复生成记录（P1-3） |
| PM-015 | 结项后修改 | 通过 | 6 类修改全部"项目已结项，数据只读" |

## 三、重点异常测试（10 项）

| 异常场景 | 结果 | 证据 |
|---|---|---|
| 重复项目编号 | 通过 | 编号服务端生成，手工传值被覆盖；公司内唯一索引兜底 |
| 负责人被删除/停用 | **已修复（2026-12-09）** | E2-a/b/c/d 全部拒绝：`成员用户已停用，不能加入项目`、`任务负责人用户已停用/不存在`，回归见 `/tmp/pm_accept_run4.log` |
| 任务结束早于开始 | 通过 | "计划结束时间不能早于计划开始时间"（E3） |
| 任务依赖成环 | 通过 | "该依赖会形成环路，已阻止"（E4-a） |
| 预算超过控制额度 | **未实现** | 成本 20000 > 预算 12000 仍创建成功，无阻断/提示（E5，P2-4） |
| 阶段未完成进下一阶段 | **未通过** | 阶段 1 未完成时阶段 2 启动成功（E6，P1-4） |
| 未完成任务就结项 | **未通过** | T2 IN_PROGRESS 时 `passed=True` 且结项成功（E7，P1-2） |
| 非项目成员查看受限文件 | **已修复（2026-12-09）** | 非成员列文件 403"无权访问该项目文件"；无授权下载 403"无权下载该文件"并写 DENIED 审计（E8-b/c，回归 `/tmp/pm_accept_run6.log`） |
| 并发修改同一预算 | 通过 | 同版本并发：一成一败（200 + 409"预算已被他人修改或删除"）；缺版本号已强制 409"请求缺少预算的版本号"（E9-b 已修复，P2-1） |
| 重复提交结项幂等 | **未通过** | 并发两次 close 均 200，生成 2 条 CLOSED 记录、2 条 CLOSE 日志（E10-a，P1-3）；已结项后顺序重复提交可拒绝 |

## 四、ERP 模块集成检查

| 关联模块 | 结果 | 证据 |
|---|---|---|
| 系统用户 | 通过（2026-12-09 修复后） | 成员/任务负责人/共同负责人/项目负责人统一校验存在性与停用状态（E2-a/b/c/d 回归通过） |
| 组织架构 | 通过（2026-12-09 修复后） | 项目数据范围按负责人/ACTIVE 成员过滤（P2-5）；`owner_dept_id`/`member_dept_id` 仅作记录，V1 未启用部门维度数据范围（如后续要求部门隔离需另立需求） |
| 物料管理 | 无越界（V1 未建直接关联） | `pm_*` 无 material_id 列；无自动写入物料 |
| BOM | 部分通过 | 单项目单 ACTIVE 关联、重复关联拒绝、结项 BOM 一致性门禁通过；**不存在的 bomVersionId 可关联成功**（INT-2c，P2-2） |
| 采购管理 | 通过（红线遵守） | `bory-pm` 源码 0 处 purchase/采购订单引用，未擅自自动创建采购订单 |
| 库存/设备 | 无越界 | 无对应写入；V1 未建关联属方案范围 |
| 文件中心 | 通过（2026-12-09 修复后） | 上传/版本/扫描/审计可用；读/下载按项目成员身份或文件授权判定，无权限写 DENIED 审计并拒绝（P1-1 已修复） |
| 编码规则 | 通过 | 13 条 PM 规则种子；实测生成 PRJ-/TSK-/BUD-/BCH-/CST-/CLS- 等编号 |
| 菜单与路由 | 通过（2026-12-09 修复后） | 75 条 PM 菜单、73 个 distinct 权限；`/getRouters` 已无重复路由名，`/pm/change`、`/pmc/change` 均可达（P1-5 修复） |

## 五、上线前检查清单（20 项）

| # | 检查项 | 结果 |
|---|---|---|
| 1 | 后端完整编译打包 | 通过（jar SHA-256 1857e6…，class 与源码一致） |
| 2 | 前端完整构建 | 通过（build:prod 退出码 0） |
| 3 | 依赖版本无冲突 | 部分（编译/运行无冲突；未跑全量 dependency:tree） |
| 4 | 无调试代码/无效接口 | 通过（PM 前端 0 console.log/TODO；158 端点全部映射） |
| 5 | 无敏感配置硬编码 | 通过（DB/Redis 口令均为 `${ENV}`） |
| 6 | 各模块 DDL 与实际库一致 | 部分（PM 32/32 漂移 0；其他模块未逐表比对） |
| 7 | 初始化数据完整 | 通过（字典 49 类/212 值、菜单 75、规则 13、片段 65 指纹与种子一致） |
| 8 | 唯一约束/索引合理 | 通过 |
| 9 | 升级脚本验证 | 部分（种子可重放且幂等；01 为一次性脚本，重放报 duplicate index） |
| 10 | 备份恢复可用 | 通过（dump 519MB → 还原到临时库，255/255 表行数逐表一致） |
| 11 | 核心流程端到端 | 部分（PM-001~015 中 14 通过、1 部分失败（PM-014：E7/E10 未修）） |
| 12 | 跨模块数据关联 | 部分（BOM 版本校验缺陷；文件隔离、用户状态已于 2026-12-09 修复） |
| 13 | 异常操作提示明确 | 通过（2026-12-09 修复 PM-013a） |
| 14 | 权限与数据隔离 | 通过（2026-12-09 修复后：E8-b/c 403，项目列表按负责人/ACTIVE 成员过滤） |
| 15 | 关键操作审计 | 通过（85 写端点 @Log；文件访问/项目状态日志实测） |
| 16 | 接口响应时间 | 通过（最慢 workbench_stats 11.9ms；列表 4.5–11.9ms） |
| 17 | 分页/复杂查询性能 | 通过（同上，均为毫秒级） |
| 18 | 并发操作无明显数据错误 | **不通过**（E10-a 重复结项；E9-a 预算并发正常） |
| 19 | 日志与异常监控 | 通过（sys-info/sys-error + GlobalExceptionHandler） |
| 20 | 部署/回滚/恢复验证 | 部分（启动、备份恢复已验证；回滚演练未执行） |

**统计：通过 13 / 部分 6 / 不通过 1。**

## 六、执行顺序与结果（按建议 10 阶段）

| 阶段 | 工作 | 结果 |
|---|---|---|
| 1 | Git 仓库与结构 | 完成；**PM 代码全部 untracked**（P2-7） |
| 2 | 数据库结构 | 完成；DDL 漂移 0、种子幂等、备份恢复通过 |
| 3 | 后端编译静态检查 | 完成；纯 Java 无 Lombok、分层与注解合规 |
| 4 | 前端编译页面检查 | 完成；P1-5 修复后 13/13 页面可达（change 页 2026-12-09 恢复） |
| 5 | 单元测试 | **无测试可跑（0 个测试源）** |
| 6 | 接口测试 | 完成；114 项断言覆盖 |
| 7 | 业务流程测试 | 完成；PM-001~015 |
| 8 | 跨模块集成 | 完成；见第四节 |
| 9 | 安全与性能 | 完成；权限隔离修复后通过（E8-b/c 403），性能抽查通过 |
| 10 | 部署验收 | 部分；启动/恢复通过，回滚未演练 |

---

## 七、缺陷清单

### P1（阻断上线）

**P1-1 文件项目级授权未落实（越权下载）** —— **已修复（2026-12-09）**
- 原证据：E8-b 非成员可列文件（200，1 行）；E8-c 非成员无授权下载成功（54 字节）；E8-d 仅 RBAC 层 403
- 原位置：`bory-pm/src/main/java/com/bory/pm/service/impl/PmFileServiceImpl.java:400`（`prepareDownload` 仅校验扫描状态；授权表仅 `grantPermission` 写入，读取路径无校验）
- 已实施：`PmProjectServiceImpl` 新增 `canReadProject/requireProjectReadAccess/listReadableProjectIds`（管理员/全量数据权限、负责人、ACTIVE 成员）；`PmFileServiceImpl` 在读路径（`listFolderTree/pageFiles/getFileMeta/prepareDownload/listPermissions/listRelations/pageAccessLogs`）增加校验；非成员需命中 `pm_file_permission`（USER/DEPT/ROLE 授权对象，FILE 或目录祖先继承，`expires_at` 未过期，VIEW<DOWNLOAD<EDIT<MANAGE 覆盖），下载被拒写 DENIED 审计
- 复验：E8-b 返回 403"无权访问该项目文件"、E8-c 返回 403"无权下载该文件"；E8-e/f/g 正向对照（显式授权后列表仅返回被授权文件、可下载）全部 PASS，回归 `/tmp/pm_accept_run7.log`（112/117）
- 范围说明：本次落实读/下载隔离；上传/追加版本/删除/授权等写路径仍由菜单 RBAC + 项目可编辑性（未结项/未取消）控制，未加"项目成员"维度——如需"仅成员可写"需另立需求

**P1-2 结项缺"任务完成"门禁**
- 证据：E7 项 `passed=True, task2=IN_PROGRESS`，5 项门禁全 PASS，结项成功
- 位置：`PmClosureServiceImpl.java:213`（`buildCheck` 五门禁无任务项）
- 修复：新增 `NO_UNFINISHED_TASK` 门禁（排除 CANCELLED），同步前端结项检查展示；补 PM-014 用例。

**P1-3 并发结项不幂等**
- 证据：E10-a 两次并发 close 均 200，`pm_project_closure` CLOSED 记录=2，状态日志 CLOSE×2
- 位置：`PmClosureServiceImpl.java:103`（`close` 的状态判断与插入非原子）
- 修复：以 `UPDATE pm_project SET status='CLOSED' ... WHERE id=? AND status IN ('ACTIVE','ON_HOLD')` 条件更新抢占，受影响行=0 即拒绝；或对项目加 `SELECT ... FOR UPDATE`；可为 `(project_id, closure_status='CLOSED')` 加唯一约束兜底。

**P1-4 阶段可跳过前序阶段启动**
- 证据：E6 阶段 1 未完成，阶段 2 START 返回 200
- 位置：`PmProjectPhaseServiceImpl.java:261`（`startPhase` 无前序校验）
- 修复：启动前校验前一 `sort_order` 阶段为 COMPLETED/allow_next_phase=1；补用例。

**P1-5 项目变更页 404（路由重名）** —— **已修复（2026-12-09）**
- 证据：UI 巡检 `/pm/change` 显示 404；`/pmc/change` 正常；`getRouters` 中两者 route name 均为 `Change`
- 原位置：`sql/pm/05_pm_v1_menu_change.sql:10`（route_name 留空）、现库 `sys_menu.menu_id=3835`；同根因还有 计划跟踪/计划变更（`sql/pmc/04_pmc_v1_menu.sql`，menu_id 3866/3869，route_name 留空 → `Monitor`/`Change` 重名，后者覆盖前者）
- 已实施：种子补 `route_name`——`PmChange`（3835）、`PmcMonitor`（3866）、`PmcChange`（3869）；活库同步 `UPDATE sys_menu SET route_name=...` 三行
- 复验：`/getRouters` 重复路由名 0；`GET /pm/change/list` 200；内置浏览器打开 `http://localhost/pm/change` 正常渲染（面包屑"项目管理/项目变更"、搜索区、表格、新增变更按钮），经接口新增 `CHG-202612-00001` 后表格渲染该行（范围/原因/超级管理员/草稿/编辑·提交审批·取消·删除），删除后回到"暂无数据"，控制台 0 error；run8 全量回归与 run7 失败集完全一致

**P1-6 任务中心缺甘特图/看板** —— **已修复（2026-12-09，随前端 IA 重建落地）**
- 原证据：方案文档 8.4 "列表/甘特图/看板三种视图"；`bory-ui/src/views/pm/task/index.vue:988` 仅 1 个 Tab
- 已实施：新任务管理页 `views/project/task/index.vue` 提供列表/看板双视图（看板按 TODO/IN_PROGRESS/BLOCKED/COMPLETED 四列，卡片含编号/类型/名称/负责人/截止/进度），另有独立甘特图页 `views/project/task/gantt/index.vue`（按月/日刻度、今日线、周末底色、状态图例、未排期任务、依赖列表），任务页顶栏一键跳转甘特；视图均基于 `listProjectTasks`/`listTaskDependencies`
- 复验：看板渲染 4 列 2 卡、抽屉打开正常；甘特渲染阶段分组与任务条；控制台 0 error（详见"十、前端信息架构重建"）

**P1-7 停用/不存在用户可被分配** —— **已修复（2026-12-09）**
- 证据：E2-a 停用用户加成员 200；E2-c/E2-d 停用/不存在用户任务负责人 200
- 原位置：`PmProjectMemberServiceImpl.java:78`（仅查存在）、`PmProjectTaskServiceImpl.java:559`（`replaceMembers` 无校验）、任务 `ownerUserId` 同样未校验
- 已实施：统一校验"存在、`del_flag='2'` 视为不存在、`status='0'` 方可指派"——`PmProjectMemberServiceImpl.java:96-102`；`PmProjectTaskServiceImpl.java:571`（`requireActiveUser`，覆盖创建/编辑负责人与 `replaceMembers`）；`PmProjectServiceImpl.java:184-191/275-282`（项目负责人同规则）
- 复验：E2-a/b/c/d 全部由 200 变为业务拒绝，回归 `/tmp/pm_accept_run4.log`

### P2（上线前应修）

**P2-1 预算变更可绕过乐观锁** —— **已修复（2026-12-09）**
- 原位置：`PmBudgetServiceImpl.java:329`（`if (dto.getVersion()!=null) budget.setVersion(...)`）
- 证据：E9-b 不带 version 的变更返回 200
- 已实施：`PmBudgetServiceImpl.java:335` 强制 `OptimisticLockUtils.requireVersion(dto.getVersion(), "预算")`；版本号无条件回写，删除空值分支；`PmBudgetChangeDTO` 注释改为必填
- 复验：E9-b 返回 409"请求缺少预算的版本号，请刷新页面后重试"；前端调整页原本就回传 `sourceBudget.version`，无需改动

**P2-2 BOM 版本不校验存在性**
- 位置：`PmRdServiceImpl.java:228`。证据：INT-2c 传 `bomVersionId=999999999999` 返回 200。
- 修复：校验 bomId 在 `material_bom` 存在且版本属于该 BOM（本仓 BOM 版本为字段而非版本表）。

**P2-3 未评审完成阶段触发 NPE 500** —— **已修复（2026-12-09）**
- 原位置：`PmProjectPhaseServiceImpl.java:294`（`GATE_PASS_SET.contains(null)`，`Set.of` 对 null 抛 NPE）
- 证据：PM-013a 返回 500"系统内部错误"
- 已实施：`PmProjectPhaseServiceImpl.java:294-295` 先判 `gateResult == null` 再查集合，返回业务提示
- 复验：PM-013a/b/c 全部 PASS，后端日志无 `NullPointerException`

**P2-4 成本超预算无控制规则**
- 证据：E5 成本 20000 > 预算 12000 成功创建，无提示。需产品裁决硬控/预警阈值并实现。

**P2-5 项目级数据范围未实现** —— **已修复（2026-12-09）**
- 原证据：E8-b 非成员可见他人项目文件；`pageProjects` 无成员过滤
- 已实施：`PmProjectServiceImpl.pageProjects` 对非管理员/非全量数据权限用户追加"负责人 或 `pm_project_member` ACTIVE 成员"过滤（与 `pageMyProjects` 同规则，`is_deleted=0`）；`PmProjectController` 详情/概览/状态履历先 `requireProjectReadAccess`；文件服务读路径复用同一判定。部门维度 V1 未引入（如后续要求部门隔离需另立需求）
- 复验：E8-b 非成员列表 403；管理员列表不受影响（E1 通过）；E8-e/f/g 证明授权后可读/可下载，回归 `/tmp/pm_accept_run7.log`

**P2-6 零单元测试**
- 证据：前后端测试源均为 0；mvn 构建 0 tests。建议至少覆盖 Service 状态机、乐观锁、结项门禁、权限校验，并将 `per/pm_accept.py` 纳入回归。

**P2-7 PM 代码未入库**
- 证据：`bory` 仓库 `?? bory-pm/`、`?? sql/pm/`；`bory-ui` 仓库 `?? src/views/pm/`、`?? src/api/pm/`。上线前必须提交并打 tag（本次审计未改动版本库）。

### P3（建议）

**P3-1 82 个非主键字段缺注释**：closure(23)、gate_review(14)、worklog(14)、task_log(13)、budget_allocation(12)、task_member(8)。

**P3-2 01 DDL 为一次性脚本**：重放报 `ERROR 1061 Duplicate key name 'idx_pm_file_access_log_action_code'`（第 39 行）；需在运维手册标注"仅新库执行"，或改为可重入守卫。

**P3-3 编号序列已前进**：截至 2026-12-09 run8 后（period 202612）PROJECT 23、PM_TASK 38、PM_BUDGET 12、PM_ISSUE 20、PM_CLOSURE 25、PM_CHANGE 1；每跑一轮回归都会继续前进（验收产生）。正式上线若需从 00001 起号，需清空 PM 数据后专项重置 `sys_number_sequence` 并留存审计记录（不可直接回退已使用编号）。

---

## 八、上线判定与下一步

**判定：不具备上线条件。** 剩余 3 项后端 P1（P1-2 结项任务门禁、P1-3 并发结项幂等、P1-4 阶段顺序门禁）；P1-7、P1-1、P1-5、P1-6、P2-1、P2-3、P2-5 已于 2026-12-09 修复并通过全量回归。前端信息架构已按"驾驶舱 + 项目档案 + 计划执行 + 预算成本 + 风险质量 + 项目文件"重建并逐页验证（见第十节），前端侧不再构成上线阻断。

建议修复顺序：

1. ~~P1-7、P1-1、P2-1、P2-3、P2-5~~（已修复）
2. ~~P1-5（菜单 route_name 数据修复）~~（2026-12-09 已修复并复验）
3. ~~P1-6（甘特/看板）~~（2026-12-09 随前端 IA 重建落地：任务页列表/看板 + 独立甘特页）
4. P1-2、P1-3、P1-4（结项/阶段门禁与幂等）→ 2 天，并补并发与门禁用例
5. 回归：重跑 `per/pm_accept.py` 至 117/117 或仅剩已裁决项；再执行备份/恢复与回滚演练

## 九、修复进展（2026-12-09）

已修复并回归验证 6 项：

| 项 | 修改点 | 行为变化 | 证据 |
|---|---|---|---|
| P1-7 | `PmProjectMemberServiceImpl.java:96-102`；`PmProjectTaskServiceImpl.java:571`（`requireActiveUser`，覆盖创建/编辑负责人、`replaceMembers`）；`PmProjectServiceImpl.java:184-191/275-282` | 停用（`status!='0'`）或已删除（`del_flag='2'`）用户不能成为项目成员、任务负责人、共同负责人、项目负责人 | E2-a/b/c/d 由 200 变为业务拒绝 |
| P2-1 | `PmBudgetServiceImpl.java:335` 强制 `requireVersion`；版本号无条件回写；`PmBudgetChangeDTO` 注释改为必填 | 预算调整不带 version 返回 409"请求缺少预算的版本号，请刷新页面后重试" | E9-b PASS（409） |
| P2-3 | `PmProjectPhaseServiceImpl.java:294-295` 先判 `gateResult == null` 再查 `GATE_PASS_SET` | 未评审完成阶段返回业务提示，不再 NPE 500 | PM-013a/b/c 全 PASS；日志 `NullPointerException` 计数 0 |
| P1-1 | `PmProjectServiceImpl.canReadProject/requireProjectReadAccess/listReadableProjectIds`；`PmFileServiceImpl` 读路径全套校验 + `grantWrapper`/`hasFileGrant`/`listGrantedFileIds`/`folderChain`/`descendantFolderIds` | 文件读/下载需项目负责人/ACTIVE 成员/管理员/全量数据权限，或命中 `pm_file_permission`（USER/DEPT/ROLE、FILE/目录继承、有效期、VIEW<DOWNLOAD<EDIT<MANAGE）；下载被拒写 DENIED 审计 | E8-b 403"无权访问该项目文件"；E8-c 403"无权下载该文件" |
| P1-5 | `sql/pm/05_pm_v1_menu_change.sql`（`route_name='PmChange'`）；`sql/pmc/04_pmc_v1_menu.sql`（`PmcMonitor`/`PmcChange`）；活库 `sys_menu` 3835/3866/3869 同步 UPDATE | `/pm/change`、`/pmc/change`、`/pmc/monitor` 不再路由重名，页面可达 | `/getRouters` 重复名 0；浏览器渲染 `/pm/change`（列表/新增按钮/控制台 0 error）；`/pm/change/list` 200 |
| P2-5 | `PmProjectServiceImpl.pageProjects` 负责人/ACTIVE 成员过滤；`PmProjectController` 详情/概览/状态履历先 `requireProjectReadAccess` | 非管理员/非全量数据权限用户只能列出、打开自己负责或参与的项目 | E8-b 403；E1 管理员列表不受影响 |

- 编译/打包：`/tmp/pm_fix_compile.log`、`/tmp/pm_fix2_package.log`、`/tmp/pm_build6.log` 均 BUILD SUCCESS
- 产物核验：当前 jar SHA-256 `343c67982ece96183cfe3ce5411857fe62a346c0dee773fa917c3f544422726f`；jar 内 `PmProjectServiceImpl/PmFileServiceImpl/IPmProjectService/PmProjectController` class 哈希与本轮 `target/classes` 逐一相等（被测物即当前源码）
- 全量回归：`/tmp/pm_accept_run7.log` **PASS=112 FAIL=5 TOTAL=117**（本轮脚本新增 E8-e/f/g 正向授权对照，114→117），失败项恰为其余未修缺陷（E6、E5、INT-2c、E7、E10-a），无新增失败；修复后首轮为 `/tmp/pm_accept_run6.log`（109/114）
- P1-5 复验（run8）：`/tmp/pm_accept_run8.log` **PASS=112 FAIL=5 TOTAL=117**，失败集与 run7 完全相同；本轮未改后端代码，被测物为 IDEA 直接运行的 `target/classes`（PID 1700，2026-12-09 08:07 启动；`bory-admin.jar` 已不在磁盘），E8-b/c 403 在该产物上同样复现
- 回归脚本加固：原 `/tmp/pm_accept.py` 随系统清理 /tmp 被删除；本轮按会话记录重放全部修改（1 次 Write + 3 次 Edit + 7 段补丁）精确重建，run8 结果与 run7 全等即重建校验通过；脚本已入库 `per/pm_accept.py`，后续以仓库副本为准
- E8-b 断言口径变更：修复前为缺陷探测（期望 200+行；run5 中该断言 PASS 恰说明越权仍存在），修复后改为期望 403；run6/run7/run8 为修复后对照，E8-e/f/g 为正向前置授权对照，防止"只拦不放"
- 前端无需改动：预算调整页本就回传 `sourceBudget.version`（`bory-ui/src/views/pm/budget/index.vue:367`）
- 数据清理：run8 后 `pm_project_task` / `pm_file_object` / `pm_file_permission` / `pm_file_access_log` / `pm_project_closure` / `pm_project_budget` / `pm_project_change` 均为 0；`pm_project=1` 为 08:09 手工创建的项目（PRJ-202612-00021"DRAFT 这是一个项目"，非验收脚本产生，保留）；编号序列随回归前进（见 P3-3）
- 运行环境：审计期进程 PID 38099 → 87765 → 96774 → 4874（jar）；P1-5 复验期后端由 IDEA 直接运行（PID 1700，classpath 指向各模块 `target/classes`），8080 验收环境可用；如需 jar 交付需重新 `mvn package` 并重记 SHA

## 十、前端信息架构重建与页面验证（2026-12-09）

### 10.1 重建目标与落地结果

按"项目驾驶舱 + 项目档案 + 计划执行 + 预算成本 + 风险质量 + 项目文件"的工作流 IA 重建，不按数据库表逐张建菜单；保持 V1.0 规则：无审批工作流、项目负责人可跨部门、任务多共同负责人、预算=项目总预算/阶段预算/月度预算三级、单项目单 BOM、V1 不关联采购订单、文件中心独立、结项严格检查、工业 ERP 风格（方形控件/紧凑布局）。

- 菜单根：`sys_menu` 3761（path=`project`，route_name=`Pm`），新增菜单 3900–3960；`/getRouters` 中 `/project` 路由 43 条，重复 route name 0
- 原 `/pm/*` 页面保留为隐藏路由（历史 URL 不 404，不出现在新菜单）；`rd`/`prototype` 保留为可见附加菜单
- 新页面全部位于 `bory-ui/src/views/project/*`，共享组件 `shared/ProjectSelect.vue`、`shared/TaskFormDialog.vue`、`shared/useUserOptions.ts`、`shared/utils.ts`
- 工作台 `/project/detail/:id`：顶部概览 + 11 个标签页（概览/阶段/任务/成员/预算/成本/问题/需求/交付物/文件/BOM）

### 10.2 逐页验证

浏览器巡检覆盖：驾驶舱、项目列表、项目工作台（11 标签）、阶段计划（左树右详情）、任务管理（列表/看板/抽屉）、甘特图、我的任务、工时登记、任务操作记录、项目成员、项目预算、预算执行分析、项目成本、项目问题、项目需求、项目交付物、阶段关卡检查、项目结项、项目文件中心、基础配置 ×4（项目类型/任务分类/交付物分类/编码规则）、rd、prototype。

- 全部页面渲染正常，控制台 0 error，XHR 无 4xx/5xx
- 端到端：任务管理新建任务（负责人下拉、计划起止、共同负责人）→ 成功提示"任务已创建"、列表出现 `TSK-202612-00040` → 看板 4 列渲染、抽屉（信息/成员/依赖/日志）正常 → 甘特页阶段分组、任务条、今日线、依赖列表正常；验证后测试任务已通过 API 删除，手工项目 PRJ-202612-00021 未触碰
- 面包屑复验：`task-log` → 首页/项目管理/计划与任务/任务操作记录；`task-category`/`deliverable-category` 叶子正确
- 类型检查：`npx vue-tsc --noEmit` 仅存量 14 项（equipment/device/Erp 组件等，与 PM 无关），无新增
- 全量回归：`/tmp/pm_accept_run8.log` **PASS=112 FAIL=5 TOTAL=117**，失败集与 run7 完全一致（E6/E5/INT-2c/E7/E10-a，均为未修后端缺陷）

### 10.3 本轮修复的前端及配套缺陷

| 编号 | 现象 | 根因/位置 | 修复与证据 |
|---|---|---|---|
| F1 | 新建任务报"数据处理失败，请联系管理员"（500，`Column 'owner_user_id' cannot be null`） | `PmProjectTaskServiceImpl.replaceMembers:648` 在无共同负责人时把 `owner_user_id` 置空；`createTask` 未从成员推导负责人 | `replaceMembers` 增加空值守卫（无 primary/firstResponsible 时保留原负责人）；`createTask` 从 members 推导负责人并校验"任务负责人不能为空"+`requireActiveUser`；API 创建返回 200（id 2130465521542725634），UI 创建成功 |
| F2 | 看板/甘特/预算分析渲染抛错（`options.find is not a function`） | `task/index.vue:182`、`gantt/index.vue:161`、`budget/analysis/index.vue:60` 在 script computed 中把 `useDict` 的 Ref 直接传给 `dictLabel` | 改为 `.value`；看板、甘特、分析页复验 0 error |
| F3 | 含连字符的路由（task-log/task-category/deliverable-category）面包屑缺叶子或错位 | 全局 `Breadcrumb/index.vue:26` 正则 `/\/\w+/gi` 在 `-` 处截断 | 改为 `/\/[^/]+/g`；四条路由复验通过 |
| F4 | 任务操作记录从空进度变更时显示"% → 0%" | `task/index.vue:556` 用 `!== undefined` 判断可空字段 | 改为 `!= null` |

说明：巡检中曾出现"点击项目名 URL 变化但页面停留列表"，定位为隐藏浏览器标签页挂起 `requestAnimationFrame` 导致 `<transition mode="out-in">` 离场动画不结束（打补丁改为 setTimeout 后同一操作正常渲染工作台），属验证环境产物，非产品缺陷。

### 10.4 与方案菜单树的偏差登记

1. 项目分类：以字典维护（项目表单下拉），未单列菜单；项目类型/任务分类/交付物分类/编码规则在"项目基础配置"下
2. 预算分配：并入"项目预算"页（项目总/阶段/月度三级同页维护），未单列菜单
3. 文件中心：目录/文件/版本/权限/操作记录合并为单页多标签（资源管理器式），未按 5 个菜单拆分
4. 我的任务：仅列主负责人任务；共同负责人任务在"项目任务"页查看，页面顶部有说明
5. 任务操作记录：菜单保留全量流水页，任务抽屉内同时提供单任务时间线
6. 未新增任何采购订单入口/BOM 多版本关联，保持单 BOM 与 V1 边界

## 附：验收证据索引

- 自动化脚本：`per/pm_accept.py`（审计期位于 `/tmp/pm_accept.py`，随 /tmp 清理后按会话记录重建入库）；当前日志 `/tmp/pm_accept_run8.log`（P1-5 复验，112/117）；历史各轮日志 run3 103/114、run4 107/114、run5 108/114、run6 109/114、run7 112/117 已随 /tmp 清理删除，结论以本报告记录为准
- 后端运行日志：审计期 `/private/tmp/pm_backend_accept.log`（含 PM-013a NPE 堆栈、并发结项两条 CLOSED 插入、结项后只读拦截；已随 /tmp 清理）
- 数据库备份：`/tmp/aerps_backup.sql`（519MB；已随 /tmp 清理）；恢复比对 255/255 表行数一致，临时库已删除
- 种子/DDL 临时库验证：字典 49 类/212 值、菜单 75、规则 13、片段 65 指纹与活库完全一致；4 次重放指纹不变；32/32 表 DDL 漂移 0；临时库已删除
- 前端巡检（存量 `/pm/*`）：13/13 页面正常（P1-5 修复后补验 `/pm/change` 渲染、列表与操作按钮）、XHR 无 4xx/5xx、控制台无 error；控件计算样式 3px/24px/12px
- 前端巡检（新 IA `/project/*`，2026-12-09）：43 条路由逐页渲染正常（24 个可见页面含工作台 11 标签）、控制台 0 error、XHR 无 4xx/5xx；任务创建→列表→看板→抽屉→甘特端到端通过；测试任务已清理，手工项目 PRJ-202612-00021 保留；详见第十节
- 环境清理：验收产生的任务/文件/审计用户/临时授权均已清零（`pm_task=0, pm_file=0, audit_user=0`）；`pm_project=1` 为 08:09 手工创建的项目（PRJ-202612-00021，非验收产物）
