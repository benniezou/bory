# HRM V1.0 计划 A 验收记录（组织人事）

> 对应计划：`docs/superpowers/plans/2026-12-14-hrm-a-scaffold-org-person.md`（Task 14）
> 对应规格：`docs/superpowers/specs/2026-12-14-hrm-v1-design.md`
> 执行日期：2026-12-14；执行环境：本地 main 分支 + Docker MySQL `aerps`

## 1. 全量构建门禁

- 命令：`mvn -o clean verify`（JAVA_HOME=jdk-25）
- 结果：**BUILD SUCCESS**，17 个模块全部 SUCCESS（含 bory-hrm），总耗时 42.6s，完成于 2026-12-14 19:56:52
- bory-hrm 新增单测：**34 / 34 通过，0 失败 0 错误**（8 个测试类：OrganizationServiceImplTest、OrgClosureSupportTest、HrmNoSequenceServiceTest、EmployeeServiceImplTest、EmploymentServiceImplTest、ChangeServiceImplTest、PositionServiceImplTest、SkillServiceImplTest）
- 前端（bory-ui 独立仓库）：`npm run build:prod` EXIT 0；`vue-tsc --noEmit` HRM 新增文件 0 错误（仅 fms/ap 4 条既有基线）

## 2. 数据库断言（aerps）

| 断言 | 期望 | 实测 | 结论 |
|---|---|---|---|
| `hr_%` 表数量 | 17 | 17 | ✅ |
| `sys_menu` 中 `hrm%` perms 数 | ≥60 | 68 | ✅ |
| admin 角色 hrm 授权数 | ≥60 | 68 | ✅ |
| `hr_employee` 中禁列（hire_date/exit_date/person_type/user_id） | 0 | 0 | ✅ |

补充证据：q310 迁移已登记（sys_schema_migration id=58）；q312 菜单种子已登记（sha256 aa986680…ea4f），重复执行幂等（二次重放计数不变），菜单 ID 4547–4651 全自增、无 3200–3399 固定区间冲突。

## 3. BE01-IT-015~028 用例映射

（编号与场景取自计划 Task 14 原文表格，逐条回读核对）

| 编号 | 场景（计划原文） | 实现位置 → 测试方法 | 结果 |
|---|---|---|---|
| BE01-IT-015 | 单根唯一 | `OrganizationServiceImplTest.createRoot_whenRootExists_shouldReject` | ✅ |
| BE01-IT-016 | 闭包自反/传递 | `OrgClosureSupportTest`（buildRowsForNewOrg_shouldAppendSelfRowAndOffsetParentDepths / rebuildRowsForMove_shouldCrossProductAncestorsWithSubtree / isInSubtree_shouldDetectCycle） | ✅ |
| BE01-IT-017 | 移动防环 | `OrganizationServiceImplTest.move_whenTargetInsideSubtree_shouldReject` | ✅ |
| BE01-IT-018 | 版本冲突 | `OrganizationServiceImplTest.create_whenVersionStale_shouldReject`（另 update_whenVersionStale_shouldReject） | ✅ |
| BE01-IT-019 | 工号序列格式 | `HrmNoSequenceServiceTest.nextNo_shouldIncrementAndFormat`（另 labor/EMPLOYMENT 前缀用例） | ✅ |
| BE01-IT-020 | 证件 HMAC 防重 | `EmployeeServiceImplTest.create_duplicateHmac_shouldTranslateToServiceException`（另 update 重算 HMAC 用例） | ✅ |
| BE01-IT-021 | 用工 E1~E4 | `EmploymentServiceImplTest`（create_valid / create_agencyWithoutProvider / create_overlappingPeriod / endEmployment_whenAlreadyEnded） | ✅ |
| BE01-IT-022 | AGENCY 一致性 | `EmploymentServiceImplTest.create_agencyWithoutProvider_shouldReject` | ✅ |
| BE01-IT-023 | 期间重叠 | `EmploymentServiceImplTest.create_overlappingPeriod_shouldReject` | ✅ |
| BE01-IT-024 | PRIMARY 唯一/异动执行 | `ChangeServiceImplTest.execute_transferShouldClosePrimaryAndInsertNewAssignment` | ✅ |
| BE01-IT-025 | 异动审批门禁 | `ChangeServiceImplTest.execute_whenNotApproved_shouldReject` | ✅ |
| BE01-IT-026 | 快照必填失败留痕 | `ChangeServiceImplTest.execute_transferWithoutSnapshot_shouldMarkFailed` | ✅ |
| BE01-IT-027 | 技能认证 | `SkillServiceImplTest.verify_shouldStampVerifier`（另 alreadyVerified 拒绝用例） | ✅ |
| BE01-IT-028 | 员工无账号列 | 第 2 节断言 SQL 第四项 = 0（hr_employee 无 hire_date/exit_date/person_type/user_id），实体/VO/DTO 无任何账号字段 | ✅ |

## 4. 运行时冒烟（待用户人工执行）

按计划 Task 14 Step 4，由用户执行：启动后端 `mvn -o -pl bory-admin spring-boot:run` 与前端 `cd bory-ui && npm run dev`，按序走通：登录 admin → 人事管理菜单可见 → 建根 → 建子部门 → 移动 → 停用 → 员工建档（自动工号）→ 用工关系 → 任职 → 异动审批+执行 → 技能认证。

状态：**未执行（待用户）**。前置条件：`bory.hrm.id-hmac.secret` 需在运行环境配置（证件写入失败关闭，未配置时建档带证件号会报"未配置证件HMAC密钥"）。

## 5. 范围说明

- 本记录只覆盖计划 A（组织人事域）。劳务域（§4.3/§4.4、q311/q313、Outbox、7 个劳务 Controller）归计划 B/C。
- Task 14 验收判定 = 构建门禁 ✅ + 数据库断言 ✅ + BE01-IT 映射 ✅；运行时冒烟为独立待办（见第 4 节）。
