package com.bory.qms.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmNonconformance;
import com.bory.qms.domain.QmQualityHold;
import com.bory.qms.domain.QmQualityHoldEvent;
import com.bory.qms.domain.dto.QmsDtos.HoldCreateDTO;
import com.bory.qms.mapper.QmNonconformanceMapper;
import com.bory.qms.mapper.QmQualityHoldEventMapper;
import com.bory.qms.mapper.QmQualityHoldMapper;
import com.bory.qms.service.IQualityOutboxService;
import com.bory.qms.service.IQmsStatusLogService;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 手工冻结创建守卫（BORY-12-0116）：
 * <p>
 * {@code qm_quality_hold.ncr_id} 在库侧为 NOT NULL 且无默认值，服务端此前允许 null，
 * 直接命中 {@code DataIntegrityViolationException} 被全局异常处理映射成 500「数据处理失败」。
 * 现要求落库前先给出可读业务错误：
 * </p>
 * <ul>
 * <li>ncrId 缺失 → ServiceException，且不得触碰 hold 表；</li>
 * <li>ncrId 指向不存在的 NCR → ServiceException，且不得触碰 hold 表；</li>
 * <li>ncrId 合法 → 正常建单并投递冻结事件与发件箱。</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class QualityHoldCreateGuardTest
{
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, QmQualityHold.class);
        TableInfoHelper.initTableInfo(assistant, QmQualityHoldEvent.class);
        TableInfoHelper.initTableInfo(assistant, QmNonconformance.class);
    }

    @Mock
    private QmQualityHoldMapper holdMapper;

    @Mock
    private QmQualityHoldEventMapper eventMapper;

    @Mock
    private QmNonconformanceMapper ncrMapper;

    @Mock
    private IQmsStatusLogService statusLogService;

    @Mock
    private IQualityOutboxService outboxService;

    @Mock
    private IBusinessCodeService businessCodeService;

    @InjectMocks
    private QualityHoldServiceImpl holdService;

    @Test
    void createRejectedWhenNcrIdMissing()
    {
        HoldCreateDTO dto = dto();
        dto.setNcrId(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> holdService.create(dto, 88L));

        assertTrue(ex.getMessage().contains("不合格品处理单"), "应提示需关联 NCR：" + ex.getMessage());
        assertTrue(ex.getMessage().contains("手工冻结"), "消息应可定位入口：" + ex.getMessage());
        verify(holdMapper, never()).insert(any(QmQualityHold.class));
        verify(eventMapper, never()).insert(any(QmQualityHoldEvent.class));
        verify(outboxService, never()).enqueue(anyString(), anyString(), anyString(), any(), anyString());
    }

    @Test
    void createRejectedWhenNcrNotExists()
    {
        when(ncrMapper.selectById(9_999L)).thenReturn(null);
        HoldCreateDTO dto = dto();
        dto.setNcrId(9_999L);

        ServiceException ex = assertThrows(ServiceException.class, () -> holdService.create(dto, 88L));

        assertTrue(ex.getMessage().contains("不存在"), "应提示 NCR 不存在：" + ex.getMessage());
        verify(holdMapper, never()).insert(any(QmQualityHold.class));
    }

    @Test
    void createSucceedsWithExistingNcr()
    {
        when(ncrMapper.selectById(66L)).thenReturn(ncr(66L));
        when(businessCodeService.generate(QmsStatus.CodeRule.HOLD)).thenReturn("QH-202612-0001");
        when(eventMapper.selectCount(any())).thenReturn(0L);
        when(holdMapper.insert(any(QmQualityHold.class))).thenAnswer(invocation ->
        {
            invocation.getArgument(0, QmQualityHold.class).setId(77L);
            return 1;
        });
        when(eventMapper.insert(any(QmQualityHoldEvent.class))).thenAnswer(invocation ->
        {
            invocation.getArgument(0, QmQualityHoldEvent.class).setId(501L);
            return 1;
        });

        Long id = holdService.create(dto(), 88L);

        assertEquals(77L, id);
        ArgumentCaptor<QmQualityHold> captor = ArgumentCaptor.forClass(QmQualityHold.class);
        verify(holdMapper, times(1)).insert(captor.capture());
        QmQualityHold hold = captor.getValue();
        assertEquals(66L, hold.getNcrId());
        assertEquals(QmsStatus.HoldStatus.HELD, hold.getHoldStatus());
        assertEquals(88L, hold.getHeldBy());
        verify(eventMapper, times(1)).insert(any(QmQualityHoldEvent.class));
        verify(outboxService, times(1))
                .enqueue(anyString(), anyString(), anyString(), anyLong(), anyString());
        verify(statusLogService, times(1)).log(eq(QmsStatus.BusinessType.HOLD), eq(77L), isNull(),
                eq(QmsStatus.HoldStatus.HELD), anyString(), eq(88L));
    }

    private HoldCreateDTO dto()
    {
        HoldCreateDTO dto = new HoldCreateDTO();
        dto.setNcrId(66L);
        dto.setHoldScope("LOT");
        dto.setInventoryRefType("INVENTORY_LOT");
        dto.setInventoryRefId(500L);
        dto.setMaterialId(300L);
        dto.setBatchNo("B20261201");
        dto.setWarehouseId(20L);
        dto.setHoldQty(new BigDecimal("10"));
        dto.setHoldReason("来料外观批量异常，先行冻结");
        return dto;
    }

    private QmNonconformance ncr(Long id)
    {
        QmNonconformance ncr = new QmNonconformance();
        ncr.setId(id);
        ncr.setNcrNo("NCR-202612-0007");
        ncr.setNcrStatus(QmsStatus.NcrStatus.OPEN);
        ncr.setCreatedAt(new Date());
        return ncr;
    }
}
