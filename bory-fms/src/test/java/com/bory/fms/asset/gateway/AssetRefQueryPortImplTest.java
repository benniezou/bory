package com.bory.fms.asset.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import com.bory.common.port.AssetRefQueryPort.AssetRef;
import com.bory.fms.asset.domain.AssetInfo;
import com.bory.fms.asset.mapper.AssetInfoMapper;
import org.junit.jupiter.api.Test;

/**
 * EAM-07 U13：FMS 资产只读端口按原 Mapper selectById 语义回传快照字段。
 */
class AssetRefQueryPortImplTest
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

    @Test
    void findByIdNullReturnsNullWithoutQuery()
    {
        AssetInfoMapper mapper = mock(AssetInfoMapper.class);
        AssetRefQueryPortImpl port = new AssetRefQueryPortImpl();
        inject(port, "assetInfoMapper", mapper);

        assertNull(port.findById(null));
        verifyNoInteractions(mapper);
    }

    @Test
    void findByIdMapsAssetSnapshotFields()
    {
        AssetInfoMapper mapper = mock(AssetInfoMapper.class);
        AssetInfo asset = new AssetInfo();
        asset.setId(101L);
        asset.setAssetCode("ZC-001");
        asset.setAssetName("注塑模具");
        when(mapper.selectById(101L)).thenReturn(asset);
        AssetRefQueryPortImpl port = new AssetRefQueryPortImpl();
        inject(port, "assetInfoMapper", mapper);

        AssetRef ref = port.findById(101L);

        assertEquals(101L, ref.getId());
        assertEquals("ZC-001", ref.getAssetCode());
        assertEquals("注塑模具", ref.getAssetName());
        verify(mapper).selectById(101L);
    }

    @Test
    void findByIdMissingOrDeletedReturnsNull()
    {
        AssetInfoMapper mapper = mock(AssetInfoMapper.class);
        when(mapper.selectById(404L)).thenReturn(null);
        AssetRefQueryPortImpl port = new AssetRefQueryPortImpl();
        inject(port, "assetInfoMapper", mapper);

        assertNull(port.findById(404L));
        verify(mapper).selectById(404L);
    }
}
