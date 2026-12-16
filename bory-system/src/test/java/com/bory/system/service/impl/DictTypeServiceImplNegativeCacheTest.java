package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;

import com.bory.common.core.domain.entity.DictData;
import com.bory.common.utils.DictUtils;
import com.bory.system.mapper.DictDataMapper;
import com.bory.system.mapper.DictTypeMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

/**
 * P4-040：未知字典类型短 TTL 负缓存；负缓存窗口内重复读取不再回源。
 */
class DictTypeServiceImplNegativeCacheTest
{
    private DictTypeServiceImpl service;

    private DictDataMapper dictDataMapper;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new DictTypeServiceImpl();
        DictTypeMapper dictTypeMapper = mock(DictTypeMapper.class);
        dictDataMapper = mock(DictDataMapper.class);
        inject("dictTypeMapper", dictTypeMapper);
        inject("dictDataMapper", dictDataMapper);
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = DictTypeServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }

    private DictData dictData(Long code, String type)
    {
        DictData data = new DictData();
        data.setDictCode(code);
        data.setDictType(type);
        return data;
    }

    @Test
    void unknownTypeSecondReadSkipsDatabaseWithinNegativeWindow()
    {
        when(dictDataMapper.selectDictDataByType("ghost_type")).thenReturn(null);

        try (MockedStatic<DictUtils> dictUtils = mockStatic(DictUtils.class))
        {
            dictUtils.when(() -> DictUtils.getDictCache("ghost_type")).thenReturn(null);
            dictUtils.when(() -> DictUtils.isDictNegativeCached("ghost_type")).thenReturn(false, true);

            assertNull(service.selectDictDataByType("ghost_type"));
            assertNull(service.selectDictDataByType("ghost_type"));

            verify(dictDataMapper, times(1)).selectDictDataByType("ghost_type");
            dictUtils.verify(() -> DictUtils.setDictCache("ghost_type", null));
        }
    }

    @Test
    void knownTypeFromDatabaseRefreshesCache()
    {
        List<DictData> datas = List.of(dictData(11L, "known_type"));
        when(dictDataMapper.selectDictDataByType("known_type")).thenReturn(datas);

        try (MockedStatic<DictUtils> dictUtils = mockStatic(DictUtils.class))
        {
            dictUtils.when(() -> DictUtils.getDictCache("known_type")).thenReturn(null);
            dictUtils.when(() -> DictUtils.isDictNegativeCached("known_type")).thenReturn(false);

            assertSame(datas, service.selectDictDataByType("known_type"));

            dictUtils.verify(() -> DictUtils.setDictCache("known_type", datas));
        }
    }
}
