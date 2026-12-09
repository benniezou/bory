# 项目管理 V1.0 待审枚举清单

- 日期：2026-12-08
- 事实来源：`bory/sql/pm/02_pm_v1_dict_seed.sql`（字典已按本清单落库）
- 评审方式：在「处理意见」列填 `确认` 或给出替换值域；**未回复的项按默认值暂定生效**。纯字典值调整只需改字典数据，不改代码；标注「需代码配合」的项如需调整请单独提出。

## 一、已定稿（方案字段字典已给值域，9 域，无需评审）

| 域 | 名称 | 值域（* 为默认值） |
|---|---|---|
| erp_pm_project_status | 项目状态 | DRAFT=草稿* / ACTIVE=进行中 / ON_HOLD=暂停 / CLOSED=已结项 / CANCELLED=已取消 |
| erp_pm_closure_status | 项目结项状态 | NOT_STARTED=未开始* / CHECKING=检查中 / READY=检查通过待关闭 / CLOSED=已关闭 / REJECTED=检查未通过 |
| erp_pm_task_status | 任务状态 | TODO=待开始* / IN_PROGRESS=进行中 / BLOCKED=阻塞 / COMPLETED=已完成 / CANCELLED=已取消 |
| erp_pm_task_member_role | 任务成员角色 | RESPONSIBLE=共同责任人* / COLLABORATOR=协作人 |
| erp_pm_task_member_status | 任务成员责任状态 | ACTIVE=进行中* / COMPLETED=已完成 / WITHDRAWN=已退出 |
| erp_pm_worklog_status | 工时记录状态 | DRAFT=草稿* / CONFIRMED=已确认 / VOID=已冲销 |
| erp_pm_budget_status | 预算状态 | DRAFT=草稿* / ACTIVE=生效 / FROZEN=冻结 / CLOSED=已关闭 |
| erp_pm_gate_result | 阶段评审结果 | PASS=通过 / CONDITIONAL_PASS=有条件通过 / FAIL=不通过 |
| erp_pm_delivery_status | 交付物交付状态 | PLANNED=已计划* / IN_REVIEW=审核中 / ACCEPTED=已验收 / DELIVERED=已交付 / REJECTED=已驳回 |

## 二、待审默认值（40 域）

### 2.1 高风险：直接影响状态机 / 门禁 / 数据可改性

| # | 域 | 值域（* 为默认值） | 待确认问题 | 处理意见 |
|---|---|---|---|---|
| 1 | erp_pm_budget_change_status | DRAFT=草稿* / SUBMITTED=已提交 / CONFIRMED=已确认 / REJECTED=已驳回 / CANCELLED=已取消 | 本轮「创建调整即生效、无审批流」，状态仅作留痕；是否需要走审批？（需代码配合） | |
| 2 | erp_pm_cost_status | DRAFT=草稿* / CONFIRMED=已确认 / VOID=已作废 | 确认/作废两态是否够用，是否要加 SUBMITTED 审批中 | |
| 3 | erp_pm_cost_category | LABOR=人工 / MATERIAL=材料* / EQUIPMENT=设备 / OUTSOURCE=外协 / TRAVEL=差旅 / OTHER=其他 | 是否对齐财务科目编码 | |
| 4 | erp_pm_cost_source_type | MANUAL=手工录入* / PURCHASE=采购 / WORKLOG=工时折算 / IMPORT=导入 | V1 仅启用 MANUAL，其余为预留 | |
| 5 | erp_pm_change_status | DRAFT=草稿* / SUBMITTED=已提交 / APPROVED=已批准 / REJECTED=已驳回 / CANCELLED=已取消 | 批准的变更是否要自动回写项目/预算数据？（本轮不回写，需代码配合） | |
| 6 | erp_pm_issue_status | OPEN=待处理* / IN_PROGRESS=处理中 / RESOLVED=已解决 / CLOSED=已关闭 / CANCELLED=已取消 | 结项门禁以「存在 HIGH/CRITICAL 且非 RESOLVED/CLOSED/CANCELLED」拦截 | |
| 7 | erp_pm_issue_severity | LOW=低 / MEDIUM=中* / HIGH=高 / CRITICAL=严重 | HIGH/CRITICAL 定为「严重问题」集合，结项硬门禁；P0–P3 口径是否需要映射 | |
| 8 | erp_pm_requirement_status | DRAFT=草稿* / CONFIRMED=已确认 / IN_DEV=开发中 / VERIFIED=已验证 / CLOSED=已关闭 / CANCELLED=已取消 | 修订版本时旧版本回退到哪个状态？本轮未强改旧版本状态（需代码配合） | |
| 9 | erp_pm_milestone_status | PENDING=待达成* / ACHIEVED=已达成 / MISSED=已逾期 / CANCELLED=已取消 | MISSED 是否要求系统自动判定逾期 | |
| 10 | erp_pm_phase_status | NOT_STARTED=未开始* / IN_PROGRESS=进行中 / COMPLETED=已完成 / CANCELLED=已取消 | 完成门禁：gate_required=0 或评审 PASS/CONDITIONAL_PASS | |
| 11 | erp_pm_project_member_role | PM=项目经理* / ENGINEER=工程师 / QA=品质 / PURCHASER=采购 / FINANCE=财务 / OTHER=其他 | 角色是否按公司组织扩展 | |
| 12 | erp_pm_project_member_status | ACTIVE=在岗* / SUSPENDED=暂停 / LEFT=已退出 | LEFT 后同人再次加入如何处理（本轮新建行，受 UK(project,user,role) 约束） | |
| 13 | erp_pm_bom_relation_status | ACTIVE=生效* / REPLACED=已替换 / RELEASED=已发布 / OBSOLETE=已作废 | 项目仅允许 1 条 ACTIVE 关联，切链写历史；RELEASED 与 ACTIVE 的语义差异待定 | |
| 14 | erp_pm_file_status | UPLOADED=已上传* / AVAILABLE=可用 / LOCKED=已锁定 / ARCHIVED=已归档 | V1 上传即 AVAILABLE，其余为预留 | |
| 15 | erp_pm_file_scan_status | PENDING=待扫描* / CLEAN=扫描通过 / INFECTED=发现威胁 / ERROR=扫描异常 / SKIPPED=已跳过 | 下载硬门禁仅放行 CLEAN；是否接入实际杀毒引擎（需代码配合） | |
| 16 | erp_pm_deliverable_review_status | PENDING=待审核* / APPROVED=已通过 / REJECTED=已驳回 | 交付登记要求 APPROVED；是否需要会签 | |
| 17 | erp_pm_gate_review_type | ENTRY=进入阶段* / EXIT=退出阶段 / ADHOC=专项 | 评审与阶段放行关系：本轮 PASS/CONDITIONAL_PASS→allow_next_phase=1 | |

### 2.2 中风险：分类 / 来源 / 展示型

| # | 域 | 名称 | 值域（* 为默认值） | 处理意见 |
|---|---|---|---|---|
| 18 | erp_pm_priority | 项目/需求优先级 | LOW=低 / NORMAL=普通* / HIGH=高 / URGENT=紧急 | |
| 19 | erp_pm_project_source | 项目来源 | CUSTOMER=客户项目* / INTERNAL=内部项目 / RD=研发项目 | |
| 20 | erp_pm_task_type | 任务类型 | NORMAL=普通* / RD=研发 / PROTOTYPE=试制 / TEST=测试 / PURCHASE=采购 / OTHER=其他 | |
| 21 | erp_pm_task_dependency_type | 任务依赖类型 | FS=完成-开始* / SS=开始-开始 / FF=完成-完成 / SF=开始-完成 | |
| 22 | erp_pm_deliverable_type | 交付物类型 | DOCUMENT=文档* / DRAWING=图纸 / SAMPLE=样品 / REPORT=报告 / SOFTWARE=软件 / OTHER=其他 | |
| 23 | erp_pm_requirement_type | 需求类型 | FUNCTIONAL=功能* / PERFORMANCE=性能 / APPEARANCE=外观 / PACKAGING=包装 / OTHER=其他 | |
| 24 | erp_pm_requirement_source | 需求来源 | CUSTOMER=客户* / SALES=销售 / INTERNAL=内部 / AFTERSALES=售后 | |
| 25 | erp_pm_issue_type | 问题类型 | TECHNICAL=技术* / QUALITY=品质 / SCHEDULE=进度 / RESOURCE=资源 / SUPPLY=供应 / OTHER=其他 | |
| 26 | erp_pm_change_type | 项目变更类型 | SCOPE=范围* / SCHEDULE=进度 / COST=成本 / TECHNICAL=技术 / OTHER=其他 | |
| 27 | erp_pm_prototype_test_status | 试制测试状态 | PENDING=待测试* / TESTING=测试中 / PASSED=通过 / FAILED=不通过 | |
| 28 | erp_pm_customer_feedback_status | 客户反馈状态 | PENDING=待反馈* / RECEIVED=已反馈 / APPROVED=已确认 / REJECTED=已否决 | |
| 29 | erp_pm_rd_customer_approval | 研发客户确认状态 | PENDING=待确认* / APPROVED=已确认 / REJECTED=已否决 | |
| 30 | erp_pm_qa_link_type | 检验关联类型 | IQC=来料检验* / IPQC=过程检验 / FQC=终检 / OQC=出货检验 | |
| 31 | erp_pm_worklog_type | 工时类型 | NORMAL=正常* / OVERTIME=加班 / REWORK=返工 | |
| 32 | erp_pm_worklog_source | 工时来源 | MANUAL=手工录入* / TIMER=计时 / IMPORT=导入 | |
| 33 | erp_pm_status_action | 项目状态动作 | CREATE=创建 / UPDATE=编辑 / SUBMIT=提交 / START=启动* / PAUSE=暂停 / RESUME=恢复 / CLOSE=结项 / REOPEN=重开 / CANCEL=取消 | |
| 34 | erp_pm_file_folder_type | 文件目录类型 | PROJECT=项目目录* / TASK=任务目录 / DELIVERABLE=交付目录 / TEMP=临时目录 | |
| 35 | erp_pm_file_target_type | 文件授权对象类型 | USER=用户* / ROLE=角色 / DEPT=部门 | |
| 36 | erp_pm_file_resource_type | 文件资源类型 | FOLDER=目录 / FILE=文件* / VERSION=版本 | |
| 37 | erp_pm_file_object_type | 文件业务对象类型 | PROJECT=项目* / TASK=任务 / DELIVERABLE=交付物 / REQUIREMENT=需求 / PROTOTYPE=试品 / ISSUE=问题 / CHANGE=变更 / OTHER=其他 | |
| 38 | erp_pm_file_relation_type | 文件关系类型 | ATTACHMENT=附件* / REFERENCE=参考 / DELIVERABLE=交付件 | |
| 39 | erp_pm_file_access_action | 文件访问动作 | DOWNLOAD=下载* / PREVIEW=预览 / UPLOAD=上传 / DELETE=删除 / SHARE=分享 | |
| 40 | erp_pm_file_access_result | 文件访问结果 | SUCCESS=成功* / DENIED=拒绝 / NOT_FOUND=不存在 / ERROR=异常 | |

## 三、非字典的落地取舍（需知会，非枚举域）

1. **软删除列型**：全部 PM 表 `is_deleted` 采用 `tinyint NOT NULL DEFAULT 0`（0 存在 / 2 删除）+ 生成列 `active_flag`，沿用资产模块房内规范；若方案原文为 `char(1)`，属列型适配差异，逻辑等价。
2. **成本汇率硬门禁**：外币成本按 `cost_date` 取汇率档案快照（fx_rate / fx_rate_date / fx_source / fx_archive_id / fx_rate_type）；无档案则拒绝保存。是否允许手工录入汇率？
3. **文件扫描**：V1 不集成杀毒引擎——上传置 PENDING，由扫描结果接口上报，下载仅放行 CLEAN。是否为默认安全策略？
4. **预算调整**：创建即应用（无审批），仅留痕 before/after JSON。若需审批流需二次开发。
5. **变更管理**：V1 只记录 before/after 快照，不自动改写项目/预算数据。
6. **结项硬门禁 5 条**：交付物齐全且全部 DELIVERED/ACCEPTED；无未关闭的 HIGH/CRITICAL 问题；无未确认成本；最新生效预算的明细合计=预算总额；恰有 1 条生效 BOM 关联。

## 四、状态四段

- **生效约束**：以上默认值已随 `sql/pm/02_pm_v1_dict_seed.sql` 落库；未回复项按默认值暂定生效；纯值域调整改字典即可，无需改代码。
- **已定稿**：第一章 9 域（方案字段字典明确给出）。
- **已取消**：无。
- **仍开放**：第二章 40 域 + 第三章 6 项落地取舍。

## 五、实现落地裁定（本轮代码事实，供复核；非审批结论）

> 以下为后端实现时的具体取舍，逐条可在代码中定位。**均待业务复核**，复核前按现状生效。

1. **需求版本替代**：字典无 SUPERSEDED/OBSOLETE，修订后旧版本置 `CLOSED`，新版本从 `DRAFT` 起版；`PmRequirementServiceImpl`。
2. **里程碑流转**：按已 seed 的 `PENDING→ACHIEVED/MISSED/CANCELLED`、`MISSED→ACHIEVED/CANCELLED` 实现（方案口述的 NOT_STARTED/IN_PROGRESS/REACHED 未采用）；`PmProjectMilestoneServiceImpl`。
3. **预算调整落痕**：表无 before/after JSON 列，调整前后明细以压缩文本存入 `remark`，总额写 `before_amount/after_amount`；创建即 `CONFIRMED`（无审批流）；`PmBudgetServiceImpl`。
4. **预算冻结**：`FROZEN` 状态存在，冻结原因写 remark；仅 `DRAFT` 可删、可编辑。
5. **原型无 status 列**：仅 `test_status`（erp_pm_prototype_test_status）与 `customer_feedback_status`（默认 PENDING）；客户确认走 `erp_pm_customer_feedback_status`，研发档案的 `customer_approval_status` 没有专属字典校验。
6. **BOM 关联历史**：`to_bom_version_id` NOT NULL——首次关联不写历史；替换需 `changeReason` 并追加历史；解绑以 from=to=解绑版本、原因"取消BOM关联"落一条历史。
7. **QA 关联**：无 PUT 端点；`linkType`/`remark` 在关联时确定（默认 IQC）。
8. **文件下载门禁**：上传置 `PENDING`，仅 `CLEAN` 放行下载；被拒下载写 `DENIED` 访问日志。权限码无字典种子，固定集合 `VIEW/DOWNLOAD/EDIT/MANAGE`。
9. **阶段/里程碑/成员/评审权限**：库无 `pm:phase|milestone|member|gate:*` 种子，按裁定复用 `pm:project:query`（读）/`pm:project:edit`（写）；文件关联/扫描结果复用 `pm:file:upload`。
10. **变更批准**：`APPROVED` 只写 `effective_at`，不回写项目/预算（与第三章第 5 条一致）。
11. **成本外币**：无汇率档案即拒绝保存；`fx_rate_type` 默认 `DAILY`（该类型字典未 seed，值仅作档案查询键）。
12. **结项**：`PmClosureServiceImpl` 实现第三章第 6 条 5 项硬门禁；检查结果逐项返回 code/label/result/detail。
