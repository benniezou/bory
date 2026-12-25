package com.bory.web.controller.crm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.lang.reflect.Method;
import com.bory.crm.contract.constants.CrmContractConstants;
import com.bory.crm.contract.dto.CrmContractDtos;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * CRM-P2-1 销售合同写权限拆分契约：
 * 只读查询继续使用 crm:contract:list，新建/报价转合同改用 crm:contract:add，
 * 修改/提交审批改用 crm:contract:edit，审批/驳回/生效与变更相关权限保持不变。
 */
class CrmContractPermissionContractTest
{
    private static final String LIST = "crm:contract:list";
    private static final String ADD = "crm:contract:add";
    private static final String EDIT = "crm:contract:edit";
    private static final String APPROVE = "crm:contract:approve";
    private static final String CHANGE = "crm:contract:change";

    @Test
    void contractPermissionConstantsMatchEndpointCodes()
    {
        assertEquals(LIST, CrmContractConstants.PERM_LIST);
        assertEquals(ADD, CrmContractConstants.PERM_ADD);
        assertEquals(EDIT, CrmContractConstants.PERM_EDIT);
        assertEquals(APPROVE, CrmContractConstants.PERM_APPROVE);
        assertEquals(CHANGE, CrmContractConstants.PERM_CHANGE);
    }

    @Test
    void readEndpointsRequireListPermission() throws Exception
    {
        assertPermission("list", LIST, CrmContractDtos.Query.class);
        assertPermission("lineOptions", LIST, Long.class, Long.class);
        assertPermission("getInfo", LIST, Long.class);
        assertPermission("listChanges", LIST, Long.class);
        assertPermission("quoteVersionAvailability", LIST, Long.class);
    }

    @Test
    void createEndpointsRequireAddPermission() throws Exception
    {
        assertPermission("add", ADD, CrmContractDtos.CreateRequest.class);
        assertPermission("addFromQuoteVersion", ADD, CrmContractDtos.FromQuoteVersionRequest.class);
    }

    @Test
    void editAndSubmitEndpointsRequireEditPermission() throws Exception
    {
        assertPermission("edit", EDIT, Long.class, CrmContractDtos.UpdateRequest.class);
        assertPermission("submit", EDIT, Long.class, CrmContractDtos.SubmitRequest.class);
    }

    @Test
    void approvalEndpointsKeepApprovePermission() throws Exception
    {
        assertPermission("approve", APPROVE, Long.class, CrmContractDtos.ApproveRequest.class);
        assertPermission("reject", APPROVE, Long.class, CrmContractDtos.RejectRequest.class);
        assertPermission("activate", APPROVE, Long.class, CrmContractDtos.ActivateRequest.class);
        assertPermission("approveChange", APPROVE, Long.class, CrmContractDtos.ApproveRequest.class);
        assertPermission("rejectChange", APPROVE, Long.class, CrmContractDtos.RejectRequest.class);
    }

    @Test
    void changeEndpointsKeepChangePermission() throws Exception
    {
        assertPermission("createChange", CHANGE, Long.class, CrmContractDtos.ChangeCreateRequest.class);
        assertPermission("submitChange", CHANGE, Long.class, CrmContractDtos.SubmitRequest.class);
        assertPermission("applyChange", CHANGE, Long.class, CrmContractDtos.ChangeApplyRequest.class);
    }

    private static void assertPermission(String methodName, String expectedPerm, Class<?>... parameterTypes)
            throws Exception
    {
        Method method = CrmContractController.class.getMethod(methodName, parameterTypes);
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize, methodName + " 缺 @PreAuthorize");
        assertEquals("@ss.hasPermi('" + expectedPerm + "')", preAuthorize.value(),
                methodName + " 权限码漂移");
    }
}
