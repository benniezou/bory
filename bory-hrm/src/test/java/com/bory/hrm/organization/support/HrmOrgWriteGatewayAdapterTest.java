package com.bory.hrm.organization.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.core.domain.entity.SysDept;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.hrm.organization.domain.HrOrg;
import com.bory.hrm.organization.service.IOrganizationService;
import com.bory.system.domain.PlatformOrg;
import com.bory.system.organization.IOrgReadService;

@ExtendWith(MockitoExtension.class)
class HrmOrgWriteGatewayAdapterTest
{
    @Mock
    IOrganizationService organizationService;
    @Mock
    IOrgReadService orgReadService;
    @InjectMocks
    HrmOrgWriteGatewayAdapter adapter;

    private HrOrg existingOrg(long id, Long parentId, String name)
    {
        HrOrg org = new HrOrg();
        org.setId(id);
        org.setCompanyId(1L);
        org.setParentId(parentId);
        org.setOrgName(name);
        org.setOrgCode("DEPT-" + id);
        org.setOrgType("DEPARTMENT");
        org.setStatus("ACTIVE");
        org.setSortOrder(1);
        return org;
    }

    private PlatformOrg platformOrg(long id, Long parentId, String status)
    {
        PlatformOrg org = new PlatformOrg();
        org.setId(id);
        org.setParentId(parentId);
        org.setStatus(status);
        return org;
    }

    @Test
    void insertDept_whenParentMissing_shouldReject()
    {
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(9L);
            SysDept dept = new SysDept();
            dept.setDeptName("销售部");
            ServiceException ex = assertThrows(ServiceException.class, () -> adapter.insertDept(dept));
            assertEquals("上级部门不能为空", ex.getMessage());
        }
    }

    @Test
    void insertDept_shouldMapLegacyDeptToHrmOrgAndBackfillId()
    {
        HrOrg created = existingOrg(77L, 100L, "销售部");
        when(organizationService.create(any(HrOrg.class), isNull(), eq(9L))).thenReturn(created);
        SysDept dept = new SysDept();
        dept.setParentId(100L);
        dept.setDeptCode(" SALES ");
        dept.setDeptName(" 销售部 ");
        dept.setOrderNum(2);
        dept.setStatus("0");

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(9L);
            assertEquals(1, adapter.insertDept(dept));
        }

        ArgumentCaptor<HrOrg> captor = ArgumentCaptor.forClass(HrOrg.class);
        verify(organizationService).create(captor.capture(), isNull(), eq(9L));
        assertEquals("SALES", captor.getValue().getOrgCode());
        assertEquals("销售部", captor.getValue().getOrgName());
        assertEquals("DEPARTMENT", captor.getValue().getOrgType());
        assertEquals(100L, captor.getValue().getParentId().longValue());
        assertEquals(77L, dept.getDeptId().longValue());
    }

    @Test
    void updateDept_whenMovedAndActivated_shouldActivateNewParentAncestors()
    {
        HrOrg existing = existingOrg(50L, 2L, "研发部");
        when(organizationService.getInfo(50L)).thenReturn(existing);
        when(orgReadService.getById(3L)).thenReturn(platformOrg(3L, 1L, "ACTIVE"));
        when(orgReadService.getById(1L)).thenReturn(platformOrg(1L, null, "ACTIVE"));
        SysDept dept = new SysDept();
        dept.setDeptId(50L);
        dept.setParentId(3L);
        dept.setDeptName("研发部");
        dept.setOrderNum(2);
        dept.setStatus("0");

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(9L);
            assertEquals(1, adapter.updateDept(dept));
        }

        verify(organizationService).move(50L, 3L, null, 9L);
        verify(orgReadService).getById(3L);
        verify(orgReadService, never()).getById(2L);
        verify(organizationService).update(any(HrOrg.class), isNull(), eq(9L));
        verify(organizationService, never()).changeStatus(anyLong(), any(), isNull(), anyLong());
    }

    @Test
    void updateDept_whenNotMoved_shouldActivateExistingParentAncestors()
    {
        HrOrg existing = existingOrg(50L, 2L, "研发部");
        when(organizationService.getInfo(50L)).thenReturn(existing);
        when(orgReadService.getById(2L)).thenReturn(platformOrg(2L, 1L, "INACTIVE"));
        when(orgReadService.getById(1L)).thenReturn(platformOrg(1L, null, "ACTIVE"));
        SysDept dept = new SysDept();
        dept.setDeptId(50L);
        dept.setParentId(null);
        dept.setStatus("0");

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(9L);
            assertEquals(1, adapter.updateDept(dept));
        }

        verify(organizationService, never()).move(anyLong(), anyLong(), any(), anyLong());
        verify(organizationService).changeStatus(2L, "ACTIVE", null, 9L);
        verify(orgReadService).getById(2L);
        verify(orgReadService).getById(1L);
    }
}
