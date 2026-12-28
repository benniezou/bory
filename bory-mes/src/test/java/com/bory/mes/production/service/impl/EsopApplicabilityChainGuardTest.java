package com.bory.mes.production.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.esop.port.SopContentQueryPort;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.MesEsopApplicability;
import com.bory.mes.production.mapper.MesEsopApplicabilityMapper;
import com.bory.mes.production.mapper.MesEsopMatchItemRuleMapper;
import com.bory.mes.production.service.esop.EsopConstants;
import com.bory.system.number.service.BusinessNumberService;

import org.apache.ibatis.builder.MapperBuilderAssistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 适用规则行链不可变守卫：改=新行 supersede（零 UPDATE 条件字段）、发布只迁状态并关旧段
 * （左闭右开 Y11）、DRAFT-only 门禁、预检阻断项矩阵。
 */
class EsopApplicabilityChainGuardTest
{
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 28, 10, 0, 0);

    private MesEsopApplicabilityMapper applicabilityMapper;
    private EsopApplicabilityServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                MesEsopApplicability.class);
        applicabilityMapper = mock(MesEsopApplicabilityMapper.class);
        ObjectProvider<SopContentQueryPort> portProvider = mock(ObjectProvider.class);
        when(portProvider.getIfAvailable()).thenReturn(null);
        BusinessNumberService numberService = mock(BusinessNumberService.class);
        when(numberService.generate(any(), any())).thenReturn("ESOP-RULE-000001");
        service = new EsopApplicabilityServiceImpl(applicabilityMapper,
                mock(MesEsopMatchItemRuleMapper.class), numberService, portProvider);
    }

    private static MesEsopApplicability draft(long id, int seq, String status)
    {
        MesEsopApplicability r = new MesEsopApplicability();
        r.setId(id);
        r.setApplicabilityCode("ESOP-RULE-000001");
        r.setVersionSeq(seq);
        r.setRuleStatus(status);
        r.setRuleName("装配规则");
        r.setSopId(11L);
        r.setProductId(7L);
        r.setOperationSeq(10);
        r.setEffectiveTime(NOW.minusDays(1));
        r.setVersion(0);
        return r;
    }

    @Test
    void createAssignsNumberDraftAndForcesRoutingAny()
    {
        MesEsopApplicability rule = draft(0, 0, null);
        rule.setId(null);
        when(applicabilityMapper.insert(any(MesEsopApplicability.class))).thenAnswer(inv -> {
            inv.getArgument(0, MesEsopApplicability.class).setId(101L);
            return 1;
        });
        Long id = service.create(rule);
        assertEquals(101L, id);
        ArgumentCaptor<MesEsopApplicability> cap = ArgumentCaptor.forClass(MesEsopApplicability.class);
        verify(applicabilityMapper).insert(cap.capture());
        MesEsopApplicability stored = cap.getValue();
        assertEquals(EsopConstants.RULE_DRAFT, stored.getRuleStatus());
        assertEquals(1, stored.getVersionSeq());
        assertEquals("ESOP-RULE-000001", stored.getApplicabilityCode());
        // Y04/C25：路线恒 ANY 且引用列强制置空
        assertEquals(EsopConstants.MODE_ANY, stored.getRoutingMatchMode());
        assertNull(stored.getRoutingId());
        assertNull(stored.getRoutingVersionId());
    }

    @Test
    void reviseAppendsNewRowAndNeverTouchesBase()
    {
        MesEsopApplicability base = draft(1, 1, EsopConstants.RULE_ACTIVE);
        when(applicabilityMapper.selectById(1L)).thenReturn(base);
        when(applicabilityMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(base));
        when(applicabilityMapper.insert(any(MesEsopApplicability.class))).thenAnswer(inv -> {
            inv.getArgument(0, MesEsopApplicability.class).setId(2L);
            return 1;
        });
        MesEsopApplicability changes = new MesEsopApplicability();
        changes.setOperationSeq(20);
        changes.setChangeReason("工序改线");
        Long id = service.revise(1L, changes);
        assertEquals(2L, id);
        ArgumentCaptor<MesEsopApplicability> cap = ArgumentCaptor.forClass(MesEsopApplicability.class);
        verify(applicabilityMapper).insert(cap.capture());
        MesEsopApplicability next = cap.getValue();
        assertEquals("ESOP-RULE-000001", next.getApplicabilityCode());
        assertEquals(2, next.getVersionSeq());
        assertEquals(EsopConstants.RULE_DRAFT, next.getRuleStatus());
        assertEquals(20, next.getOperationSeq());
        assertEquals(7L, next.getProductId()); // 未改条件自基行继承
        // 行链不可变：revise 全程零 UPDATE
        verify(applicabilityMapper, never()).updateById(any(MesEsopApplicability.class));
    }

    @Test
    void publishClosesOldSegmentLeftClosedRightOpenAndIsDraftOnly()
    {
        MesEsopApplicability fresh = draft(2, 2, EsopConstants.RULE_DRAFT);
        fresh.setEffectiveTime(NOW);
        when(applicabilityMapper.selectById(2L)).thenReturn(fresh);
        MesEsopApplicability oldActive = draft(1, 1, EsopConstants.RULE_ACTIVE);
        oldActive.setVersion(3);
        when(applicabilityMapper.selectActiveOverlaps(any(), any(), any(), any())).thenReturn(List.of());
        when(applicabilityMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(oldActive));
        when(applicabilityMapper.updateById(any(MesEsopApplicability.class))).thenReturn(1);
        service.publish(2L);
        ArgumentCaptor<MesEsopApplicability> cap = ArgumentCaptor.forClass(MesEsopApplicability.class);
        verify(applicabilityMapper, org.mockito.Mockito.times(2)).updateById(cap.capture());
        MesEsopApplicability closed = cap.getAllValues().get(0);
        assertEquals(1L, closed.getId());
        assertEquals(EsopConstants.RULE_INACTIVE, closed.getRuleStatus());
        // 旧段 expire = 新段 effective：[old.eff, new.eff) ∪ [new.eff, …) 无缝不重叠（Y11）
        assertEquals(NOW, closed.getExpireTime());
        MesEsopApplicability activated = cap.getAllValues().get(1);
        assertEquals(2L, activated.getId());
        assertEquals(EsopConstants.RULE_ACTIVE, activated.getRuleStatus());
    }

    @Test
    void publishRejectsNonDraftAndOverlap()
    {
        MesEsopApplicability active = draft(1, 1, EsopConstants.RULE_ACTIVE);
        when(applicabilityMapper.selectById(1L)).thenReturn(active);
        assertThrows(ServiceException.class, () -> service.publish(1L));

        MesEsopApplicability fresh = draft(2, 2, EsopConstants.RULE_DRAFT);
        when(applicabilityMapper.selectById(2L)).thenReturn(fresh);
        when(applicabilityMapper.selectActiveOverlaps(any(), any(), any(), any()))
                .thenReturn(List.of(draft(9, 1, EsopConstants.RULE_ACTIVE)));
        assertThrows(ServiceException.class, () -> service.publish(2L));
        verify(applicabilityMapper, never()).updateById(any(MesEsopApplicability.class));
    }

    @Test
    void checkBlocksIntervalInvertedAndDisabledDimensions()
    {
        MesEsopApplicability bad = draft(3, 1, EsopConstants.RULE_DRAFT);
        bad.setExpireTime(bad.getEffectiveTime()); // 非空区间违例（左闭右开要求 expire>effective）
        when(applicabilityMapper.selectById(3L)).thenReturn(bad);
        when(applicabilityMapper.selectActiveOverlaps(any(), any(), any(), any())).thenReturn(List.of());
        assertFalse(service.check(3L).getPass());

        MesEsopApplicability seriesExact = draft(4, 1, EsopConstants.RULE_DRAFT);
        seriesExact.setProductSeriesMatchMode(EsopConstants.MODE_EXACT);
        when(applicabilityMapper.selectById(4L)).thenReturn(seriesExact);
        var res = service.check(4L);
        assertFalse(res.getPass());
        assertTrue(res.getErrors().stream().anyMatch(e -> e.contains("系列/类别")));

        MesEsopApplicability noSop = draft(5, 1, EsopConstants.RULE_DRAFT);
        noSop.setSopId(null);
        when(applicabilityMapper.selectById(5L)).thenReturn(noSop);
        var res2 = service.check(5L);
        assertFalse(res2.getPass()); // Y08：规则必须指向具体 SOP
        assertTrue(res2.getErrors().stream().anyMatch(e -> e.contains("Y08")));
    }

    @Test
    void disableOnlyActive()
    {
        MesEsopApplicability draftRow = draft(6, 1, EsopConstants.RULE_DRAFT);
        when(applicabilityMapper.selectById(6L)).thenReturn(draftRow);
        assertThrows(ServiceException.class, () -> service.disable(6L));
        MesEsopApplicability activeRow = draft(7, 1, EsopConstants.RULE_ACTIVE);
        when(applicabilityMapper.selectById(7L)).thenReturn(activeRow);
        when(applicabilityMapper.updateById(any(MesEsopApplicability.class))).thenReturn(1);
        assertEquals(1, service.disable(7L));
        ArgumentCaptor<MesEsopApplicability> cap = ArgumentCaptor.forClass(MesEsopApplicability.class);
        verify(applicabilityMapper).updateById(cap.capture());
        assertEquals(EsopConstants.RULE_INACTIVE, cap.getValue().getRuleStatus());
        assertNotNullExpire(cap.getValue());
    }

    @Test
    void listBySopReturnsReadOnlyRowsAndRequiresSopId()
    {
        MesEsopApplicability row = draft(1, 1, EsopConstants.RULE_ACTIVE);
        when(applicabilityMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(row));
        List<MesEsopApplicability> rows = service.listBySop(11L);
        assertEquals(1, rows.size());
        assertEquals("ESOP-RULE-000001", rows.get(0).getApplicabilityCode());
        assertEquals(11L, rows.get(0).getSopId());
        assertThrows(ServiceException.class, () -> service.listBySop(null));
    }

    private static void assertNotNullExpire(MesEsopApplicability r)
    {
        assertTrue(r.getExpireTime() != null, "停用即刻失效：段尾收敛留痕");
    }
}
