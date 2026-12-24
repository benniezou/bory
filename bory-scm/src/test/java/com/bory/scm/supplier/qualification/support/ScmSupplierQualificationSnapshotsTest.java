package com.bory.scm.supplier.qualification.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport.Snapshot;
import com.bory.scm.supplier.qualification.support.ScmSupplierQualificationSnapshots.QualificationSnapshot;
import com.bory.scm.supplier.qualification.support.ScmSupplierQualificationSnapshots.ScopeSnapshot;

class ScmSupplierQualificationSnapshotsTest
{
    @Test
    void buildAndParseRoundTripsQualificationScopes()
    {
        QualificationSnapshot snapshot = new QualificationSnapshot("SCM-QL-202612-000001", "SUPPLIER",
                10L, 1L, "营业执照", "CERT-1", "市场监管局", "2025-01-01", "2026-01-01", "2027-01-01",
                500L, List.of(new ScopeSnapshot("MATERIAL_CATEGORY", 77L, null, null, null),
                        new ScopeSnapshot("SUPPLY_SCOPE", null, null, "WHOLESALE", null)));

        Snapshot built = ScmSupplierQualificationSnapshots.build(snapshot);

        assertNotNull(built.json());
        assertEquals(64, built.digest().length());
        assertTrue(built.json().contains("\"qualificationCode\":\"SCM-QL-202612-000001\""));
        assertTrue(built.json().contains("\"scopeType\":\"SUPPLY_SCOPE\""));
        assertTrue(built.json().contains("\"businessScopeCode\":\"WHOLESALE\""));

        QualificationSnapshot parsed = ScmSupplierQualificationSnapshots.parse(built.json());
        assertEquals(snapshot, parsed);
        assertEquals(snapshot.scopes(), ScmSupplierQualificationSnapshots.parseScopes(built.json()));

        Snapshot again = ScmSupplierQualificationSnapshots.build(parsed);
        assertEquals(built.json(), again.json());
        assertEquals(built.digest(), again.digest());
        assertNotEquals("0".repeat(64), built.digest());
    }

    @Test
    void buildHandlesNullScopesAsEmptyList()
    {
        QualificationSnapshot snapshot = new QualificationSnapshot("SCM-QL-1", "SUPPLIER", 10L, 1L,
                "营业执照", null, null, null, null, null, 500L, null);
        Snapshot built = ScmSupplierQualificationSnapshots.build(snapshot);
        assertTrue(built.json().contains("\"scopes\":[]"));
        assertEquals(List.of(), ScmSupplierQualificationSnapshots.parseScopes(built.json()));
    }

    @Test
    void parseRejectsBlankAndMalformedJson()
    {
        assertEquals("资质版本快照不能为空",
                assertThrows(ServiceException.class, () -> ScmSupplierQualificationSnapshots.parse(" ")).getMessage());
        assertEquals("资质版本快照不能为空",
                assertThrows(ServiceException.class, () -> ScmSupplierQualificationSnapshots.parseScopes(null))
                        .getMessage());
        assertThrows(ServiceException.class, () -> ScmSupplierQualificationSnapshots.parse("{bad"));
        assertThrows(ServiceException.class, () -> ScmSupplierQualificationSnapshots.parseScopes("{bad"));
    }
}
