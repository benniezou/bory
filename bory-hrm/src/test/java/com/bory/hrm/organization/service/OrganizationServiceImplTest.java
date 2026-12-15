package com.bory.hrm.organization.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.dao.DuplicateKeyException;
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
import com.bory.system.domain.OrgReferenceCounts;
import com.bory.system.organization.IOrgReferenceService;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceImplTest {

    @Mock HrOrgMapper orgMapper;
    @Mock HrOrgClosureMapper closureMapper;
    @Mock HrOrgStructureLockMapper lockMapper;
    @Mock HrOrgChangeLogMapper changeLogMapper;
    @Mock HrEmployeeAssignmentMapper assignmentMapper;
    @Mock HrmCompanyContext companyContext;
    @Mock IOrgReferenceService orgReferenceService;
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
        org.setOrgType("DEPARTMENT");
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
        existing.setOrgType("DEPARTMENT");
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
        assertEquals("DEPARTMENT", updated.getValue().getOrgType());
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
        moving.setOrgName("研发部");
        moving.setOrgType("DEPARTMENT");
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

    private HrOrg activeParent(long id) {
        HrOrg parent = new HrOrg();
        parent.setId(id);
        parent.setCompanyId(1L);
        parent.setStatus("ACTIVE");
        return parent;
    }

    private HrOrg orgOf(long id, long parentId, String name) {
        HrOrg org = new HrOrg();
        org.setId(id);
        org.setCompanyId(1L);
        org.setParentId(parentId);
        org.setOrgName(name);
        org.setOrgType("DEPARTMENT");
        org.setStatus("ACTIVE");
        return org;
    }

    @Test
    void create_whenCustomOrgCodeProvided_shouldKeepCodeNormalizeTypeAndName() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(1, 100L));
        when(orgMapper.selectById(100L)).thenReturn(activeParent(100L));
        when(orgMapper.selectCount(any())).thenReturn(0L);
        when(closureMapper.selectAncestorRows(1L, 100L)).thenReturn(List.of(new ClosureRow(100L, 100L, 0)));
        doAnswer(inv -> {
            ((HrOrg) inv.getArgument(0)).setId(500L);
            return 1;
        }).when(orgMapper).insert(any(HrOrg.class));

        HrOrg input = new HrOrg();
        input.setParentId(100L);
        input.setOrgCode("  sales_01 ");
        input.setOrgName(" 销售部 ");
        input.setOrgType("dept");

        HrOrg created = service.create(input, null, 9L);

        assertEquals("sales_01", created.getOrgCode());
        assertEquals("销售部", created.getOrgName());
        assertEquals("DEPARTMENT", created.getOrgType());
        assertEquals(1, created.getShowInOrg().intValue());
        assertEquals(0, created.getIsAccountingOrg().intValue());
        assertEquals("9", created.getCreateBy());
        verify(orgMapper, never()).updateById(any(HrOrg.class));
    }

    @Test
    void create_whenOrgCodeMalformed_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(1, 100L));
        when(orgMapper.selectById(100L)).thenReturn(activeParent(100L));
        HrOrg input = new HrOrg();
        input.setParentId(100L);
        input.setOrgName("销售部");
        input.setOrgType("DEPARTMENT");
        input.setOrgCode("bad code!");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(input, null, 9L));
        assertTrue(ex.getMessage().contains("组织编码格式"));
        verify(orgMapper, never()).insert(any(HrOrg.class));
    }

    @Test
    void create_whenOrgCodeExists_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(1, 100L));
        when(orgMapper.selectById(100L)).thenReturn(activeParent(100L));
        when(orgMapper.selectCount(any())).thenReturn(1L);
        HrOrg input = new HrOrg();
        input.setParentId(100L);
        input.setOrgName("销售部");
        input.setOrgType("DEPARTMENT");
        input.setOrgCode("SALES");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(input, null, 9L));
        assertTrue(ex.getMessage().contains("组织编码已存在"));
        verify(orgMapper, never()).insert(any(HrOrg.class));
    }

    @Test
    void create_whenInsertHitsDuplicateKey_shouldTranslateToBusinessError() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(1, 100L));
        when(orgMapper.selectById(100L)).thenReturn(activeParent(100L));
        when(orgMapper.selectCount(any())).thenReturn(0L);
        when(orgMapper.insert(any(HrOrg.class))).thenThrow(new DuplicateKeyException("Duplicate entry 'SALES'"));
        HrOrg input = new HrOrg();
        input.setParentId(100L);
        input.setOrgName("销售部");
        input.setOrgType("DEPARTMENT");
        input.setOrgCode("SALES");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(input, null, 9L));
        assertTrue(ex.getMessage().contains("组织编码已存在"));
        verify(closureMapper, never()).batchInsert(anyLong(), anyList());
    }

    @Test
    void create_whenOrgNameDuplicate_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(1, 100L));
        when(orgMapper.selectById(100L)).thenReturn(activeParent(100L));
        when(orgMapper.selectCount(any())).thenReturn(1L);
        HrOrg input = new HrOrg();
        input.setParentId(100L);
        input.setOrgName(" 财务部 ");
        input.setOrgType("DEPARTMENT");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(input, null, 9L));
        assertTrue(ex.getMessage().contains("组织名称已存在"));
        verify(orgMapper, never()).insert(any(HrOrg.class));
    }

    @Test
    void create_whenOrgTypeInvalid_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(1, 100L));
        when(orgMapper.selectById(100L)).thenReturn(activeParent(100L));
        HrOrg input = new HrOrg();
        input.setParentId(100L);
        input.setOrgName("销售部");
        input.setOrgType("SECTION");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(input, null, 9L));
        assertTrue(ex.getMessage().contains("组织类型非法"));
        verify(orgMapper, never()).insert(any(HrOrg.class));
    }

    @Test
    void update_shouldAllowClearingNewFieldsAndFreezeOrgCode() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(7, 100L));
        HrOrg existing = orgOf(50L, 0L, "旧名称");
        existing.setParentId(null);
        existing.setOrgCode("DEPT-50");
        existing.setShortName("旧简称");
        existing.setAlias("旧别名");
        existing.setOrgCategory("OLD");
        existing.setOwnerUserId(888L);
        existing.setDisplayLevel("L1");
        existing.setShowInOrg(1);
        existing.setIsAccountingOrg(0);
        when(orgMapper.selectById(50L)).thenReturn(existing);

        HrOrg input = new HrOrg();
        input.setId(50L);
        input.setOrgName("新名称");
        input.setOrgCode("HACK");
        input.setShowInOrg(0);
        input.setIsAccountingOrg(1);

        service.update(input, 7L, 9L);

        ArgumentCaptor<HrOrg> updated = ArgumentCaptor.forClass(HrOrg.class);
        verify(orgMapper).updateById(updated.capture());
        assertEquals("DEPT-50", updated.getValue().getOrgCode());
        assertNull(updated.getValue().getShortName());
        assertNull(updated.getValue().getAlias());
        assertNull(updated.getValue().getOrgCategory());
        assertNull(updated.getValue().getOwnerUserId());
        assertNull(updated.getValue().getDisplayLevel());
        assertEquals(0, updated.getValue().getShowInOrg().intValue());
        assertEquals(1, updated.getValue().getIsAccountingOrg().intValue());
    }

    @Test
    void update_whenRenamedToSiblingDuplicate_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(7, 100L));
        HrOrg existing = orgOf(50L, 100L, "旧名称");
        when(orgMapper.selectById(50L)).thenReturn(existing);
        when(orgMapper.selectCount(any())).thenReturn(1L);
        HrOrg input = new HrOrg();
        input.setId(50L);
        input.setOrgName("重复名称");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(input, 7L, 9L));
        assertTrue(ex.getMessage().contains("组织名称已存在"));
        verify(orgMapper, never()).updateById(any(HrOrg.class));
    }

    @Test
    void move_whenNewParentHasSameChildName_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(7, 1L));
        HrOrg moving = orgOf(5L, 2L, "研发部");
        when(orgMapper.selectById(5L)).thenReturn(moving);
        when(closureMapper.selectSubtreeRows(1L, 5L)).thenReturn(List.of(
                new ClosureRow(5L, 5L, 0), new ClosureRow(5L, 8L, 1)));
        when(orgMapper.selectById(3L)).thenReturn(activeParent(3L));
        when(orgMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.move(5L, 3L, 7L, 9L));
        assertTrue(ex.getMessage().contains("组织名称已存在"));
        verify(closureMapper, never()).deleteAncestorLinks(anyLong(), anyLong());
        verify(closureMapper, never()).batchInsert(anyLong(), anyList());
    }

    @Test
    void move_shouldCheckTrimmedOrgName() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(7, 1L));
        HrOrg moving = orgOf(5L, 2L, " 研发部 ");
        when(orgMapper.selectById(5L)).thenReturn(moving);
        when(closureMapper.selectSubtreeRows(1L, 5L)).thenReturn(List.of(
                new ClosureRow(5L, 5L, 0), new ClosureRow(5L, 8L, 1)));
        when(orgMapper.selectById(3L)).thenReturn(activeParent(3L));
        when(orgMapper.selectCount(any())).thenReturn(0L);
        when(closureMapper.selectAncestorRows(1L, 3L)).thenReturn(List.of(
                new ClosureRow(1L, 3L, 1), new ClosureRow(3L, 3L, 0)));

        assertDoesNotThrow(() -> service.move(5L, 3L, 7L, 9L));
        verify(closureMapper).deleteAncestorLinks(1L, 5L);
    }

    @Test
    void delete_whenReferencesExist_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(7, 100L));
        when(orgMapper.selectById(50L)).thenReturn(orgOf(50L, 100L, "销售部"));
        when(orgMapper.selectCount(any())).thenReturn(0L);
        when(assignmentMapper.selectCount(any())).thenReturn(0L);
        OrgReferenceCounts refs = new OrgReferenceCounts();
        refs.setSysUser(2L);
        refs.setAssetInfo(1L);
        when(orgReferenceService.countReferences(50L)).thenReturn(refs);
        when(orgReferenceService.describeReferences(refs)).thenReturn("用户 2 条、资产 1 条");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.delete(50L, 9L));
        assertTrue(ex.getMessage().contains("关联引用"));
        assertTrue(ex.getMessage().contains("用户 2 条"));
        verify(orgMapper, never()).deleteById(any(HrOrg.class));
        verify(closureMapper, never()).delete(any());
    }

    @Test
    void delete_whenNoReferences_shouldDeleteAndCleanupClosure() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(lockMapper.lockByCompany(1L)).thenReturn(lockOf(7, 100L));
        when(orgMapper.selectById(50L)).thenReturn(orgOf(50L, 100L, "销售部"));
        when(orgMapper.selectCount(any())).thenReturn(0L);
        when(assignmentMapper.selectCount(any())).thenReturn(0L);
        when(orgReferenceService.countReferences(50L)).thenReturn(new OrgReferenceCounts());
        when(orgMapper.deleteById(any(HrOrg.class))).thenReturn(1);

        service.delete(50L, 9L);

        ArgumentCaptor<HrOrg> deleted = ArgumentCaptor.forClass(HrOrg.class);
        verify(orgMapper).deleteById(deleted.capture());
        assertEquals(50L, deleted.getValue().getId().longValue());
        assertEquals("9", deleted.getValue().getUpdateBy());
        verify(closureMapper).delete(any());
        verify(lockMapper).bumpVersion(1L);
        ArgumentCaptor<HrOrgChangeLog> log = ArgumentCaptor.forClass(HrOrgChangeLog.class);
        verify(changeLogMapper).insert(log.capture());
        assertEquals("DELETE", log.getValue().getChangeType());
    }
}
