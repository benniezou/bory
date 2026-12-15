package com.bory.hrm.organization.support;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.exception.ServiceException;
import com.bory.hrm.organization.domain.HrOrg;
import com.bory.hrm.organization.service.IOrganizationService;
import com.bory.system.domain.PlatformOrg;
import com.bory.system.organization.IOrgReadService;
import com.bory.system.organization.OrgSyncOutcome;
import com.bory.system.organization.OrgSyncRow;

@ExtendWith(MockitoExtension.class)
class HrmOrgSyncGatewayAdapterTest
{
    @Mock
    IOrganizationService organizationService;
    @Mock
    IOrgReadService orgReadService;
    @InjectMocks
    HrmOrgSyncGatewayAdapter adapter;

    private HrOrg existingOrg(long id, Long parentId, String name, String status)
    {
        HrOrg org = new HrOrg();
        org.setId(id);
        org.setCompanyId(1L);
        org.setParentId(parentId);
        org.setOrgName(name);
        org.setOrgCode("DEPT-" + id);
        org.setOrgType("DEPARTMENT");
        org.setStatus(status);
        org.setSortOrder(1);
        org.setRemark("保留备注");
        return org;
    }

    private PlatformOrg liveOrg(long id)
    {
        PlatformOrg org = new PlatformOrg();
        org.setId(id);
        org.setStatus("ACTIVE");
        return org;
    }

    @Test
    void syncOrg_whenTargetMissingOrDeleted_shouldSkipWithoutWrites()
    {
        when(orgReadService.getById(50L)).thenReturn(null);
        OrgSyncRow row = new OrgSyncRow(50L, "研发部", 2L, "ACTIVE");

        OrgSyncOutcome outcome = adapter.syncOrg(row, 9L);

        assertEquals(OrgSyncOutcome.SKIPPED, outcome);
        verifyNoInteractions(organizationService);
    }

    @Test
    void syncOrg_whenNoFieldChanged_shouldReturnUnchangedWithoutWrites()
    {
        when(orgReadService.getById(50L)).thenReturn(liveOrg(50L));
        when(organizationService.getInfo(50L)).thenReturn(existingOrg(50L, 2L, "研发部", "ACTIVE"));
        OrgSyncRow row = new OrgSyncRow(50L, " 研发部 ", 2L, "active");

        OrgSyncOutcome outcome = adapter.syncOrg(row, 9L);

        assertEquals(OrgSyncOutcome.UNCHANGED, outcome);
        verify(organizationService, never()).move(anyLong(), anyLong(), any(), anyLong());
        verify(organizationService, never()).changeStatus(anyLong(), any(), any(), anyLong());
        verify(organizationService, never()).update(any(HrOrg.class), any(), anyLong());
    }

    @Test
    void syncOrg_whenStatusAndNameChanged_shouldChangeStatusAndUpdatePreservingOtherFields()
    {
        when(orgReadService.getById(50L)).thenReturn(liveOrg(50L));
        when(organizationService.getInfo(50L)).thenReturn(existingOrg(50L, 2L, "旧名称", "INACTIVE"));
        OrgSyncRow row = new OrgSyncRow(50L, " 新名称 ", 2L, " active ");

        OrgSyncOutcome outcome = adapter.syncOrg(row, 9L);

        assertEquals(OrgSyncOutcome.UPDATED, outcome);
        verify(organizationService, never()).move(anyLong(), anyLong(), any(), anyLong());
        verify(organizationService).changeStatus(50L, "ACTIVE", null, 9L);
        ArgumentCaptor<HrOrg> captor = ArgumentCaptor.forClass(HrOrg.class);
        verify(organizationService).update(captor.capture(), isNull(), eq(9L));
        HrOrg updated = captor.getValue();
        assertEquals("新名称", updated.getOrgName());
        assertEquals("ACTIVE", updated.getStatus());
        assertEquals("DEPT-50", updated.getOrgCode());
        assertEquals("DEPARTMENT", updated.getOrgType());
        assertEquals(2L, updated.getParentId().longValue());
        assertEquals(1, updated.getSortOrder().intValue());
        assertEquals("保留备注", updated.getRemark());
        assertEquals(1L, updated.getCompanyId().longValue());
    }

    @Test
    void syncOrg_whenOnlyParentChanged_shouldMove()
    {
        when(orgReadService.getById(50L)).thenReturn(liveOrg(50L));
        when(organizationService.getInfo(50L)).thenReturn(existingOrg(50L, 2L, "研发部", "ACTIVE"));
        OrgSyncRow row = new OrgSyncRow(50L, "研发部", 3L, "ACTIVE");

        OrgSyncOutcome outcome = adapter.syncOrg(row, 9L);

        assertEquals(OrgSyncOutcome.UPDATED, outcome);
        verify(organizationService).move(50L, 3L, null, 9L);
        verify(organizationService, never()).changeStatus(anyLong(), any(), any(), anyLong());
        verify(organizationService, never()).update(any(HrOrg.class), any(), anyLong());
    }

    @Test
    void syncOrg_whenRowParentIsRootZero_shouldNotMove()
    {
        when(orgReadService.getById(50L)).thenReturn(liveOrg(50L));
        when(organizationService.getInfo(50L)).thenReturn(existingOrg(50L, 2L, "研发部", "ACTIVE"));
        OrgSyncRow row = new OrgSyncRow(50L, "研发部", 0L, "ACTIVE");

        OrgSyncOutcome outcome = adapter.syncOrg(row, 9L);

        assertEquals(OrgSyncOutcome.UNCHANGED, outcome);
        verify(organizationService, never()).move(anyLong(), anyLong(), any(), anyLong());
    }

    @Test
    void syncOrg_whenTargetInactive_shouldChangeStatusToInactive()
    {
        when(orgReadService.getById(50L)).thenReturn(liveOrg(50L));
        when(organizationService.getInfo(50L)).thenReturn(existingOrg(50L, 2L, "研发部", "ACTIVE"));
        OrgSyncRow row = new OrgSyncRow(50L, "研发部", 2L, "inactive");

        OrgSyncOutcome outcome = adapter.syncOrg(row, 9L);

        assertEquals(OrgSyncOutcome.UPDATED, outcome);
        verify(organizationService).changeStatus(50L, "INACTIVE", null, 9L);
        verify(organizationService, never()).update(any(HrOrg.class), any(), anyLong());
    }

    @Test
    void syncOrg_whenIllegalStatus_shouldRejectBeforeCallingService()
    {
        when(orgReadService.getById(50L)).thenReturn(liveOrg(50L));
        OrgSyncRow row = new OrgSyncRow(50L, "研发部", 2L, "1");

        ServiceException ex = assertThrows(ServiceException.class, () -> adapter.syncOrg(row, 9L));

        assertEquals("组织状态非法（仅支持 ACTIVE/INACTIVE）: 1", ex.getMessage());
        verify(organizationService, never()).move(anyLong(), anyLong(), any(), anyLong());
        verify(organizationService, never()).changeStatus(anyLong(), any(), any(), anyLong());
        verify(organizationService, never()).update(any(HrOrg.class), any(), anyLong());
    }

    @Test
    void syncOrg_whenOperatorMissing_shouldReject()
    {
        OrgSyncRow row = new OrgSyncRow(50L, "研发部", 2L, "ACTIVE");

        ServiceException ex = assertThrows(ServiceException.class, () -> adapter.syncOrg(row, null));

        assertEquals("操作人不能为空", ex.getMessage());
        verifyNoInteractions(orgReadService, organizationService);
    }

    @Test
    void syncOrg_whenRowIdMissing_shouldReject()
    {
        ServiceException exNull = assertThrows(ServiceException.class, () -> adapter.syncOrg(null, 9L));
        assertEquals("组织同步缺少组织ID", exNull.getMessage());

        ServiceException exNoId = assertThrows(ServiceException.class,
                () -> adapter.syncOrg(new OrgSyncRow(null, "研发部", 2L, "ACTIVE"), 9L));
        assertEquals("组织同步缺少组织ID", exNoId.getMessage());
        verifyNoInteractions(orgReadService, organizationService);
    }

    @Test
    void syncOrg_whenOrgNameBlank_shouldReject()
    {
        when(orgReadService.getById(50L)).thenReturn(liveOrg(50L));
        OrgSyncRow row = new OrgSyncRow(50L, "   ", 2L, "ACTIVE");

        ServiceException ex = assertThrows(ServiceException.class, () -> adapter.syncOrg(row, 9L));

        assertEquals("组织名称不能为空", ex.getMessage());
        verify(organizationService, never()).move(anyLong(), anyLong(), any(), anyLong());
        verify(organizationService, never()).changeStatus(anyLong(), any(), any(), anyLong());
        verify(organizationService, never()).update(any(HrOrg.class), any(), anyLong());
    }
}
