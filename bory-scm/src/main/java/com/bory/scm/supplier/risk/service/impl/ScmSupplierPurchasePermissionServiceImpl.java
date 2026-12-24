package com.bory.scm.supplier.risk.service.impl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.risk.constants.ScmSupplierRiskConstants;
import com.bory.scm.supplier.risk.domain.ScmSupplierBusinessRestriction;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskAssessment;
import com.bory.scm.supplier.risk.domain.ScmSupplierSuspension;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.PurchasePermissionRequest;
import com.bory.scm.supplier.risk.mapper.ScmSupplierBusinessRestrictionMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskAssessmentMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierSuspensionMapper;
import com.bory.scm.supplier.risk.service.IScmSupplierPurchasePermissionService;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.PurchasePermissionVO;

@Service
public class ScmSupplierPurchasePermissionServiceImpl implements IScmSupplierPurchasePermissionService
{
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern(
            "yyyy-MM-dd HH:mm:ss");

    private final ScmSupplierMapper supplierMapper;
    private final ScmSupplierSuspensionMapper suspensionMapper;
    private final ScmSupplierBusinessRestrictionMapper restrictionMapper;
    private final ScmSupplierRiskAssessmentMapper assessmentMapper;

    public ScmSupplierPurchasePermissionServiceImpl(ScmSupplierMapper supplierMapper,
            ScmSupplierSuspensionMapper suspensionMapper,
            ScmSupplierBusinessRestrictionMapper restrictionMapper,
            ScmSupplierRiskAssessmentMapper assessmentMapper)
    {
        this.supplierMapper = supplierMapper;
        this.suspensionMapper = suspensionMapper;
        this.restrictionMapper = restrictionMapper;
        this.assessmentMapper = assessmentMapper;
    }

    @Override
    public PurchasePermissionVO checkPurchasePermission(PurchasePermissionRequest request)
    {
        if (request == null)
        {
            throw new ServiceException("采购权限校验请求不能为空");
        }
        if (request.supplierId() == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        String actionCode = ScmSupplierRiskConstants.requireActionCode(request.actionCode());
        LocalDateTime now = LocalDateTime.now();
        List<String> reasons = new ArrayList<>();
        boolean supplierBlocked = false;
        boolean suspensionBlocked = false;
        boolean restrictionBlocked = false;
        boolean reviewRequired = false;
        boolean warningOnly = false;

        ScmSupplier supplier = supplierMapper.selectById(request.supplierId());
        if (supplier == null || (supplier.getDeleted() != null && supplier.getDeleted() != 0))
        {
            reasons.add("SUPPLIER_NOT_FOUND");
            supplierBlocked = true;
        }
        else
        {
            if (!"APPROVED".equals(ScmSupplierConstants.upperOrNull(supplier.getAdmissionStatus())))
            {
                reasons.add("SUPPLIER_ADMISSION_NOT_APPROVED");
                supplierBlocked = true;
            }
            if ("TERMINATED".equals(ScmSupplierConstants.upperOrNull(supplier.getCooperationStatus())))
            {
                reasons.add("SUPPLIER_COOPERATION_TERMINATED");
                supplierBlocked = true;
            }
        }

        List<ScmSupplierSuspension> suspensions = suspensionMapper
                .selectActiveBySupplierId(request.supplierId());
        if (suspensions != null)
        {
            for (ScmSupplierSuspension suspension : suspensions)
            {
                if (suspension == null)
                {
                    continue;
                }
                if (!ScmSupplierRiskConstants.SUSPENSION_STATUS_ACTIVE.equals(
                        ScmSupplierConstants.upperOrNull(suspension.getSuspensionStatus())))
                {
                    continue;
                }
                if (matchesSuspension(suspension, request))
                {
                    reasons.add("SUSPENSION:" + suspension.getSuspensionCode());
                    suspensionBlocked = true;
                }
            }
        }

        List<ScmSupplierBusinessRestriction> restrictions = restrictionMapper
                .selectActiveBySupplierId(request.supplierId());
        if (restrictions != null)
        {
            for (ScmSupplierBusinessRestriction restriction : restrictions)
            {
                if (restriction == null)
                {
                    continue;
                }
                if (!isEffective(restriction, now))
                {
                    continue;
                }
                String restrictionAction = ScmSupplierConstants.upperOrNull(restriction.getActionCode());
                if (!actionCode.equals(restrictionAction))
                {
                    continue;
                }
                if (!matchesRestriction(restriction, request))
                {
                    continue;
                }
                reasons.add("RESTRICTION:" + restriction.getRestrictionCode());
                if (ScmSupplierRiskConstants.BLOCKING_ACTION_CODES.contains(restrictionAction))
                {
                    restrictionBlocked = true;
                }
                else if ("REVIEW_REQUIRED".equals(restrictionAction))
                {
                    reviewRequired = true;
                }
                else if ("WARNING_ONLY".equals(restrictionAction))
                {
                    warningOnly = true;
                }
            }
        }

        boolean allowed;
        String decision;
        if (supplierBlocked || suspensionBlocked || restrictionBlocked)
        {
            allowed = false;
            decision = "BLOCKED";
        }
        else if (reviewRequired)
        {
            allowed = false;
            decision = "REVIEW_REQUIRED";
        }
        else if (warningOnly)
        {
            allowed = true;
            decision = "ALLOWED_WITH_WARNING";
        }
        else
        {
            allowed = true;
            decision = "ALLOWED";
        }

        String ruleVersion = null;
        ScmSupplierRiskAssessment latestAssessment = assessmentMapper
                .selectLatestBySupplier(request.supplierId());
        if (latestAssessment != null && latestAssessment.getRuleVersionNo() != null)
        {
            ruleVersion = String.valueOf(latestAssessment.getRuleVersionNo());
        }
        return new PurchasePermissionVO(allowed, decision, String.valueOf(request.supplierId()),
                toIdString(request.materialId()), toIdString(request.supplyQualificationId()),
                reasons, TIME_FORMATTER.format(now), ruleVersion);
    }

    private static boolean isEffective(ScmSupplierBusinessRestriction restriction, LocalDateTime now)
    {
        if (!ScmSupplierRiskConstants.RESTRICTION_STATUS_ACTIVE.equals(
                ScmSupplierConstants.upperOrNull(restriction.getRestrictionStatus())))
        {
            return false;
        }
        if (restriction.getEffectiveAt() != null && restriction.getEffectiveAt().isAfter(now))
        {
            return false;
        }
        return restriction.getExpireAt() == null || restriction.getExpireAt().isAfter(now);
    }

    private static boolean matchesSuspension(ScmSupplierSuspension suspension,
            PurchasePermissionRequest request)
    {
        String scope = ScmSupplierConstants.upperOrNull(suspension.getSuspensionScope());
        if (scope == null)
        {
            scope = ScmSupplierConstants.upperOrNull(suspension.getTargetType());
        }
        if (scope == null)
        {
            return false;
        }
        return switch (scope)
        {
            case "SUPPLIER" -> true;
            case "MATERIAL" -> eqId(suspension.getTargetId(), request.materialId());
            case "SOURCE" -> eqId(suspension.getTargetId(), request.sourceId());
            case "SOURCE_SITE" -> eqId(suspension.getTargetId(), request.sourceSiteId());
            case "SUPPLY_QUALIFICATION" -> eqId(suspension.getTargetId(),
                    request.supplyQualificationId());
            default -> false;
        };
    }

    private static boolean matchesRestriction(ScmSupplierBusinessRestriction restriction,
            PurchasePermissionRequest request)
    {
        String targetType = ScmSupplierConstants.upperOrNull(restriction.getTargetType());
        if (targetType == null)
        {
            return true;
        }
        return switch (targetType)
        {
            case "SUPPLIER", "BUSINESS_TYPE" -> true;
            case "MATERIAL" -> eqId(restriction.getMaterialId(), request.materialId())
                    || eqId(restriction.getTargetId(), request.materialId());
            case "SUPPLIER_MATERIAL" -> eqId(restriction.getMaterialId(), request.materialId())
                    || eqId(restriction.getTargetId(), request.materialId());
            case "SOURCE" -> eqId(restriction.getSourceId(), request.sourceId())
                    || eqId(restriction.getTargetId(), request.sourceId());
            case "SOURCE_SITE" -> eqId(restriction.getSourceSiteId(), request.sourceSiteId())
                    || eqId(restriction.getTargetId(), request.sourceSiteId());
            case "RECEIVE_LOCATION" -> eqId(restriction.getReceiveLocationId(),
                    request.receiveLocationId())
                    || eqId(restriction.getTargetId(), request.receiveLocationId());
            case "SUPPLY_QUALIFICATION" -> eqId(restriction.getTargetId(),
                    request.supplyQualificationId());
            default -> false;
        };
    }

    private static boolean eqId(Long left, Long right)
    {
        return left != null && right != null && Objects.equals(left, right);
    }

    private static String toIdString(Long value)
    {
        return value == null ? null : String.valueOf(value);
    }
}
