package com.bory.hrm.position.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import com.bory.common.exception.ServiceException;
import com.bory.hrm.organization.domain.Org;
import com.bory.hrm.organization.mapper.OrgMapper;
import com.bory.hrm.position.domain.Job;
import com.bory.hrm.position.domain.JobCategory;
import com.bory.hrm.position.domain.OrgPosition;
import com.bory.hrm.position.domain.Position;
import com.bory.hrm.position.mapper.JobCategoryMapper;
import com.bory.hrm.position.mapper.JobGradeMapper;
import com.bory.hrm.position.mapper.JobLevelMapper;
import com.bory.hrm.position.mapper.JobMapper;
import com.bory.hrm.position.mapper.OrgPositionMapper;
import com.bory.hrm.position.mapper.PositionMapper;
import com.bory.hrm.position.service.impl.OrgPositionServiceImpl;
import com.bory.hrm.position.service.impl.PositionServiceImpl;
import com.bory.hrm.support.CompanyContext;

/**
 * 岗位域服务单测（Ruling T/U 适配）：
 * 两个实现类共享同一组 @Mock（Mockito 按构造器参数类型分别注入，互不冲突）。
 */
@ExtendWith(MockitoExtension.class)
class PositionServiceImplTest {

    @Mock PositionMapper positionMapper;
    @Mock JobLevelMapper jobLevelMapper;
    @Mock JobCategoryMapper jobCategoryMapper;
    @Mock JobMapper jobMapper;
    @Mock JobGradeMapper jobGradeMapper;
    @Mock OrgPositionMapper orgPositionMapper;
    @Mock OrgMapper orgMapper;
    @Mock CompanyContext companyContext;
    @InjectMocks PositionServiceImpl positionService;
    @InjectMocks OrgPositionServiceImpl orgPositionService;

    /** 编制新增冲突用例前置：org 存在、ACTIVE 且属本公司（Ruling T：先 org 后唯一键）。 */
    private static Org activeOrg(long id) {
        Org org = new Org();
        org.setId(id);
        org.setCompanyId(1L);
        org.setStatus("ACTIVE");
        return org;
    }

    @Test
    void createPosition_withMissingJobLevel_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        when(jobLevelMapper.selectById(88L)).thenReturn(null);
        Position p = new Position();
        p.setPositionCode("P001");
        p.setPositionName("装配工");
        p.setJobLevelId(88L);
        ServiceException ex = assertThrows(ServiceException.class, () -> positionService.create(p, 9L));
        assertTrue(ex.getMessage().contains("职级"));
    }

    @Test
    void createOrgPosition_duplicateSlot_shouldTranslateToServiceException() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        // Ruling T：create 先校验 org（存在+ACTIVE+本公司），唯一性交给 DB uk_org_position
        when(orgMapper.selectById(1L)).thenReturn(activeOrg(1L));
        OrgPosition op = new OrgPosition();
        op.setOrgId(1L);
        op.setPositionId(2L);
        op.setApprovedHeadcount(3);
        op.setEffectiveStart(LocalDate.of(2026, 12, 1));
        when(orgPositionMapper.insert(any(OrgPosition.class)))
                .thenThrow(new DuplicateKeyException("uk_org_position"));
        ServiceException ex = assertThrows(ServiceException.class, () -> orgPositionService.create(op, 9L));
        assertTrue(ex.getMessage().contains("编制"));
    }

    @Test
    void removePosition_assignedToUser_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        Position existing = new Position();
        existing.setId(1L);
        existing.setCompanyId(1L);
        when(positionMapper.selectById(1L)).thenReturn(existing);
        when(positionMapper.countUserPostByPositionId(1L)).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class, () -> positionService.remove(1L, 9L));
        assertTrue(ex.getMessage().contains("分配"));
        verify(positionMapper, never()).deleteById(any(Position.class));
    }

    @Test
    void createOrgPosition_negativeHeadcount_shouldReject() {
        // 负数编制在 org 校验之前被拒：本用例不 stub orgMapper/companyContext，
        // 避免 StrictStubs 下产生冗余桩告警（Ruling T 的校验顺序保证 org 不会被访问）
        OrgPosition op = new OrgPosition();
        op.setOrgId(1L);
        op.setPositionId(2L);
        op.setApprovedHeadcount(-1);
        op.setEffectiveStart(LocalDate.of(2026, 12, 1));
        ServiceException ex = assertThrows(ServiceException.class, () -> orgPositionService.create(op, 9L));
        assertTrue(ex.getMessage().contains("编制"));
    }

    @Test
    void createPosition_withMismatchedJobCategory_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        JobCategory category = new JobCategory();
        category.setId(10L);
        category.setCompanyId(1L);
        category.setStatus("ACTIVE");
        when(jobCategoryMapper.selectById(10L)).thenReturn(category);
        Job job = new Job();
        job.setId(20L);
        job.setCompanyId(1L);
        job.setStatus("ACTIVE");
        job.setJobCategoryId(99L);
        when(jobMapper.selectById(20L)).thenReturn(job);
        Position p = new Position();
        p.setPositionCode("P002");
        p.setPositionName("测试岗位");
        p.setJobCategoryId(10L);
        p.setJobId(20L);
        ServiceException ex = assertThrows(ServiceException.class, () -> positionService.create(p, 9L));
        assertTrue(ex.getMessage().contains("职务类别"));
        verify(positionMapper, never()).insert(any(Position.class));
    }

    @Test
    void removePosition_assignedToEmployee_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        Position existing = new Position();
        existing.setId(1L);
        existing.setCompanyId(1L);
        when(positionMapper.selectById(1L)).thenReturn(existing);
        when(positionMapper.countEmployeeAssignmentByPositionId(1L)).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class, () -> positionService.remove(1L, 9L));
        assertTrue(ex.getMessage().contains("任职"));
        verify(positionMapper, never()).deleteById(any(Position.class));
    }

    @Test
    void removePosition_hasRelation_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        Position existing = new Position();
        existing.setId(1L);
        existing.setCompanyId(1L);
        when(positionMapper.selectById(1L)).thenReturn(existing);
        when(positionMapper.countPositionRelationByPositionId(1L)).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class, () -> positionService.remove(1L, 9L));
        assertTrue(ex.getMessage().contains("上下级"));
        verify(positionMapper, never()).deleteById(any(Position.class));
    }

    @Test
    void removePosition_hasOrgAffiliation_shouldReject() {
        when(companyContext.getCompanyId()).thenReturn(1L);
        Position existing = new Position();
        existing.setId(1L);
        existing.setCompanyId(1L);
        when(positionMapper.selectById(1L)).thenReturn(existing);
        when(positionMapper.countOrgPositionByPositionId(1L)).thenReturn(1L);
        ServiceException ex = assertThrows(ServiceException.class, () -> positionService.remove(1L, 9L));
        assertTrue(ex.getMessage().contains("组织归属"));
        verify(positionMapper, never()).deleteById(any(Position.class));
    }
}
