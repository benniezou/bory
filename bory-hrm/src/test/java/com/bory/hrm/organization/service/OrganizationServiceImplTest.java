package com.bory.hrm.organization.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.organization.domain.HrOrg;
import com.bory.hrm.organization.domain.HrOrgChangeLog;
import com.bory.hrm.organization.domain.HrOrgClosure;
import com.bory.hrm.organization.domain.HrOrgStructureLock;
import com.bory.hrm.organization.mapper.*;
import com.bory.hrm.organization.service.impl.OrganizationServiceImpl;
import com.bory.hrm.organization.support.OrgClosureSupport.ClosureRow;
import com.bory.hrm.support.HrmCompanyContext;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceImplTest {

    @Mock HrOrgMapper orgMapper;
    @Mock HrOrgClosureMapper closureMapper;
    @Mock HrOrgStructureLockMapper lockMapper;
    @Mock HrOrgChangeLogMapper changeLogMapper;
    @Mock HrmCompanyContext companyContext;
    @InjectMocks OrganizationServiceImpl service;

    private HrOrgStructureLock lockOf(long version, Long rootId) {
        HrOrgStructureLock l = new HrOrgStructureLock();
        l.setCompanyId(1L);
        l.setVersion(version);
        l.setRootOrgId(rootId);
        return l;
    }

    @Test
    void createRoot_whenRootExists_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(3, 100L));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.createRoot(9L));
        assertTrue(ex.getMessage().contains("根组织"));
    }

    @Test
    void createRoot_shouldInsertSelfClosureRegisterRootAndBumpVersion() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(1, null));
        doAnswer(inv -> { ((HrOrg) inv.getArgument(0)).setId(100L); return 1; })
                .when(orgMapper).insert(any(HrOrg.class));

        service.createRoot(9L);

        ArgumentCaptor<List<ClosureRow>> rows = ArgumentCaptor.forClass(List.class);
        verify(closureMapper).batchInsert(eq(1L), rows.capture());
        assertEquals(List.of(new ClosureRow(100L, 100L, 0)), rows.getValue());
        verify(lockMapper).registerRoot(1L, 100L);
        verify(lockMapper).bumpVersion(1L);
        verify(changeLogMapper).insert(ArgumentMatchers.<HrOrgChangeLog>argThat(
                log -> "CREATE_ROOT".equals(log.getChangeType())));
    }

    @Test
    void move_whenTargetInsideSubtree_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(1, 100L));
        HrOrg moving = new HrOrg();
        moving.setId(5L);
        moving.setParentId(1L);
        when(orgMapper.selectById(5L)).thenReturn(moving);
        when(closureMapper.selectSubtreeRows(1L, 5L)).thenReturn(List.of(
                new ClosureRow(5L, 5L, 0), new ClosureRow(5L, 8L, 1)));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.move(5L, 8L, null, 9L));
        assertTrue(ex.getMessage().contains("子树"));
        verify(closureMapper, never()).deleteAncestorLinks(anyLong(), anyLong());
    }

    @Test
    void create_whenVersionStale_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(7, 100L));
        HrOrg org = new HrOrg();
        org.setParentId(100L);
        org.setOrgType("DEPT");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(org, 6L, 9L));
        assertTrue(ex.getMessage().contains("版本"));
    }
}
