package com.bory.hrm.organization.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import com.bory.hrm.person.mapper.HrEmployeeAssignmentMapper;
import com.bory.hrm.support.HrmCompanyContext;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceImplTest {

    @Mock HrOrgMapper orgMapper;
    @Mock HrOrgClosureMapper closureMapper;
    @Mock HrOrgStructureLockMapper lockMapper;
    @Mock HrOrgChangeLogMapper changeLogMapper;
    @Mock HrEmployeeAssignmentMapper assignmentMapper;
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
        // 在 insert 时刻快照 orgCode（之后同实体被 finalizeOrgCode 改写为正式编码）
        final String[] placeholderCode = new String[1];
        doAnswer(inv -> {
            HrOrg inserted = inv.getArgument(0);
            placeholderCode[0] = inserted.getOrgCode();
            inserted.setId(100L);
            return 1;
        }).when(orgMapper).insert(any(HrOrg.class));

        service.createRoot(9L);

        ArgumentCaptor<HrOrg> inserted = ArgumentCaptor.forClass(HrOrg.class);
        verify(orgMapper).insert(inserted.capture());
        // Ruling G：审计列必须落数字串操作人，不能留空被 MetaObjectHandler 兜底
        assertEquals("9", inserted.getValue().getCreateBy());
        assertEquals("9", inserted.getValue().getUpdateBy());
        // Ruling K：insert 时 org_code 为 TMP- 占位码，insert 后同事务改名 type-id
        assertTrue(placeholderCode[0].startsWith("TMP-"));
        ArgumentCaptor<HrOrg> updated = ArgumentCaptor.forClass(HrOrg.class);
        verify(orgMapper).updateById(updated.capture());
        assertEquals("COMPANY-100", updated.getValue().getOrgCode());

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

    @Test
    void update_whenVersionStale_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(7, 100L));
        HrOrg input = new HrOrg();
        input.setId(50L);
        input.setOrgName("新名称");
        input.setOrgType("TEAM");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(input, 6L, 9L));
        assertTrue(ex.getMessage().contains("版本"));
        verify(orgMapper, never()).updateById(any(HrOrg.class));
    }

    @Test
    void update_shouldFreezeOrgTypeBumpVersionAndWriteUpdateLog() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(7, 100L));
        HrOrg existing = new HrOrg();
        existing.setId(50L);
        existing.setCompanyId(1L);
        existing.setOrgCode("DEPT-50");
        existing.setOrgName("旧名称");
        existing.setOrgType("DEPT");
        existing.setStatus("ACTIVE");
        when(orgMapper.selectById(50L)).thenReturn(existing);

        HrOrg input = new HrOrg();
        input.setId(50L);
        input.setOrgName("新名称");
        input.setOrgType("TEAM");
        input.setManagerEmployeeId(777L);

        service.update(input, 7L, 9L);

        ArgumentCaptor<HrOrg> updated = ArgumentCaptor.forClass(HrOrg.class);
        verify(orgMapper).updateById(updated.capture());
        // I2：orgType 与 orgCode/parentId/status 同口径，强制沿用库中原值
        assertEquals("DEPT", updated.getValue().getOrgType());
        assertEquals("新名称", updated.getValue().getOrgName());
        assertEquals(777L, updated.getValue().getManagerEmployeeId().longValue());
        // I1：update_by 落数字串且 update_time 显式推进
        assertEquals("9", updated.getValue().getUpdateBy());
        assertNotNull(updated.getValue().getGmtModified());
        // spec §5.1：普通「改」成功后 version+1
        verify(lockMapper).bumpVersion(1L);
        ArgumentCaptor<HrOrgChangeLog> log = ArgumentCaptor.forClass(HrOrgChangeLog.class);
        verify(changeLogMapper).insert(log.capture());
        assertEquals("UPDATE", log.getValue().getChangeType());
        assertNotNull(log.getValue().getBeforeSnapshot());
        assertNotNull(log.getValue().getAfterSnapshot());
    }

    @Test
    void delete_whenHasChildren_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(7, 100L));
        HrOrg target = new HrOrg();
        target.setId(50L);
        target.setCompanyId(1L);
        when(orgMapper.selectById(50L)).thenReturn(target);
        when(orgMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.delete(50L, 9L));
        assertTrue(ex.getMessage().contains("子组织"));
        verify(orgMapper, never()).deleteById(any(HrOrg.class));
    }

    @Test
    void delete_whenHasActiveAssignment_shouldReject() {
        // T9 回补（Ruling I）：子组织校验通过后，仍有 ACTIVE 任职记录的组织禁止删除
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(7, 100L));
        HrOrg target = new HrOrg();
        target.setId(50L);
        target.setCompanyId(1L);
        when(orgMapper.selectById(50L)).thenReturn(target);
        when(orgMapper.selectCount(any())).thenReturn(0L);
        when(assignmentMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.delete(50L, 9L));
        assertTrue(ex.getMessage().contains("任职"));
        verify(orgMapper, never()).deleteById(any(HrOrg.class));
    }

    @Test
    void move_shouldRebuildClosureRows() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(7, 1L));
        HrOrg moving = new HrOrg();
        moving.setId(5L);
        moving.setParentId(2L);
        moving.setCompanyId(1L);
        moving.setOrgType("DEPT");
        moving.setStatus("ACTIVE");
        when(orgMapper.selectById(5L)).thenReturn(moving);
        when(closureMapper.selectSubtreeRows(1L, 5L)).thenReturn(List.of(
                new ClosureRow(5L, 5L, 0), new ClosureRow(5L, 8L, 1)));
        HrOrg newParent = new HrOrg();
        newParent.setId(3L);
        newParent.setCompanyId(1L);
        newParent.setStatus("ACTIVE");
        when(orgMapper.selectById(3L)).thenReturn(newParent);
        when(closureMapper.selectAncestorRows(1L, 3L)).thenReturn(List.of(
                new ClosureRow(1L, 3L, 1), new ClosureRow(3L, 3L, 0)));

        service.move(5L, 3L, 7L, 9L);

        // 只摘子树外的旧祖先链（一次），内部行保留，再由新父祖先集×子树交叉积重建
        verify(closureMapper, times(1)).deleteAncestorLinks(1L, 5L);
        ArgumentCaptor<List<ClosureRow>> rows = ArgumentCaptor.forClass(List.class);
        verify(closureMapper).batchInsert(eq(1L), rows.capture());
        Set<ClosureRow> expected = Set.of(
                new ClosureRow(1L, 5L, 2), new ClosureRow(1L, 8L, 3),
                new ClosureRow(3L, 5L, 1), new ClosureRow(3L, 8L, 2));
        assertEquals(expected, new HashSet<>(rows.getValue()));
    }
}
