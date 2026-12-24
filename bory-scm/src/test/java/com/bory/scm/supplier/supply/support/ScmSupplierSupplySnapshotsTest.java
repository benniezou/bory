package com.bory.scm.supplier.supply.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport.Snapshot;
import com.bory.scm.supplier.supply.support.ScmSupplierSupplySnapshots.ShippingSiteSnapshot;
import com.bory.scm.supplier.supply.support.ScmSupplierSupplySnapshots.SupplySnapshot;

class ScmSupplierSupplySnapshotsTest
{
    @Test
    void buildNormalizesAndProducesStableDigest()
    {
        SupplySnapshot snapshot = new SupplySnapshot("SCM-SQ-202612-000001", 10L, 20L, 100L,
                30L, 40L, 2, 50L, "SPECIFIED", List.of(201L, 202L),
                List.of(new ShippingSiteSnapshot(60L, 1)), "2027-12-31 23:59:59");

        Snapshot built = ScmSupplierSupplySnapshots.build(snapshot);
        Snapshot again = ScmSupplierSupplySnapshots.build(snapshot);

        assertNotNull(built.digest());
        assertEquals(64, built.digest().length());
        assertEquals(built.digest(), again.digest());
        SupplySnapshot parsed = ScmSupplierSupplySnapshots.parse(built.json());
        assertEquals("SCM-SQ-202612-000001", parsed.qualificationCode());
        assertEquals("SPECIFIED", parsed.receiveScopeType());
        assertEquals(List.of(201L, 202L), parsed.receiveLocationIds());
        assertEquals(1, parsed.shippingSites().size());
        assertEquals(60L, parsed.shippingSites().get(0).supplierSiteId());
        assertEquals("2027-12-31 23:59:59", parsed.expireAt());
        assertTrue(ScmSupplierSupplySnapshots.parseReceiveLocationIds(built.json()).contains(202L));
        assertEquals(1, ScmSupplierSupplySnapshots.parseShippingSites(built.json()).size());
    }

    @Test
    void buildRejectsEmptySnapshotAndParseRejectsInvalidJson()
    {
        ServiceException empty = assertThrows(ServiceException.class,
                () -> ScmSupplierSupplySnapshots.build(null));
        assertEquals("供货资格版本快照不能为空", empty.getMessage());

        ServiceException bad = assertThrows(ServiceException.class,
                () -> ScmSupplierSupplySnapshots.parse("{not-json"));
        assertTrue(bad.getMessage().startsWith("供货资格版本快照格式不合法："));
    }
}
