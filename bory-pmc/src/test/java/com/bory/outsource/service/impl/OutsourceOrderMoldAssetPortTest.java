package com.bory.outsource.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.common.port.AssetRefQueryPort;
import com.bory.common.port.AssetRefQueryPort.AssetRef;
import com.bory.outsource.domain.OsOrderMold;
import com.bory.outsource.domain.dto.OsOrderDetailSaveDTO;
import com.bory.outsource.domain.dto.OsOrderMoldSaveDTO;
import com.bory.outsource.mapper.OsOrderMoldMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * EAM-07 U13：委外订单模具行资产快照经 AssetRefQueryPort 读取，
 * 避免 PMC 直注 FMS AssetInfoMapper；字段与原 selectById 路径一致。
 */
class OutsourceOrderMoldAssetPortTest
{
    private static void inject(Object target, String field, Object value)
    {
        try
        {
            Field f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static void invokeInsertMolds(OutsourceOrderServiceImpl service, Long orderId, Long detailId,
            OsOrderDetailSaveDTO lineDto, String operator)
    {
        try
        {
            Method method = OutsourceOrderServiceImpl.class.getDeclaredMethod(
                    "insertMolds", Long.class, Long.class, OsOrderDetailSaveDTO.class, String.class);
            method.setAccessible(true);
            method.invoke(service, orderId, detailId, lineDto, operator);
        }
        catch (InvocationTargetException e)
        {
            if (e.getCause() instanceof RuntimeException runtime)
            {
                throw runtime;
            }
            throw new IllegalStateException(e.getCause());
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static OsOrderDetailSaveDTO lineWithMold(OsOrderMoldSaveDTO mold)
    {
        OsOrderDetailSaveDTO line = new OsOrderDetailSaveDTO();
        line.setMolds(List.of(mold));
        return line;
    }

    @Test
    void insertMoldsSnapshotsAssetRefFieldsFromPort()
    {
        OutsourceOrderServiceImpl service = new OutsourceOrderServiceImpl();
        OsOrderMoldMapper orderMoldMapper = mock(OsOrderMoldMapper.class);
        AssetRefQueryPort assetRefQueryPort = mock(AssetRefQueryPort.class);
        inject(service, "orderMoldMapper", orderMoldMapper);
        inject(service, "assetRefQueryPort", assetRefQueryPort);
        OsOrderMoldSaveDTO mold = new OsOrderMoldSaveDTO();
        mold.setAssetId(101L);
        mold.setRemark("模具行");
        when(assetRefQueryPort.findById(101L)).thenReturn(new AssetRef(101L, "ZC-001", "注塑模具"));

        invokeInsertMolds(service, 1L, 2L, lineWithMold(mold), "tester");

        ArgumentCaptor<OsOrderMold> captor = ArgumentCaptor.forClass(OsOrderMold.class);
        verify(orderMoldMapper).insert(captor.capture());
        OsOrderMold saved = captor.getValue();
        assertEquals(1L, saved.getOrderId());
        assertEquals(2L, saved.getOrderDetailId());
        assertEquals(101L, saved.getAssetId());
        assertEquals("ZC-001", saved.getAssetCode());
        assertEquals("注塑模具", saved.getAssetName());
        assertEquals("COMPANY", saved.getMoldOwner());
        assertEquals(1, saved.getCavityCount());
        assertEquals(0, saved.getLifeShots());
        assertEquals(0, saved.getAccumulatedShots());
        assertEquals("AT_COMPANY", saved.getMoldStatus());
        assertEquals("模具行", saved.getRemark());
        assertEquals("tester", saved.getCreateBy());
        assertEquals("tester", saved.getUpdateBy());
    }

    @Test
    void insertMoldsRejectsMissingAssetFromPort()
    {
        OutsourceOrderServiceImpl service = new OutsourceOrderServiceImpl();
        OsOrderMoldMapper orderMoldMapper = mock(OsOrderMoldMapper.class);
        AssetRefQueryPort assetRefQueryPort = mock(AssetRefQueryPort.class);
        inject(service, "orderMoldMapper", orderMoldMapper);
        inject(service, "assetRefQueryPort", assetRefQueryPort);
        OsOrderMoldSaveDTO mold = new OsOrderMoldSaveDTO();
        mold.setAssetId(404L);
        when(assetRefQueryPort.findById(404L)).thenReturn(null);

        ServiceException e = assertThrows(ServiceException.class,
                () -> invokeInsertMolds(service, 1L, 2L, lineWithMold(mold), "tester"));

        assertEquals("OS_ORDER_MOLD_ASSET_NOT_FOUND: 模具资产不存在或已删除：404", e.getMessage());
        verify(orderMoldMapper, never()).insert(any(OsOrderMold.class));
    }

    @Test
    void insertMoldsRejectsNullAssetIdWithoutQueryingPort()
    {
        OutsourceOrderServiceImpl service = new OutsourceOrderServiceImpl();
        OsOrderMoldMapper orderMoldMapper = mock(OsOrderMoldMapper.class);
        AssetRefQueryPort assetRefQueryPort = mock(AssetRefQueryPort.class);
        inject(service, "orderMoldMapper", orderMoldMapper);
        inject(service, "assetRefQueryPort", assetRefQueryPort);
        OsOrderMoldSaveDTO mold = new OsOrderMoldSaveDTO();

        ServiceException e = assertThrows(ServiceException.class,
                () -> invokeInsertMolds(service, 1L, 2L, lineWithMold(mold), "tester"));

        assertEquals("OS_ORDER_MOLD_ASSET_REQUIRED: 模具行必须选择资产", e.getMessage());
        verifyNoInteractions(assetRefQueryPort);
        verify(orderMoldMapper, never()).insert(any(OsOrderMold.class));
    }
}
