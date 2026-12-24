package com.bory.crm.common.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import com.bory.common.constant.Constants;
import com.bory.common.constant.HttpStatus;
import com.bory.common.constant.UserConstants;
import com.bory.common.core.domain.entity.Role;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.crm.common.mapper.CrmDataScopeMapper;
import com.bory.crm.customer.dto.CrmCustomerDtos;
import com.bory.system.number.service.BusinessNumberService;

class CrmSupportTest
{
    @Test
    void codeValidatorTrimsAndValidates()
    {
        assertEquals("VISIT", CrmCodeValidator.requireAllowed(" VISIT ", CrmOptionSets.PLAN_TYPE, "计划类型"));
        assertNull(CrmCodeValidator.optionalAllowed("  ", CrmOptionSets.ACTIVITY_DIRECTION, "活动方向"));
        assertEquals("OUTBOUND",
                CrmCodeValidator.optionalAllowed("OUTBOUND", CrmOptionSets.ACTIVITY_DIRECTION, "活动方向"));
        ServiceException e = assertThrows(ServiceException.class,
                () -> CrmCodeValidator.requireAllowed("UNKNOWN", CrmOptionSets.PLAN_TYPE, "计划类型"));
        assertEquals("计划类型不合法", e.getMessage());
        assertThrows(ServiceException.class,
                () -> CrmCodeValidator.optionalAllowed("UNKNOWN", CrmOptionSets.PLAN_TYPE, "计划类型"));
        assertEquals("标题", CrmCodeValidator.requireText(" 标题 ", "标题"));
        assertEquals("标题不能为空",
                assertThrows(ServiceException.class, () -> CrmCodeValidator.requireText(" ", "标题")).getMessage());
        assertNull(CrmCodeValidator.trimToNull(null));
        assertEquals("x", CrmCodeValidator.trimToNull(" x "));
    }

    @Test
    void numberServiceDelegatesToBusinessNumberServiceWithBusinessDate()
    {
        BusinessNumberService businessNumberService = mock(BusinessNumberService.class);
        LocalDate date = LocalDate.of(2026, 12, 22);
        when(businessNumberService.generate(eq("CRM_FOLLOWUP_PLAN"), any(Map.class), eq(99L)))
                .thenReturn("CRM-FP-202612-000001");
        CrmNumberService service = new CrmNumberService(businessNumberService);
        assertEquals("CRM-FP-202612-000001", service.next("CRM_FOLLOWUP_PLAN", 99L, date));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(businessNumberService).generate(eq("CRM_FOLLOWUP_PLAN"), captor.capture(), eq(99L));
        assertEquals(date, captor.getValue().get("businessDate"));
        service.next("CRM_FOLLOWUP_PLAN", 99L, null);
        verify(businessNumberService, org.mockito.Mockito.times(2))
                .generate(eq("CRM_FOLLOWUP_PLAN"), any(Map.class), eq(99L));
    }

    @Test
    void dataScopeFailsClosedWhenNotLoggedIn()
    {
        CrmDataScopeMapper mapper = mock(CrmDataScopeMapper.class);
        CrmDataScopeSupport support = new CrmDataScopeSupport(mapper);
        CrmCustomerDtos.Query query = new CrmCustomerDtos.Query();
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::getLoginUser).thenThrow(new ServiceException("未登录"));
            support.applyListScope(query, "c", "crm:customer:list");
            assertEquals(" AND 1 = 0", query.getParams().get("dataScope"));
            ServiceException e = assertThrows(ServiceException.class,
                    () -> support.assertAccessible(1L, 10L, 100L, "crm:customer:list"));
            assertEquals(HttpStatus.FORBIDDEN, e.getCode());
        }
    }

    @Test
    void dataScopeAdminSeesAll()
    {
        CrmDataScopeMapper mapper = mock(CrmDataScopeMapper.class);
        CrmDataScopeSupport support = new CrmDataScopeSupport(mapper);
        User user = user(1L, 10L);
        CrmCustomerDtos.Query query = new CrmCustomerDtos.Query();
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(() -> SecurityUtils.isAdmin(1L)).thenReturn(true);
            security.when(SecurityUtils::getLoginUser).thenReturn(new LoginUser(user, Set.of()));
            support.applyListScope(query, "c", "crm:customer:list");
            assertEquals("", query.getParams().get("dataScope"));
            support.assertAccessible(1L, null, null, "crm:customer:list");
        }
    }

    @Test
    void dataScopeAllRoleIgnoresDept()
    {
        CrmDataScopeMapper mapper = mock(CrmDataScopeMapper.class);
        CrmDataScopeSupport support = new CrmDataScopeSupport(mapper);
        User user = user(2L, 10L);
        user.setRoles(List.of(role(5L, Constants.Dept.DATA_SCOPE_ALL, "0", "crm:customer:list")));
        CrmCustomerDtos.Query query = new CrmCustomerDtos.Query();
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::getLoginUser).thenReturn(new LoginUser(user, Set.of("crm:customer:list")));
            support.applyListScope(query, "p", "crm:customer:list");
            assertEquals("", query.getParams().get("dataScope"));
            support.assertAccessible(1L, 999L, 100L, "crm:customer:list");
        }
    }

    @Test
    void dataScopeCustomRoleBuildsRoleDeptSubqueryAndChecksMapper()
    {
        CrmDataScopeMapper mapper = mock(CrmDataScopeMapper.class);
        when(mapper.countRoleDept(11L, 10L)).thenReturn(1);
        when(mapper.countRoleDept(11L, 20L)).thenReturn(0);
        CrmDataScopeSupport support = new CrmDataScopeSupport(mapper);
        User user = user(2L, 10L);
        user.setRoles(List.of(role(11L, Constants.Dept.DATA_SCOPE_CUSTOM, "0", "crm:customer:list")));
        CrmCustomerDtos.Query query = new CrmCustomerDtos.Query();
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::getLoginUser).thenReturn(new LoginUser(user, Set.of("crm:customer:list")));
            support.applyListScope(query, "p", "crm:customer:list");
            String scope = String.valueOf(query.getParams().get("dataScope"));
            assertTrue(scope.contains("sys_role_dept"), scope);
            assertTrue(scope.contains("role_id IN (11)"), scope);
            support.assertAccessible(1L, 10L, 100L, "crm:customer:list");
            assertThrows(ServiceException.class, () -> support.assertAccessible(1L, 20L, 100L, "crm:customer:list"));
        }
    }

    @Test
    void dataScopeDeptRoleComparesUserDept()
    {
        CrmDataScopeMapper mapper = mock(CrmDataScopeMapper.class);
        CrmDataScopeSupport support = new CrmDataScopeSupport(mapper);
        User user = user(2L, 10L);
        user.setRoles(List.of(role(12L, Constants.Dept.DATA_SCOPE_DEPT, "0", "crm:customer:list")));
        CrmCustomerDtos.Query query = new CrmCustomerDtos.Query();
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::getLoginUser).thenReturn(new LoginUser(user, Set.of("crm:customer:list")));
            support.applyListScope(query, "p", "crm:customer:list");
            assertEquals(" AND (p.dept_id = 10)", query.getParams().get("dataScope"));
            support.assertAccessible(1L, 10L, 100L, "crm:customer:list");
            assertThrows(ServiceException.class, () -> support.assertAccessible(1L, 11L, 100L, "crm:customer:list"));
        }
    }

    @Test
    void dataScopeDeptAndChildRoleUsesClosureMapper()
    {
        CrmDataScopeMapper mapper = mock(CrmDataScopeMapper.class);
        when(mapper.countDescendantDept(10L, 15L, 1L)).thenReturn(1);
        when(mapper.countDescendantDept(10L, 16L, 1L)).thenReturn(0);
        CrmDataScopeSupport support = new CrmDataScopeSupport(mapper);
        User user = user(2L, 10L);
        user.setRoles(List.of(role(13L, Constants.Dept.DATA_SCOPE_DEPT_AND_CHILD, "0", "crm:customer:list")));
        CrmCustomerDtos.Query query = new CrmCustomerDtos.Query();
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::getLoginUser).thenReturn(new LoginUser(user, Set.of("crm:customer:list")));
            support.applyListScope(query, "a", "crm:customer:list");
            String scope = String.valueOf(query.getParams().get("dataScope"));
            assertTrue(scope.contains("hr_org_closure"), scope);
            assertTrue(scope.contains("ancestor_id = 10"), scope);
            assertTrue(scope.contains("o.company_id = c.company_id"), scope);
            support.assertAccessible(1L, 15L, 100L, "crm:customer:list");
            assertThrows(ServiceException.class, () -> support.assertAccessible(1L, 16L, 100L, "crm:customer:list"));
        }
    }

    @Test
    void dataScopeSelfRoleFailsClosedBecauseHrmHasNoUserLink()
    {
        CrmDataScopeMapper mapper = mock(CrmDataScopeMapper.class);
        CrmDataScopeSupport support = new CrmDataScopeSupport(mapper);
        User user = user(2L, 10L);
        user.setRoles(List.of(role(14L, Constants.Dept.DATA_SCOPE_SELF, "0", "crm:customer:list")));
        CrmCustomerDtos.Query query = new CrmCustomerDtos.Query();
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::getLoginUser).thenReturn(new LoginUser(user, Set.of("crm:customer:list")));
            support.applyListScope(query, "p", "crm:customer:list");
            assertEquals(" AND 1 = 0", query.getParams().get("dataScope"));
            assertThrows(ServiceException.class, () -> support.assertAccessible(1L, 10L, 100L, "crm:customer:list"));
        }
    }

    @Test
    void dataScopeSkipsDisabledAndWrongPermissionRolesAndCombinesMultipleScopes()
    {
        CrmDataScopeMapper mapper = mock(CrmDataScopeMapper.class);
        CrmDataScopeSupport support = new CrmDataScopeSupport(mapper);
        User user = user(2L, 10L);
        Role disabled = role(20L, Constants.Dept.DATA_SCOPE_ALL, UserConstants.ROLE_DISABLE, "crm:customer:list");
        Role wrongPerm = role(21L, Constants.Dept.DATA_SCOPE_ALL, "0", "other:perm");
        user.setRoles(List.of(disabled, wrongPerm));
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::getLoginUser).thenReturn(new LoginUser(user, Set.of("crm:customer:list")));
            CrmCustomerDtos.Query denyQuery = new CrmCustomerDtos.Query();
            support.applyListScope(denyQuery, "p", "crm:customer:list");
            assertEquals(" AND 1 = 0", denyQuery.getParams().get("dataScope"));

            User combinedUser = user(3L, 10L);
            combinedUser.setRoles(List.of(
                    role(22L, Constants.Dept.DATA_SCOPE_DEPT, "0", "crm:customer:list"),
                    role(23L, Constants.Dept.DATA_SCOPE_CUSTOM, "0", "crm:customer:list")));
            security.when(SecurityUtils::getLoginUser)
                    .thenReturn(new LoginUser(combinedUser, Set.of("crm:customer:list")));
            CrmCustomerDtos.Query combinedQuery = new CrmCustomerDtos.Query();
            support.applyListScope(combinedQuery, "p", "crm:customer:list");
            assertEquals(" AND (p.dept_id = 10 OR p.dept_id IN "
                    + "(SELECT dept_id FROM sys_role_dept WHERE role_id IN (23)))",
                    combinedQuery.getParams().get("dataScope"));
        }
        verify(mapper, never()).countRoleDept(any(), any());
    }

    @Test
    void dataScopeNullQueryIsNoopAndNoRolesIsDeny()
    {
        CrmDataScopeMapper mapper = mock(CrmDataScopeMapper.class);
        CrmDataScopeSupport support = new CrmDataScopeSupport(mapper);
        support.applyListScope(null, "p", "crm:customer:list");
        User user = user(2L, 10L);
        CrmCustomerDtos.Query query = new CrmCustomerDtos.Query();
        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class))
        {
            security.when(SecurityUtils::getLoginUser).thenReturn(new LoginUser(user, Set.of()));
            support.applyListScope(query, "p", "crm:customer:list");
            assertEquals(" AND 1 = 0", query.getParams().get("dataScope"));
            assertFalse(query.getParams().isEmpty());
        }
    }

    private static User user(Long userId, Long deptId)
    {
        User user = new User();
        user.setUserId(userId);
        user.setDeptId(deptId);
        return user;
    }

    private static Role role(Long roleId, String dataScope, String status, String permission)
    {
        Role role = new Role();
        role.setRoleId(roleId);
        role.setDataScope(dataScope);
        role.setStatus(status);
        role.setPermissions(Set.of(permission));
        return role;
    }
}
