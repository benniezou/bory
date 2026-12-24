/**
 * HRM 独立冒烟工程（T1—T7）。
 *
 * <p>标注（按 BE-03.2.1.3 修订基线冻结）：本工程是<b>新建</b>的独立冒烟工程，
 * 依据完整 BORY 仓库现状（Boot 4.1.2 + MyBatis-Plus 3.5.18 + jsqlparser，根 POM 统一管理）
 * 与修订基线重建，<b>不是</b>对损坏切片（deploy/HRM-BE0151，150/150 文件 NUL 损坏）的
 * 逐文件修复或原样恢复。</p>
 *
 * <p>边界：独立测试应用（仅扫描本包），不加载真实 BORY 上下文；T1—T7 通过不代表
 * T0（真实 bory-admin 集成）通过，T0 另行执行。</p>
 *
 * <p>启用方式：-Dhrm.smoke=true（未设置时全部用例按 assumption 跳过，常规构建保持绿色）。
 * 执行器：scripts/quality-gates/hrm-smoke.sh（退出码 0=通过，1=测试失败，2=环境缺失）。</p>
 */
package com.bory.hrm.smoke;
