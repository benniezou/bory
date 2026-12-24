package com.bory.scm.supplier.risk.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.bory.scm.supplier.risk.support.ScmSupplierRiskSnapshots.AssessmentSnapshot;
import com.bory.scm.supplier.risk.support.ScmSupplierRiskSnapshots.AssessmentSnapshotItem;
import com.bory.scm.supplier.risk.support.ScmSupplierRiskSnapshots.HardTriggerSnapshot;
import com.bory.scm.supplier.risk.support.ScmSupplierRiskSnapshots.RuleThresholdSnapshot;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport.Snapshot;

class ScmSupplierRiskSnapshotsTest
{
    @Test
    void assessmentSnapshotRoundTripsAndBuildsDigest()
    {
        AssessmentSnapshot snapshot = new AssessmentSnapshot("SUPPLIER", 10L, 10L,
                "SUPPLIER_RISK_DEFAULT", 1, "MANUAL",
                new RuleThresholdSnapshot(new BigDecimal("24"), new BigDecimal("49"),
                        new BigDecimal("74"), new BigDecimal("75")),
                new BigDecimal("35.0000"), "CRITICAL", true, 1,
                new BigDecimal("100.00"), List.of(),
                List.of(new HardTriggerSnapshot(5L, "FRAUD_TRIGGER", "欺诈触发", "CRITICAL",
                        "BLOCK_NEW_PURCHASE", true)),
                List.of(new AssessmentSnapshotItem("COMPLIANCE", "COMPLIANCE_SCORE", "合规评分",
                        new BigDecimal("35"), new BigDecimal("100"), new BigDecimal("35"),
                        new BigDecimal("1.000000"), new BigDecimal("35.0000"), "VALID", "SCM",
                        null, null, "SCORE", null)),
                "说明");
        Snapshot built = ScmSupplierRiskSnapshots.buildAssessment(snapshot);
        assertEquals(64, built.digest().length());
        AssessmentSnapshot parsed = ScmSupplierRiskSnapshots.parseAssessment(built.json());
        assertEquals("SUPPLIER", parsed.targetType());
        assertEquals("CRITICAL", parsed.riskLevel());
        assertEquals(new BigDecimal("35.0000"), parsed.assessmentScore());
        assertTrue(parsed.hardTrigger());
        assertEquals(1, parsed.hardTriggers().size());
        assertEquals("FRAUD_TRIGGER", parsed.hardTriggers().get(0).triggerCode());
        assertEquals(1, parsed.items().size());
        assertTrue(built.json().contains("FRAUD_TRIGGER"));
    }
}
