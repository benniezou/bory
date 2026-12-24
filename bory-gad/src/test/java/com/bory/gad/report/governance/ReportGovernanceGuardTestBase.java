package com.bory.gad.report.governance;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * 批次9C 治理域单测基类：注册 TableInfo 并提供操作人静态 Mock。
 */
abstract class ReportGovernanceGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    static void initGovernanceTables() {
        ReportGovernanceTestSupport.initTableInfo();
    }
}
