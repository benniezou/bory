package com.bory.scm.supplier.performance.constants;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;

public final class ScmSupplierPerformanceConstants
{
    private ScmSupplierPerformanceConstants()
    {
    }

    public static final String RULE_DRAFT = "DRAFT";
    public static final String RULE_ACTIVE = "ACTIVE";
    public static final String RULE_SUPERSEDED = "SUPERSEDED";
    public static final String RULE_DISABLED = "DISABLED";
    public static final Set<String> RULE_STATUSES = Set.of(RULE_DRAFT, RULE_ACTIVE, RULE_SUPERSEDED,
            RULE_DISABLED);

    public static final String ASSESSMENT_COMPLETED = "COMPLETED";
    public static final String ASSESSMENT_REVIEW_REQUIRED = "REVIEW_REQUIRED";
    public static final String ASSESSMENT_APPROVED = "APPROVED";
    public static final String ASSESSMENT_VOIDED = "VOIDED";
    public static final Set<String> ASSESSMENT_STATUSES = Set.of(ASSESSMENT_COMPLETED,
            ASSESSMENT_REVIEW_REQUIRED, ASSESSMENT_APPROVED, ASSESSMENT_VOIDED);
    public static final Set<String> CONFIRMABLE_ASSESSMENT_STATUSES = Set.of(ASSESSMENT_COMPLETED,
            ASSESSMENT_REVIEW_REQUIRED);

    public static final Set<String> ASSESSMENT_SCOPES = Set.of("SUPPLIER", "SUPPLIER_MATERIAL", "SOURCE",
            "SOURCE_SITE");
    public static final Set<String> ASSESSMENT_CYCLES = Set.of("MONTHLY", "QUARTERLY", "ANNUAL",
            "CUSTOM");

    public static final String DIMENSION_QUALITY = "QUALITY";
    public static final String DIMENSION_DELIVERY = "DELIVERY";
    public static final String DIMENSION_COST = "COST";
    public static final String DIMENSION_SERVICE = "SERVICE";
    public static final String DIMENSION_COOPERATION = "COOPERATION";
    public static final Set<String> DIMENSIONS = Set.of(DIMENSION_QUALITY, DIMENSION_DELIVERY,
            DIMENSION_COST, DIMENSION_SERVICE, DIMENSION_COOPERATION);

    public static final Set<String> SCORING_METHODS = Set.of("SCORE", "RATIO", "BOOLEAN", "THRESHOLD");
    public static final Set<String> DATA_SOURCES = Set.of("QMS", "PUR", "WMS", "FMS", "MES", "SCM", "ERP",
            "OTHER");
    public static final Set<String> MISSING_STRATEGIES = Set.of("EXCLUDE", "REVIEW_REQUIRED");

    public static final String DATA_VALID = "VALID";
    public static final String DATA_MANUAL = "MANUAL";
    public static final String DATA_NO_DATA = "NO_DATA";
    public static final String DATA_EXCLUDED = "EXCLUDED";
    public static final String DATA_INVALID = "INVALID";
    public static final Set<String> DATA_STATUSES = Set.of(DATA_VALID, DATA_MANUAL, DATA_NO_DATA,
            DATA_EXCLUDED, DATA_INVALID);

    public static final Set<String> ADJUSTMENT_TYPES = Set.of("METRIC_ADJUSTMENT", "TOTAL_ADJUSTMENT",
            "GRADE_ADJUSTMENT");
    public static final String ADJUSTMENT_PENDING = "PENDING";
    public static final String ADJUSTMENT_APPROVED = "APPROVED";
    public static final String ADJUSTMENT_REJECTED = "REJECTED";
    public static final Set<String> ADJUSTMENT_REVIEW_DECISIONS = Set.of(ADJUSTMENT_APPROVED,
            ADJUSTMENT_REJECTED);

    public static final String NUMBER_RULE_ASSESSMENT = "SCM_SUPPLIER_PERFORMANCE_ASSESSMENT";
    public static final String NUMBER_RULE_ADJUSTMENT = "SCM_SUPPLIER_PERFORMANCE_ADJUSTMENT";

    public static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }

    public static String requireOneOf(String value, Set<String> allowed, String label)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value), allowed, label);
    }

    public static String gradeFromScore(BigDecimal score)
    {
        if (score == null)
        {
            return null;
        }
        if (score.compareTo(new BigDecimal("90")) >= 0)
        {
            return "A";
        }
        if (score.compareTo(new BigDecimal("80")) >= 0)
        {
            return "B";
        }
        if (score.compareTo(new BigDecimal("70")) >= 0)
        {
            return "C";
        }
        if (score.compareTo(new BigDecimal("60")) >= 0)
        {
            return "D";
        }
        return "E";
    }

    public static BigDecimal scale4(BigDecimal value)
    {
        return value == null ? null : value.setScale(4, RoundingMode.HALF_UP);
    }
}
