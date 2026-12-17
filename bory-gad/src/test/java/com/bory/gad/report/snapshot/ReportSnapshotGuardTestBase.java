package com.bory.gad.report.snapshot;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * 批次9C 快照域单测基类：注册 TableInfo 并提供操作人静态 Mock。
 */
abstract class ReportSnapshotGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    static void initSnapshotTables() {
        ReportSnapshotTestSupport.initTableInfo();
    }
}
