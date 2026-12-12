package com.bory.system.constant;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * BORY-12-0046 已接入清单快照测试：固化 sys_delete_log 当前已接入的
 * 模块/业务类型组合，新增接入必须同步登记 SysDeleteLogRegisteredDomains。
 */
class SysDeleteLogRegisteredDomainsTest
{

    @Test
    void registeredSnapshotMatchesWiredDomains()
    {
        Set<String> expected = Set.of(
                "ERP/SUPPLIER",
                "ERP/PURCHASE_ORDER",
                "ERP/PURCHASE_REQUISITION",
                "MD/MATERIAL",
                "MD/BOM",
                "MES/MRP_PLAN",
                "MES/PRODUCTION_ORDER",
                "PMC/DEMAND",
                "PMC/CHANGE_ORDER",
                "FMS/VOUCHER");
        assertEquals(expected, SysDeleteLogRegisteredDomains.REGISTERED);
        assertEquals(10, SysDeleteLogRegisteredDomains.REGISTERED.size());
    }

    @Test
    void entriesFollowModuleSlashBizTypeFormat()
    {
        for (String entry : SysDeleteLogRegisteredDomains.REGISTERED)
        {
            List<String> parts = List.of(entry.split("/"));
            assertEquals(2, parts.size(), "条目应为 模块/业务类型 格式：" + entry);
            assertFalse(parts.get(0).isEmpty());
            assertFalse(parts.get(1).isEmpty());
            assertTrue(SysDeleteLogRegisteredDomains.isRegistered(parts.get(0), parts.get(1)));
        }
    }

    @Test
    void isRegisteredRejectsUnknownAndNull()
    {
        assertFalse(SysDeleteLogRegisteredDomains.isRegistered("QMS", "INSPECTION"));
        assertFalse(SysDeleteLogRegisteredDomains.isRegistered(null, "SUPPLIER"));
        assertFalse(SysDeleteLogRegisteredDomains.isRegistered("ERP", null));
    }

    @Test
    void registryIsUnmodifiable()
    {
        assertThrows(UnsupportedOperationException.class,
                () -> SysDeleteLogRegisteredDomains.REGISTERED.add("X/Y"));
    }
}
