package com.bory.pm.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.bory.pm.domain.PmProjectDeliverable;
import com.bory.pm.domain.dto.PmDeliverableSaveDTO;
import com.bory.pm.mapper.PmProjectDeliverableMapper;
import com.bory.pm.mapper.PmProjectPhaseMapper;
import com.bory.pm.service.IPmProjectService;
import com.bory.system.number.service.BusinessNumberService;

/**
 * 交付物新增通道审核状态收敛（P4-028 零约束接口补最小校验）：
 * reviewStatus 只能经 review 动作推进，create 不得接受客户端自报 APPROVED/REJECTED，
 * 否则拥有 add 权限的用户可绕过 pm:deliverable:review 直接进入可交付状态。
 *
 * @author bory
 */
class PmDeliverableServiceImplCreateReviewStatusTest
{
    private static final Long PROJECT_ID = 7L;

    private PmProjectDeliverableMapper deliverableMapper;
    private BusinessNumberService businessNumberService;
    private PmDeliverableServiceImpl service;

    @BeforeEach
    void setUp()
    {
        deliverableMapper = mock(PmProjectDeliverableMapper.class);
        businessNumberService = mock(BusinessNumberService.class);
        service = new PmDeliverableServiceImpl(deliverableMapper, mock(PmProjectPhaseMapper.class),
                mock(IPmProjectService.class), businessNumberService);
        when(businessNumberService.generate(any(String.class), any())).thenReturn("DE-0001");
        when(deliverableMapper.insert(any(PmProjectDeliverable.class))).thenReturn(1);
    }

    @Test
    void createIgnoresClientReviewStatusApproved()
    {
        PmDeliverableSaveDTO dto = dto();
        dto.setReviewStatus("APPROVED");

        service.createDeliverable(dto);

        ArgumentCaptor<PmProjectDeliverable> captor = ArgumentCaptor.forClass(PmProjectDeliverable.class);
        verify(deliverableMapper).insert(captor.capture());
        assertEquals("PENDING", captor.getValue().getReviewStatus(),
                "审核状态只能经审核动作推进，新增不得接受客户端自报 APPROVED");
    }

    @Test
    void createIgnoresClientReviewStatusRejected()
    {
        PmDeliverableSaveDTO dto = dto();
        dto.setReviewStatus("REJECTED");

        service.createDeliverable(dto);

        ArgumentCaptor<PmProjectDeliverable> captor = ArgumentCaptor.forClass(PmProjectDeliverable.class);
        verify(deliverableMapper).insert(captor.capture());
        assertEquals("PENDING", captor.getValue().getReviewStatus());
    }

    @Test
    void createDefaultsToPendingWhenReviewStatusAbsent()
    {
        service.createDeliverable(dto());

        ArgumentCaptor<PmProjectDeliverable> captor = ArgumentCaptor.forClass(PmProjectDeliverable.class);
        verify(deliverableMapper).insert(captor.capture());
        assertEquals("PENDING", captor.getValue().getReviewStatus());
    }

    private static PmDeliverableSaveDTO dto()
    {
        PmDeliverableSaveDTO dto = new PmDeliverableSaveDTO();
        dto.setProjectId(PROJECT_ID);
        dto.setDeliverableName("设计图纸");
        return dto;
    }
}
