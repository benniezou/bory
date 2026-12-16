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
import com.bory.hrm.position.domain.OrgPosition;
import com.bory.hrm.position.domain.Position;
import com.bory.hrm.position.mapper.JobLevelMapper;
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
}
