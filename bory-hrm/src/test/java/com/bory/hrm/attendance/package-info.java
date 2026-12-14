/**
 * HRM 独立冒烟工程（T1—T7，BE-03.2.1.3.1）。
 *
 * <p>标注（按修订基线冻结）：本工程是<b>新建</b>的独立冒烟工程，依据完整 BORY 仓库现状
 * （Spring Boot 4.1.2 + MyBatis-Plus 3.5.18，根 POM 统一管理坐标）与恢复包
 * （HRM-BE0151 V2）已评审的冒烟设计落位，<b>不是</b>对损坏切片的逐文件修复或原样恢复。</p>
 *
 * <p>边界：只装配"数据源 + MyBatis-Plus + Mapper 扫描 + 分页插件"，不加载真实 BORY 上下文。
 * <b>T1—T7 通过，不代表 T0（真实 bory-admin 上下文集成）通过</b>；T0 另行执行。</p>
 *
 * <p>与恢复包的两处有意偏离：
 * ① 全部测试类加 @EnabledIfSystemProperty(named = "hrm.smoke", matches = "true")，
 *   常规 mvn test/verify 保持绿色跳过，只有执行器（scripts/quality-gates/hrm-smoke.sh）
 *   传入 -Dhrm.smoke=true 时才真实连接冒烟库；
 * ② 数据源凭据全部来自环境变量（HRM_SMOKE_DB_URL / HRM_SMOKE_DB_USER /
 *   HRM_SMOKE_DB_PASSWORD），yml 中不落任何口令。</p>
 */
package com.bory.hrm.attendance;
