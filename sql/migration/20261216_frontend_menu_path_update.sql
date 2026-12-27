-- 20261216_frontend_menu_path_update.sql
-- 前端其它模块目录按业务域整理后，同步 sys_menu.component 到新视图路径
-- 仅更新菜单组件路径，菜单 path、权限码与 HTTP 路由保持不变
-- 回滚：按下方每条记录将 component 从新路径改回旧路径（按 menu_id 精确匹配）
SET NAMES utf8mb4;

-- 100 用户管理 (system:user:list)
UPDATE sys_menu
SET component = 'system/access/user/index'
WHERE menu_id = 100
  AND component = 'system/user/index';

-- 101 角色管理 (system:role:list)
UPDATE sys_menu
SET component = 'system/access/role/index'
WHERE menu_id = 101
  AND component = 'system/role/index';

-- 102 菜单管理 (system:menu:list)
UPDATE sys_menu
SET component = 'system/access/menu/index'
WHERE menu_id = 102
  AND component = 'system/menu/index';

-- 103 部门管理 (system:dept:list)
UPDATE sys_menu
SET component = 'system/org/dept/index'
WHERE menu_id = 103
  AND component = 'system/dept/index';

-- 104 岗位管理 (system:post:list)
UPDATE sys_menu
SET component = 'system/org/post/index'
WHERE menu_id = 104
  AND component = 'system/post/index';

-- 106 参数设置 (system:config:list)
UPDATE sys_menu
SET component = 'system/setting/config/index'
WHERE menu_id = 106
  AND component = 'system/config/index';

-- 107 通知公告 (system:notice:list)
UPDATE sys_menu
SET component = 'system/setting/notice/index'
WHERE menu_id = 107
  AND component = 'system/notice/index';

-- 109 在线用户 (monitor:online:list)
UPDATE sys_menu
SET component = 'monitor/ops/online/index'
WHERE menu_id = 109
  AND component = 'monitor/online/index';

-- 110 定时任务 (monitor:job:list)
UPDATE sys_menu
SET component = 'monitor/ops/job/index'
WHERE menu_id = 110
  AND component = 'monitor/job/index';

-- 111 数据监控 (monitor:druid:list)
UPDATE sys_menu
SET component = 'monitor/ops/druid/index'
WHERE menu_id = 111
  AND component = 'monitor/druid/index';

-- 112 服务监控 (monitor:server:list)
UPDATE sys_menu
SET component = 'monitor/ops/server/index'
WHERE menu_id = 112
  AND component = 'monitor/server/index';

-- 113 缓存监控 (monitor:cache:list)
UPDATE sys_menu
SET component = 'monitor/ops/cache/index'
WHERE menu_id = 113
  AND component = 'monitor/cache/index';

-- 114 缓存列表 (monitor:cache:list)
UPDATE sys_menu
SET component = 'monitor/ops/cache/list'
WHERE menu_id = 114
  AND component = 'monitor/cache/list';

-- 118 编码规则 (system:coderule:list)
UPDATE sys_menu
SET component = 'system/setting/coderule/index'
WHERE menu_id = 118
  AND component = 'system/coderule/index';

-- 500 操作日志 (monitor:operlog:list)
UPDATE sys_menu
SET component = 'monitor/audit/operlog/index'
WHERE menu_id = 500
  AND component = 'monitor/operlog/index';

-- 501 登录日志 (monitor:logininfor:list)
UPDATE sys_menu
SET component = 'monitor/audit/logininfor/index'
WHERE menu_id = 501
  AND component = 'monitor/logininfor/index';

-- 2189 采购申请 (purchase:requisition:list)
UPDATE sys_menu
SET component = 'purchase/order/requisition/index'
WHERE menu_id = 2189
  AND component = 'purchase/requisition/index';

-- 2191 采购收货 (purchase:receipt:list)
UPDATE sys_menu
SET component = 'purchase/order/receipt/index'
WHERE menu_id = 2191
  AND component = 'purchase/receipt/index';

-- 2207 厂商合约 (purchase:agreement:list)
UPDATE sys_menu
SET component = 'purchase/sourcing/agreement/index'
WHERE menu_id = 2207
  AND component = 'purchase/agreement/index';

-- 3101 库存工作台 (inventory:dashboard:view)
UPDATE sys_menu
SET component = 'inv/stock/dashboard/index'
WHERE menu_id = 3101
  AND component = 'inv/dashboard/index';

-- 3103 入库操作 (inventory:receipt:list)
UPDATE sys_menu
SET component = 'inv/operation/receipt/index'
WHERE menu_id = 3103
  AND component = 'inv/receipt/index';

-- 3104 出库操作 (inventory:issue:list)
UPDATE sys_menu
SET component = 'inv/operation/issue/index'
WHERE menu_id = 3104
  AND component = 'inv/issue/index';

-- 3105 库存调拨 (inventory:transfer:list)
UPDATE sys_menu
SET component = 'inv/operation/transfer/index'
WHERE menu_id = 3105
  AND component = 'inv/transfer/index';

-- 3106 库存盘点 (inventory:count:list)
UPDATE sys_menu
SET component = 'inv/operation/count/index'
WHERE menu_id = 3106
  AND component = 'inv/count/index';

-- 3400 巡检计划 (production:inspPlan:list)
UPDATE sys_menu
SET component = 'production/order/inspection/plan/index'
WHERE menu_id = 3400
  AND component = 'production/inspection/plan/index';

-- 3401 巡检任务 (production:inspTask:list)
UPDATE sys_menu
SET component = 'production/order/inspection/task/index'
WHERE menu_id = 3401
  AND component = 'production/inspection/task/index';

-- 3411 资产台账 (asset:info:list)
UPDATE sys_menu
SET component = 'asset/base/info/index'
WHERE menu_id = 3411
  AND component = 'asset/info/index';

-- 3413 变更调拨 (asset:change:list)
UPDATE sys_menu
SET component = 'asset/base/change/index'
WHERE menu_id = 3413
  AND component = 'asset/change/index';

-- 3415 维修工单 (eam:repair:list)
UPDATE sys_menu
SET component = 'eam/maintenance/repair/index'
WHERE menu_id = 3415
  AND component = 'eam/repair/index';

-- 3416 折旧计提 (asset:depreciation:list)
UPDATE sys_menu
SET component = 'asset/base/depreciation/index'
WHERE menu_id = 3416
  AND component = 'asset/depreciation/index';

-- 3417 报废记录 (asset:scrap:list)
UPDATE sys_menu
SET component = 'asset/base/scrap/index'
WHERE menu_id = 3417
  AND component = 'asset/scrap/index';

-- 3434 维修查询 (eam:repair:query)
UPDATE sys_menu
SET component = 'eam/maintenance/repair/index'
WHERE menu_id = 3434
  AND component = 'eam/repair/index';

-- 3435 维修报修 (eam:repair:add)
UPDATE sys_menu
SET component = 'eam/maintenance/repair/index'
WHERE menu_id = 3435
  AND component = 'eam/repair/index';

-- 3436 开始维修 (eam:repair:start)
UPDATE sys_menu
SET component = 'eam/maintenance/repair/index'
WHERE menu_id = 3436
  AND component = 'eam/repair/index';

-- 3437 完结核验 (eam:repair:complete)
UPDATE sys_menu
SET component = 'eam/maintenance/repair/index'
WHERE menu_id = 3437
  AND component = 'eam/repair/index';

-- 3438 无法修复 (eam:repair:unrepairable)
UPDATE sys_menu
SET component = 'eam/maintenance/repair/index'
WHERE menu_id = 3438
  AND component = 'eam/repair/index';

-- 3444 待转固 (asset:capitalization:list)
UPDATE sys_menu
SET component = 'asset/base/capitalization/index'
WHERE menu_id = 3444
  AND component = 'asset/capitalization/index';

-- 3450 备件登记 (eam:repair:part)
UPDATE sys_menu
SET component = 'eam/maintenance/repair/index'
WHERE menu_id = 3450
  AND component = 'eam/repair/index';

-- 3502 委外发料 (outsource:issue:list)
UPDATE sys_menu
SET component = 'outsource/order/issue/index'
WHERE menu_id = 3502
  AND component = 'outsource/issue/index';

-- 3503 委外收货质检 (outsource:receipt:list)
UPDATE sys_menu
SET component = 'outsource/order/receipt/index'
WHERE menu_id = 3503
  AND component = 'outsource/receipt/index';

-- 3504 委外退补料 (outsource:return:list)
UPDATE sys_menu
SET component = 'outsource/order/return/index'
WHERE menu_id = 3504
  AND component = 'outsource/return/index';

-- 3505 月度对账 (outsource:reconcile:list)
UPDATE sys_menu
SET component = 'outsource/order/reconcile/index'
WHERE menu_id = 3505
  AND component = 'outsource/reconcile/index';

-- 3506 模具流转 (outsource:mold:list)
UPDATE sys_menu
SET component = 'outsource/support/mold/index'
WHERE menu_id = 3506
  AND component = 'outsource/mold/index';

-- 3507 外协仓配置 (outsource:warehouse:list)
UPDATE sys_menu
SET component = 'outsource/support/warehouse/index'
WHERE menu_id = 3507
  AND component = 'outsource/warehouse/index';

-- 3582 模具档案 (tooling:mold:list)
UPDATE sys_menu
SET component = 'tooling/mold/archive/index'
WHERE menu_id = 3582
  AND component = 'tooling/archive/index';

-- 3583 生产使用 (tooling:usage:list)
UPDATE sys_menu
SET component = 'tooling/lifecycle/usage/index'
WHERE menu_id = 3583
  AND component = 'tooling/usage/index';

-- 3584 寿命管理 (tooling:life:list)
UPDATE sys_menu
SET component = 'tooling/lifecycle/life/index'
WHERE menu_id = 3584
  AND component = 'tooling/life/index';

-- 3587 基础配置 (tooling:config:list)
UPDATE sys_menu
SET component = 'tooling/mold/config/index'
WHERE menu_id = 3587
  AND component = 'tooling/config/index';

-- 3660 资产分类 (asset:category:list)
UPDATE sys_menu
SET component = 'asset/base/category/index'
WHERE menu_id = 3660
  AND component = 'asset/category/index';

-- 3668 设备工作台 (eam:dashboard:view)
UPDATE sys_menu
SET component = 'eam/overview/dashboard/index'
WHERE menu_id = 3668
  AND component = 'eam/dashboard/index';

-- 3669 设备档案 (eam:equipment:list)
UPDATE sys_menu
SET component = 'eam/equipment/index'
WHERE menu_id = 3669
  AND component = 'eam/archive/index';

-- 3673 校准管理 (eam:calibration:list)
UPDATE sys_menu
SET component = 'eam/maintenance/calibration/index'
WHERE menu_id = 3673
  AND component = 'eam/calibration/index';

-- 3674 设备统计 (eam:statistics:view)
UPDATE sys_menu
SET component = 'eam/overview/statistics/index'
WHERE menu_id = 3674
  AND component = 'eam/statistics/index';

-- 3901 项目列表 (pm:project:list)
UPDATE sys_menu
SET component = 'pm/project/list/index'
WHERE menu_id = 3901
  AND component = 'project/project/index';

-- 3902 项目成员 (pm:project:query)
UPDATE sys_menu
SET component = 'pm/member/index'
WHERE menu_id = 3902
  AND component = 'project/member/index';

-- 3910 项目驾驶舱 (pm:workbench:view)
UPDATE sys_menu
SET component = 'pm/dashboard/index'
WHERE menu_id = 3910
  AND component = 'project/dashboard/index';

-- 3912 项目阶段 (pm:project:query)
UPDATE sys_menu
SET component = 'pm/phase/index'
WHERE menu_id = 3912
  AND component = 'project/phase/index';

-- 3913 项目任务 (pm:task:list)
UPDATE sys_menu
SET component = 'pm/task/board/index'
WHERE menu_id = 3913
  AND component = 'project/task/index';

-- 3914 甘特图 (pm:task:query)
UPDATE sys_menu
SET component = 'pm/task/gantt/index'
WHERE menu_id = 3914
  AND component = 'project/task/gantt/index';

-- 3915 我的任务 (pm:task:query)
UPDATE sys_menu
SET component = 'pm/task/my/index'
WHERE menu_id = 3915
  AND component = 'project/task/my/index';

-- 3916 工时登记 (pm:task:worklog)
UPDATE sys_menu
SET component = 'pm/worklog/index'
WHERE menu_id = 3916
  AND component = 'project/worklog/index';

-- 3917 任务操作记录 (pm:task:query)
UPDATE sys_menu
SET component = 'pm/task/log/index'
WHERE menu_id = 3917
  AND component = 'project/task/log/index';

-- 3923 预算执行分析 (pm:budget:list)
UPDATE sys_menu
SET component = 'pm/budget/analysis/index'
WHERE menu_id = 3923
  AND component = 'project/budget/analysis/index';

-- 3934 阶段关卡检查 (pm:project:query)
UPDATE sys_menu
SET component = 'pm/gate/index'
WHERE menu_id = 3934
  AND component = 'project/gate/index';

-- 3951 项目类型 (system:dict:list)
UPDATE sys_menu
SET component = 'pm/setting/type/index'
WHERE menu_id = 3951
  AND component = 'project/setting/type/index';

-- 3952 任务分类 (system:dict:list)
UPDATE sys_menu
SET component = 'pm/setting/task-category/index'
WHERE menu_id = 3952
  AND component = 'project/setting/task-category/index';

-- 3953 交付物分类 (system:dict:list)
UPDATE sys_menu
SET component = 'pm/setting/deliverable-category/index'
WHERE menu_id = 3953
  AND component = 'project/setting/deliverable-category/index';

-- 3954 项目编码规则 (system:number:list)
UPDATE sys_menu
SET component = 'pm/setting/serial/index'
WHERE menu_id = 3954
  AND component = 'project/setting/serial/index';

-- 3960 项目详情 (pm:project:query)
UPDATE sys_menu
SET component = 'pm/project/detail/index'
WHERE menu_id = 3960
  AND component = 'project/project/detail/index';

-- 3971 不合格品 (qms:ncr:list)
UPDATE sys_menu
SET component = 'qms/noncon/ncr/index'
WHERE menu_id = 3971
  AND component = 'qms/ncr/index';

-- 3974 检验项目 (qms:item:list)
UPDATE sys_menu
SET component = 'qms/masterdata/item/index'
WHERE menu_id = 3974
  AND component = 'qms/standard/item/index';

-- 3975 缺陷代码 (qms:defect:list)
UPDATE sys_menu
SET component = 'qms/masterdata/defect/index'
WHERE menu_id = 3975
  AND component = 'qms/standard/defect/index';

-- 3976 抽样方案 (qms:sampling:list)
UPDATE sys_menu
SET component = 'qms/sampling/index'
WHERE menu_id = 3976
  AND component = 'qms/standard/sampling/index';

-- 3977 检验方案 (qms:plan:list)
UPDATE sys_menu
SET component = 'qms/inspection/plan/index'
WHERE menu_id = 3977
  AND component = 'qms/standard/plan/index';

-- 3979 批次追溯 (qms:trace:list)
UPDATE sys_menu
SET component = 'qms/trace/index'
WHERE menu_id = 3979
  AND component = 'qms/analysis/trace/index';

-- 4155 模板管理 (print:template:list)
UPDATE sys_menu
SET component = 'print/job/template/index'
WHERE menu_id = 4155
  AND component = 'print/template/index';

-- 4157 打印机管理 (print:printer:list)
UPDATE sys_menu
SET component = 'print/agent/printer/index'
WHERE menu_id = 4157
  AND component = 'print/printer/index';

-- 4564 职级管理 (hrm:job-level:list)
UPDATE sys_menu
SET component = 'hrm/position/jobLevel/index'
WHERE menu_id = 4564
  AND component = 'hrm/jobLevel/index';

-- 4580 组织编制 (hrm:org-position:list)
UPDATE sys_menu
SET component = 'hrm/position/orgPosition/index'
WHERE menu_id = 4580
  AND component = 'hrm/orgPosition/index';

-- 4588 员工管理 (hrm:employee:list)
UPDATE sys_menu
SET component = 'hrm/person/employee/index'
WHERE menu_id = 4588
  AND component = 'hrm/employee/index';

-- 4596 用工关系 (hrm:employment:list)
UPDATE sys_menu
SET component = 'hrm/person/employment/index'
WHERE menu_id = 4596
  AND component = 'hrm/employment/index';

-- 4604 任职记录 (hrm:employee-assignment:list)
UPDATE sys_menu
SET component = 'hrm/person/assignment/index'
WHERE menu_id = 4604
  AND component = 'hrm/assignment/index';

-- 4606 人事异动 (hrm:employee-change:list)
UPDATE sys_menu
SET component = 'hrm/person/change/index'
WHERE menu_id = 4606
  AND component = 'hrm/change/index';

-- 4614 合同管理 (hrm:employee-contract:list)
UPDATE sys_menu
SET component = 'hrm/person/contract/index'
WHERE menu_id = 4614
  AND component = 'hrm/contract/index';

-- 4622 技能资格 (hrm:employee-skill:list)
UPDATE sys_menu
SET component = 'hrm/person/skill/index'
WHERE menu_id = 4622
  AND component = 'hrm/skill/index';

-- 4630 员工附件 (hrm:employee-attachment:list)
UPDATE sys_menu
SET component = 'hrm/person/attachment/index'
WHERE menu_id = 4630
  AND component = 'hrm/attachment/index';

-- 4638 班组分配 (hrm:employee-team-assignment:list)
UPDATE sys_menu
SET component = 'hrm/person/teamAssignment/index'
WHERE menu_id = 4638
  AND component = 'hrm/teamAssignment/index';

-- 4646 工号序列 (hrm:employee-no-sequence:list)
UPDATE sys_menu
SET component = 'hrm/person/noSequence/index'
WHERE menu_id = 4646
  AND component = 'hrm/noSequence/index';

-- 4650 扩展资料 (hrm:employee-extension:query)
UPDATE sys_menu
SET component = 'hrm/person/extension/index'
WHERE menu_id = 4650
  AND component = 'hrm/extension/index';
