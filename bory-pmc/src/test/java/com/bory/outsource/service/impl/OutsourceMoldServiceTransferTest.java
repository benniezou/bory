package com.bory.outsource.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.outsource.domain.OsMoldTransfer;
import com.bory.outsource.domain.OsOrderMold;
import com.bory.outsource.domain.dto.OsMoldTransferDTO;
import com.bory.outsource.mapper.OsMoldTransferMapper;
import com.bory.outsource.mapper.OsOrderMoldMapper;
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
 * EAM-07 U08：委外模具借出/归还流水保持 shots_before/shots_after max 单调语义，
 * 状态只落 os_order_mold/os_mold_transfer，不触碰 EAM 表或 Mapper。
 */
@ExtendWith(MockitoExtension.class)
class OutsourceMoldServiceTransferTest
{
    @Mock
    private OsMoldTransferMapper moldTransferMapper;

    @Mock
    private OsOrderMoldMapper orderMoldMapper;

    @Mock
    private IBusinessCodeService businessCodeService;

    @InjectMocks
    private OutsourceMoldServiceImpl service;

    @BeforeAll
    static void initTableInfo()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant transferAssistant = new MapperBuilderAssistant(configuration, "");
        transferAssistant.setCurrentNamespace(OsMoldTransferMapper.class.getName());
        TableInfoHelper.initTableInfo(transferAssistant, OsMoldTransfer.class);
        MapperBuilderAssistant moldAssistant = new MapperBuilderAssistant(configuration, "");
        moldAssistant.setCurrentNamespace(OsOrderMoldMapper.class.getName());
        TableInfoHelper.initTableInfo(moldAssistant, OsOrderMold.class);
    }

    @Test
    void transferOutCopiesAccumulatedShotsAndMarksAtSupplier()
    {
        OsOrderMold mold = mold(10L, "COMPANY", "AT_COMPANY", 120);
        when(orderMoldMapper.selectByIdForUpdate(10L)).thenReturn(mold);
        when(moldTransferMapper.selectOne(any())).thenReturn(null);
        when(businessCodeService.generate("OUTSOURCE_MOLD")).thenReturn("MOLD-001");
        doAnswer(invocation -> {
            OsMoldTransfer inserted = invocation.getArgument(0);
            inserted.setId(900L);
            return 1;
        }).when(moldTransferMapper).insert(any(OsMoldTransfer.class));
        OsMoldTransferDTO dto = new OsMoldTransferDTO();
        dto.setOrderMoldId(10L);
        dto.setReceiver("供应商A");
        dto.setTransferDate(LocalDate.of(2026, 12, 26));

        Long id = service.transferOut(dto, "tester");

        assertEquals(900L, id);
        ArgumentCaptor<OsMoldTransfer> transferCaptor = ArgumentCaptor.forClass(OsMoldTransfer.class);
        verify(moldTransferMapper).insert(transferCaptor.capture());
        OsMoldTransfer out = transferCaptor.getValue();
        assertEquals("MOLD-001", out.getTransferNo());
        assertEquals("OUT", out.getTransferType());
        assertEquals(120, out.getShotsBefore());
        assertNull(out.getShotsAfter());
        assertEquals("供应商A", out.getReceiver());
        assertEquals(LocalDate.of(2026, 12, 26), out.getTransferDate());
        assertEquals("tester", out.getHandleBy());
        ArgumentCaptor<OsOrderMold> updateCaptor = ArgumentCaptor.forClass(OsOrderMold.class);
        verify(orderMoldMapper).updateById(updateCaptor.capture());
        assertEquals(10L, updateCaptor.getValue().getId());
        assertEquals("AT_SUPPLIER", updateCaptor.getValue().getMoldStatus());
        assertEquals("tester", updateCaptor.getValue().getUpdateBy());
        assertNull(updateCaptor.getValue().getAccumulatedShots(), "借出不得改写累计模次");
    }

    @Test
    void returnBackKeepsMaxAccumulatedMonotonic()
    {
        OsMoldTransfer out = outTransfer(500L, 10L, 120);
        when(moldTransferMapper.selectById(500L)).thenReturn(out);
        when(orderMoldMapper.selectByIdForUpdate(10L)).thenReturn(mold(10L, "COMPANY", "AT_SUPPLIER", 180));
        when(moldTransferMapper.selectOne(any())).thenReturn(out);
        when(businessCodeService.generate("OUTSOURCE_MOLD")).thenReturn("MOLD-002");

        service.returnBack(500L, "tester");

        ArgumentCaptor<OsMoldTransfer> transferCaptor = ArgumentCaptor.forClass(OsMoldTransfer.class);
        verify(moldTransferMapper).insert(transferCaptor.capture());
        OsMoldTransfer back = transferCaptor.getValue();
        assertEquals("RETURN", back.getTransferType());
        assertEquals(120, back.getShotsBefore());
        assertEquals(180, back.getShotsAfter(), "归还累计模次取 max(模具当前值, 借出前值)");
        assertEquals("tester", back.getHandleBy());
        ArgumentCaptor<OsOrderMold> updateCaptor = ArgumentCaptor.forClass(OsOrderMold.class);
        verify(orderMoldMapper).updateById(updateCaptor.capture());
        assertEquals("RETURNED", updateCaptor.getValue().getMoldStatus());
    }

    @Test
    void returnBackDoesNotRegressWhenAccumulatedBelowShotsBefore()
    {
        OsMoldTransfer out = outTransfer(501L, 11L, 200);
        when(moldTransferMapper.selectById(501L)).thenReturn(out);
        when(orderMoldMapper.selectByIdForUpdate(11L)).thenReturn(mold(11L, "COMPANY", "AT_SUPPLIER", 150));
        when(moldTransferMapper.selectOne(any())).thenReturn(out);
        when(businessCodeService.generate("OUTSOURCE_MOLD")).thenReturn("MOLD-003");

        service.returnBack(501L, "tester");

        ArgumentCaptor<OsMoldTransfer> transferCaptor = ArgumentCaptor.forClass(OsMoldTransfer.class);
        verify(moldTransferMapper).insert(transferCaptor.capture());
        assertEquals(200, transferCaptor.getValue().getShotsBefore());
        assertEquals(200, transferCaptor.getValue().getShotsAfter(), "不得回退到较小的累计值");
    }

    @Test
    void returnBackRejectsNonLatestOutTransfer()
    {
        OsMoldTransfer out = outTransfer(502L, 12L, 100);
        OsMoldTransfer newer = outTransfer(503L, 12L, 100);
        when(moldTransferMapper.selectById(502L)).thenReturn(out);
        when(orderMoldMapper.selectByIdForUpdate(12L)).thenReturn(mold(12L, "COMPANY", "AT_SUPPLIER", 130));
        when(moldTransferMapper.selectOne(any())).thenReturn(newer);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.returnBack(502L, "tester"));

        assertEquals("OS_MOLD_TRANSFER_NOT_LATEST: 只能归还该模具最新一笔未归还的借出流水", ex.getMessage());
    }

    @Test
    void serviceOnlyDependsOnOutsourceMappersAndCodeService()
    {
        for (Field field : OutsourceMoldServiceImpl.class.getDeclaredFields())
        {
            if (java.lang.reflect.Modifier.isStatic(field.getModifiers()))
            {
                continue;
            }
            Class<?> type = field.getType();
            assertTrue(!type.getName().startsWith("com.bory.eam"),
                    "U08：委外模具流转不得依赖 EAM 类型: " + type.getName());
        }
        List<Class<?>> fieldTypes = java.util.Arrays.stream(OutsourceMoldServiceImpl.class.getDeclaredFields())
                .filter(f -> !java.lang.reflect.Modifier.isStatic(f.getModifiers()))
                .map(Field::getType).toList();
        assertTrue(fieldTypes.contains(OsMoldTransferMapper.class)
                && fieldTypes.contains(OsOrderMoldMapper.class),
                "委外模具流转应依赖 os_mold_transfer/os_order_mold 自身 Mapper: " + fieldTypes);
    }

    private static OsOrderMold mold(Long id, String owner, String status, Integer accumulatedShots)
    {
        OsOrderMold mold = new OsOrderMold();
        mold.setId(id);
        mold.setOrderId(1L);
        mold.setAssetId(9001L);
        mold.setMoldOwner(owner);
        mold.setMoldStatus(status);
        mold.setAccumulatedShots(accumulatedShots);
        return mold;
    }

    private static OsMoldTransfer outTransfer(Long id, Long orderMoldId, Integer shotsBefore)
    {
        OsMoldTransfer transfer = new OsMoldTransfer();
        transfer.setId(id);
        transfer.setOrderId(1L);
        transfer.setOrderMoldId(orderMoldId);
        transfer.setAssetId(9001L);
        transfer.setTransferType("OUT");
        transfer.setShotsBefore(shotsBefore);
        return transfer;
    }
}
