package com.bory.qms.hold.service.impl;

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

import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.bory.common.exception.ServiceException;
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.hold.domain.dto.HoldCreateDTO;
import com.bory.qms.hold.domain.QualityHold;
import com.bory.qms.hold.domain.QualityHoldEvent;
import com.bory.qms.hold.mapper.QualityHoldEventMapper;
import com.bory.qms.hold.mapper.QualityHoldMapper;
import com.bory.qms.noncon.domain.Nonconformance;
import com.bory.qms.noncon.mapper.NonconformanceMapper;
import com.bory.qms.statuslog.service.IStatusLogService;
import com.bory.qms.outbox.service.IQualityOutboxService;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Mock;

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
        TableInfoHelper.initTableInfo(assistant, QualityHold.class);
        TableInfoHelper.initTableInfo(assistant, QualityHoldEvent.class);
        TableInfoHelper.initTableInfo(assistant, Nonconformance.class);
    }

    @Mock
    private QualityHoldMapper holdMapper;

    @Mock
    private QualityHoldEventMapper eventMapper;

    @Mock
    private NonconformanceMapper ncrMapper;

    @Mock
    private IStatusLogService statusLogService;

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
        verify(holdMapper, never()).insert(any(QualityHold.class));
        verify(eventMapper, never()).insert(any(QualityHoldEvent.class));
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
        verify(holdMapper, never()).insert(any(QualityHold.class));
    }

    @Test
    void createSucceedsWithExistingNcr()
    {
        when(ncrMapper.selectById(66L)).thenReturn(ncr(66L));
        when(businessCodeService.generate(QualityStatus.CodeRule.HOLD)).thenReturn("QH-202612-0001");
        when(eventMapper.selectCount(any())).thenReturn(0L);
        when(holdMapper.insert(any(QualityHold.class))).thenAnswer(invocation ->
        {
            invocation.getArgument(0, QualityHold.class).setId(77L);
            return 1;
        });
        when(eventMapper.insert(any(QualityHoldEvent.class))).thenAnswer(invocation ->
        {
            invocation.getArgument(0, QualityHoldEvent.class).setId(501L);
            return 1;
        });

        Long id = holdService.create(dto(), 88L);

        assertEquals(77L, id);
        ArgumentCaptor<QualityHold> captor = ArgumentCaptor.forClass(QualityHold.class);
        verify(holdMapper, times(1)).insert(captor.capture());
        QualityHold hold = captor.getValue();
        assertEquals(66L, hold.getNcrId());
        assertEquals(QualityStatus.HoldStatus.HELD, hold.getHoldStatus());
        assertEquals(88L, hold.getHeldBy());
        verify(eventMapper, times(1)).insert(any(QualityHoldEvent.class));
        verify(outboxService, times(1))
                .enqueue(anyString(), anyString(), anyString(), anyLong(), anyString());
        verify(statusLogService, times(1)).log(eq(QualityStatus.BusinessType.HOLD), eq(77L), isNull(),
                eq(QualityStatus.HoldStatus.HELD), anyString(), eq(88L));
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

    private Nonconformance ncr(Long id)
    {
        Nonconformance ncr = new Nonconformance();
        ncr.setId(id);
        ncr.setNcrNo("NCR-202612-0007");
        ncr.setNcrStatus(QualityStatus.NcrStatus.OPEN);
        ncr.setCreatedAt(new Date());
        return ncr;
    }
}
