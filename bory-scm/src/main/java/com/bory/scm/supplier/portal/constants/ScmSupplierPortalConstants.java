package com.bory.scm.supplier.portal.constants;

import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;

public final class ScmSupplierPortalConstants
{
    private ScmSupplierPortalConstants()
    {
    }

    public static final String DEFAULT_PORTAL_SYSTEM = "SUPPLIER_PORTAL";

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_DISABLED = "DISABLED";
    public static final Set<String> IDENTITY_STATUSES = Set.of(STATUS_ACTIVE, STATUS_DISABLED);

    public static final String REQUEST_PROCESSING = "PROCESSING";
    public static final String REQUEST_SUCCEEDED = "SUCCEEDED";
    public static final String REQUEST_FAILED = "FAILED";
    public static final Set<String> REQUEST_STATUSES = Set.of(REQUEST_PROCESSING,
            REQUEST_SUCCEEDED, REQUEST_FAILED);
    public static final Set<String> REQUEST_TERMINAL_STATUSES = Set.of(REQUEST_SUCCEEDED,
            REQUEST_FAILED);

    public static String requireOneOf(String value, Set<String> allowed, String label)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value), allowed,
                label);
    }

    public static String requireText(String value, String label)
    {
        String text = ScmSupplierConstants.trimToNull(value);
        if (text == null)
        {
            throw new ServiceException(label);
        }
        return text;
    }

    public static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }
}
