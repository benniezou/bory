package com.bory.system.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import com.bory.common.core.domain.entity.SysDept;
import com.bory.common.core.domain.entity.SysRole;
import com.bory.common.core.domain.entity.SysUser;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.utils.SecurityUtils;
import com.bory.system.mapper.SysDeptMapper;
import com.bory.system.service.ISysDeptService;
import com.bory.system.service.ISysRoleService;
import com.bory.system.service.ISysUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/**
 * SM-5.12-014：业务数据范围解析。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BusinessDataScopeHelperTest
{
    private static final Long USER_ID = 9L;

    @Mock
    private ISysRoleService roleService;

    @Mock
    private ISysDeptService deptService;

    @Mock
    private ISysUserService userService;

    @Mock
    private SysDeptMapper deptMapper;

    @InjectMocks
    private BusinessDataScopeHelper helper;

    private MockedStatic<SecurityUtils> security;

    @BeforeEach
    void setUp()
    {
        security = Mockito.mockStatic(SecurityUtils.class);
    }

    @AfterEach
    void tearDown()
    {
        security.close();
    }

    @Test
    void adminSeesEverything()
    {
        login(USER_ID, "svc_common", 50L, true);

        BusinessDataScope scope = helper.currentScope();

        assertTrue(scope.isAll());
        assertTrue(helper.canAccessRecord(999L, "admin", 66L));
    }

    @Test
    void customScopeWithoutValidDeptsFailsClosedForOthers()
    {
        login(USER_ID, "svc_common", 50L, false);
        role("2");
        when(deptService.selectDeptListByRoleId(2L)).thenReturn(List.of());

        BusinessDataScope scope = helper.currentScope();

        assertFalse(scope.isAll());
        assertTrue(scope.getDeptIds().isEmpty());
        assertFalse(helper.canAccessRecord(999L, "admin", 66L));
        assertTrue(helper.canAccessRecord(USER_ID, "svc_common", null));
    }

    @Test
    void customScopeAllowsConfiguredDept()
    {
        login(USER_ID, "svc_common", 50L, false);
        role("2");
        when(deptService.selectDeptListByRoleId(2L)).thenReturn(List.of(66L));

        BusinessDataScope scope = helper.currentScope();

        assertEquals(Set.of(66L), scope.getDeptIds());
        assertTrue(helper.canAccessRecord(999L, "admin", 66L));
        assertFalse(helper.canAccessRecord(999L, "admin", 67L));
    }

    @Test
    void deptAndChildScopeIncludesChildrenExceptDeleted()
    {
        login(USER_ID, "svc_common", 50L, false);
        role("4");
        SysDept child = dept(51L, "0");
        SysDept deleted = dept(52L, "2");
        when(deptMapper.selectChildrenDeptById(50L)).thenReturn(List.of(child, deleted));

        BusinessDataScope scope = helper.currentScope();

        assertEquals(Set.of(50L, 51L), scope.getDeptIds());
    }

    @Test
    void ownedRecordUsesOwnerDeptWhenRecordHasNoDeptColumn()
    {
        login(USER_ID, "svc_common", 50L, false);
        role("2");
        when(deptService.selectDeptListByRoleId(2L)).thenReturn(List.of(55L));
        SysUser owner = new SysUser();
        owner.setUserId(99L);
        owner.setDeptId(55L);
        when(userService.selectUserById(99L)).thenReturn(owner);

        assertTrue(helper.canAccessOwnedRecord(99L, "other"));
        assertFalse(helper.canAccessOwnedRecord(100L, "other"));
    }

    private void login(Long userId, String username, Long deptId, boolean admin)
    {
        SysUser user = new SysUser();
        user.setUserId(userId);
        user.setUserName(username);
        user.setDeptId(deptId);
        security.when(SecurityUtils::getLoginUser).thenReturn(new LoginUser(user, Set.of()));
        security.when(() -> SecurityUtils.isAdmin(userId)).thenReturn(admin);
    }

    private void role(String dataScope)
    {
        SysRole role = new SysRole();
        role.setRoleId(2L);
        role.setStatus("0");
        role.setDataScope(dataScope);
        when(roleService.selectRoleListByUserId(USER_ID)).thenReturn(List.of(2L));
        when(roleService.selectRoleById(2L)).thenReturn(role);
    }

    private SysDept dept(Long deptId, String delFlag)
    {
        SysDept dept = new SysDept();
        dept.setDeptId(deptId);
        dept.setDelFlag(delFlag);
        return dept;
    }
}
