package com.bory.scm.supplier.risk.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.risk.domain.ScmSupplierBusinessRestriction;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskAssessment;
import com.bory.scm.supplier.risk.domain.ScmSupplierSuspension;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.PurchasePermissionRequest;
import com.bory.scm.supplier.risk.mapper.ScmSupplierBusinessRestrictionMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskAssessmentMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierSuspensionMapper;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.PurchasePermissionVO;

class ScmSupplierPurchasePermissionServiceImplTest
{
    private ScmSupplierMapper supplierMapper;
    private ScmSupplierSuspensionMapper suspensionMapper;
    private ScmSupplierBusinessRestrictionMapper restrictionMapper;
    private ScmSupplierRiskAssessmentMapper assessmentMapper;
    private ScmSupplierPurchasePermissionServiceImpl service;

    @BeforeEach
    void setUp()
    {
        supplierMapper = mock(ScmSupplierMapper.class);
        suspensionMapper = mock(ScmSupplierSuspensionMapper.class);
        restrictionMapper = mock(ScmSupplierBusinessRestrictionMapper.class);
        assessmentMapper = mock(ScmSupplierRiskAssessmentMapper.class);
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(10L);
        supplier.setAdmissionStatus("APPROVED");
        supplier.setCooperationStatus("ACTIVE");
        supplier.setDeleted(0);
        when(supplierMapper.selectById(10L)).thenReturn(supplier);
        when(suspensionMapper.selectActiveBySupplierId(10L)).thenReturn(List.of());
        when(restrictionMapper.selectActiveBySupplierId(10L)).thenReturn(List.of());
        ScmSupplierRiskAssessment assessment = new ScmSupplierRiskAssessment();
        assessment.setId(800L);
        assessment.setRuleVersionNo(3);
        when(assessmentMapper.selectLatestBySupplier(10L)).thenReturn(assessment);
        service = new ScmSupplierPurchasePermissionServiceImpl(supplierMapper, suspensionMapper,
                restrictionMapper, assessmentMapper);
    }

    private static PurchasePermissionRequest request(String action)
    {
        return new PurchasePermissionRequest(10L, 100L, action, 200L, 30L, 40L, 50L);
    }

    @Test
    void permissionReturnsAllActiveBlockingReasonsAndStringIds()
    {
        ScmSupplierSuspension overall = suspension(1L, "SUSP-1", "SUPPLIER", 10L);
        ScmSupplierSuspension material = suspension(2L, "SUSP-2", "MATERIAL", 100L);
        when(suspensionMapper.selectActiveBySupplierId(10L)).thenReturn(List.of(overall, material));
        ScmSupplierBusinessRestriction supplierWide = restriction(1L, "REST-1", "SUPPLIER", null,
                "BLOCK_NEW_PURCHASE", LocalDateTime.now().minusHours(1), null);
        ScmSupplierBusinessRestriction materialRestriction = restriction(2L, "REST-2", "MATERIAL", 100L,
                "BLOCK_NEW_PURCHASE", LocalDateTime.now().minusHours(1), LocalDateTime.now().plusDays(1));
        ScmSupplierBusinessRestriction otherMaterial = restriction(3L, "REST-3", "MATERIAL", 200L,
                "BLOCK_NEW_PURCHASE", LocalDateTime.now().minusHours(1), null);
        ScmSupplierBusinessRestriction expired = restriction(4L, "REST-4", "SUPPLIER", null,
                "BLOCK_NEW_PURCHASE", LocalDateTime.now().minusDays(2), LocalDateTime.now().minusHours(1));
        ScmSupplierBusinessRestriction otherAction = restriction(5L, "REST-5", "SUPPLIER", null,
                "BLOCK_ORDER_APPROVAL", LocalDateTime.now().minusHours(1), null);
        when(restrictionMapper.selectActiveBySupplierId(10L)).thenReturn(List.of(supplierWide,
                materialRestriction, otherMaterial, expired, otherAction));

        PurchasePermissionVO result = service.checkPurchasePermission(request("BLOCK_NEW_PURCHASE"));

        assertFalse(result.allowed());
        assertEquals("BLOCKED", result.decision());
        assertEquals("10", result.supplierId());
        assertEquals("100", result.materialId());
        assertEquals("200", result.qualificationId());
        assertEquals("3", result.ruleVersion());
        assertNotNull(result.checkedAt());
        assertTrue(result.reasonCodes().containsAll(List.of(
                "SUSPENSION:SUSP-1", "SUSPENSION:SUSP-2", "RESTRICTION:REST-1", "RESTRICTION:REST-2")));
        assertEquals(4, result.reasonCodes().size());
    }

    @Test
    void reviewRequiredAndWarningOnlyProduceDistinctDecisions()
    {
        ScmSupplierBusinessRestriction review = restriction(6L, "REST-6", "SUPPLIER", null,
                "REVIEW_REQUIRED", LocalDateTime.now().minusHours(1), null);
        when(restrictionMapper.selectActiveBySupplierId(10L)).thenReturn(List.of(review));
        PurchasePermissionVO reviewResult = service.checkPurchasePermission(request("REVIEW_REQUIRED"));
        assertFalse(reviewResult.allowed());
        assertEquals("REVIEW_REQUIRED", reviewResult.decision());
        assertEquals(List.of("RESTRICTION:REST-6"), reviewResult.reasonCodes());

        ScmSupplierBusinessRestriction warning = restriction(7L, "REST-7", "SUPPLIER", null,
                "WARNING_ONLY", LocalDateTime.now().minusHours(1), null);
        when(restrictionMapper.selectActiveBySupplierId(10L)).thenReturn(List.of(warning));
        PurchasePermissionVO warningResult = service.checkPurchasePermission(request("WARNING_ONLY"));
        assertTrue(warningResult.allowed());
        assertEquals("ALLOWED_WITH_WARNING", warningResult.decision());
        assertEquals(List.of("RESTRICTION:REST-7"), warningResult.reasonCodes());
    }

    @Test
    void noRestrictionsStillChecksSupplierAdmission()
    {
        PurchasePermissionVO allowed = service.checkPurchasePermission(request("BLOCK_NEW_PURCHASE"));
        assertTrue(allowed.allowed());
        assertEquals("ALLOWED", allowed.decision());
        assertTrue(allowed.reasonCodes().isEmpty());

        ScmSupplier unapproved = new ScmSupplier();
        unapproved.setId(10L);
        unapproved.setAdmissionStatus("DRAFT");
        unapproved.setCooperationStatus("NOT_STARTED");
        unapproved.setDeleted(0);
        when(supplierMapper.selectById(10L)).thenReturn(unapproved);
        PurchasePermissionVO rejected = service.checkPurchasePermission(request("BLOCK_NEW_PURCHASE"));
        assertFalse(rejected.allowed());
        assertEquals("BLOCKED", rejected.decision());
        assertEquals(List.of("SUPPLIER_ADMISSION_NOT_APPROVED"), rejected.reasonCodes());
    }

    private static ScmSupplierSuspension suspension(Long id, String code, String scope, Long targetId)
    {
        ScmSupplierSuspension suspension = new ScmSupplierSuspension();
        suspension.setId(id);
        suspension.setSuspensionCode(code);
        suspension.setSupplierId(10L);
        suspension.setSuspensionScope(scope);
        suspension.setTargetType(scope);
        suspension.setTargetId(targetId);
        suspension.setSuspensionStatus("ACTIVE");
        suspension.setSuspensionReasonType("RISK");
        suspension.setSuspensionReason("测试");
        suspension.setCreatedBy(1L);
        suspension.setCreatedAt(LocalDateTime.now());
        return suspension;
    }

    private static ScmSupplierBusinessRestriction restriction(Long id, String code, String targetType,
            Long targetId, String actionCode, LocalDateTime effectiveAt, LocalDateTime expireAt)
    {
        ScmSupplierBusinessRestriction restriction = new ScmSupplierBusinessRestriction();
        restriction.setId(id);
        restriction.setRestrictionCode(code);
        restriction.setSupplierId(10L);
        restriction.setRestrictionType("RISK");
        restriction.setTargetType(targetType);
        restriction.setTargetId(targetId);
        if ("MATERIAL".equals(targetType))
        {
            restriction.setMaterialId(targetId);
        }
        restriction.setActionCode(actionCode);
        restriction.setSourceType("MANUAL");
        restriction.setRestrictionStatus("ACTIVE");
        restriction.setEffectiveAt(effectiveAt);
        restriction.setExpireAt(expireAt);
        restriction.setCreatedAt(LocalDateTime.now().minusDays(1));
        return restriction;
    }
}
