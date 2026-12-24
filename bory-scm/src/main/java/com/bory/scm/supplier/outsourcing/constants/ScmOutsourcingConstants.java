package com.bory.scm.supplier.outsourcing.constants;

import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;

public final class ScmOutsourcingConstants
{
    private ScmOutsourcingConstants()
    {
    }

    public static final String NUMBER_RULE_ORDER = "SCM_OUTSOURCING_ORDER";
    public static final String NUMBER_RULE_PROGRESS = "SCM_OUTSOURCING_PROGRESS";
    public static final String NUMBER_RULE_MATERIAL_FEEDBACK = "SCM_OUTSOURCING_MATERIAL_FEEDBACK";

    public static final Set<String> OUTSOURCING_TYPES = Set.of("PROCESSING", "ASSEMBLY",
            "SURFACE_TREATMENT", "HEAT_TREATMENT", "OTHER");
    public static final Set<String> COLLABORATION_STATUSES = Set.of("WAITING_CONFIRMATION",
            "CONFIRMED", "IN_PROGRESS", "PARTIALLY_COMPLETED", "COMPLETED", "EXCEPTION",
            "CLOSED", "CANCELLED");
    public static final Set<String> PROGRESS_STAGES = Set.of("NOT_STARTED",
            "MATERIAL_PREPARATION", "PROCESSING", "QUALITY_CHECK", "COMPLETED", "SHIPPING",
            "RECEIVED");
    public static final Set<String> PROGRESS_REVIEW_STATUSES = Set.of("SUBMITTED", "ACCEPTED",
            "REJECTED");
    public static final Set<String> MATERIAL_FEEDBACK_TYPES = Set.of("MATERIAL_ISSUE",
            "MATERIAL_RECEIPT", "MATERIAL_RETURN", "FINISHED_RECEIPT", "MATERIAL_ADJUSTMENT");
    public static final Set<String> TASK_RELATION_TYPES = Set.of("PRIMARY", "SPLIT", "SUPPLEMENT");
    public static final Set<String> SUBMITTER_TYPES = Set.of("INTERNAL", "SUPPLIER", "SYSTEM");

    public static String requireOneOf(String value, Set<String> allowed, String label)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value), allowed,
                label);
    }

    public static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }
}
