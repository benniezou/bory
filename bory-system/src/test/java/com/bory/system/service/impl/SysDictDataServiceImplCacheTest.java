package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;

import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DictUtils;
import com.bory.system.mapper.SysDictDataMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * P4-036：字典数据改类型后刷新新旧两个类型缓存，且回填延迟到事务提交后；
 * P4-037：批量删除先整体校验，任一 ID 不存在时不得部分删除。
 */
class SysDictDataServiceImplCacheTest
{
    private SysDictDataServiceImpl service;

    private SysDictDataMapper dictDataMapper;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new SysDictDataServiceImpl();
        dictDataMapper = mock(SysDictDataMapper.class);
        inject("dictDataMapper", dictDataMapper);
    }

    @AfterEach
    void tearDown()
    {
        if (TransactionSynchronizationManager.isSynchronizationActive())
        {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private void inject(String field, Object value) throws Exception
    {
        Field f = SysDictDataServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }

    private SysDictData dictData(Long code, String type)
    {
        SysDictData data = new SysDictData();
        data.setDictCode(code);
        data.setDictType(type);
        return data;
    }

    @Test
    void updateRefreshesOldAndNewTypeCacheAfterCommit()
    {
        List<SysDictData> oldDatas = List.of(dictData(11L, "old_type"));
        List<SysDictData> newDatas = List.of(dictData(1L, "new_type"));
        when(dictDataMapper.selectDictDataById(1L)).thenReturn(dictData(1L, "old_type"));
        when(dictDataMapper.updateDictData(any(SysDictData.class))).thenReturn(1);
        when(dictDataMapper.selectDictDataByType("old_type")).thenReturn(oldDatas);
        when(dictDataMapper.selectDictDataByType("new_type")).thenReturn(newDatas);
        TransactionSynchronizationManager.initSynchronization();

        try (MockedStatic<DictUtils> dictUtils = mockStatic(DictUtils.class))
        {
            assertEquals(1, service.updateDictData(dictData(1L, "new_type")));

            dictUtils.verifyNoInteractions();

            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

            dictUtils.verify(() -> DictUtils.setDictCache("old_type", oldDatas));
            dictUtils.verify(() -> DictUtils.setDictCache("new_type", newDatas));
        }
    }

    @Test
    void updateWithSameTypeRefreshesOnlyThatType()
    {
        List<SysDictData> datas = List.of(dictData(1L, "same_type"));
        when(dictDataMapper.selectDictDataById(1L)).thenReturn(dictData(1L, "same_type"));
        when(dictDataMapper.updateDictData(any(SysDictData.class))).thenReturn(1);
        when(dictDataMapper.selectDictDataByType("same_type")).thenReturn(datas);

        try (MockedStatic<DictUtils> dictUtils = mockStatic(DictUtils.class))
        {
            assertEquals(1, service.updateDictData(dictData(1L, "same_type")));

            dictUtils.verify(() -> DictUtils.setDictCache("same_type", datas));
        }
    }

    @Test
    void updateWithoutTypeKeepsOldTypeCache()
    {
        SysDictData update = dictData(1L, null);
        when(dictDataMapper.selectDictDataById(1L)).thenReturn(dictData(1L, "old_type"));
        when(dictDataMapper.updateDictData(any(SysDictData.class))).thenReturn(1);
        when(dictDataMapper.selectDictDataByType("old_type")).thenReturn(List.of());

        try (MockedStatic<DictUtils> dictUtils = mockStatic(DictUtils.class))
        {
            assertEquals(1, service.updateDictData(update));

            dictUtils.verify(() -> DictUtils.setDictCache("old_type", List.of()));
        }
    }

    @Test
    void deleteRejectsWholeBatchWhenAnyIdMissing()
    {
        when(dictDataMapper.selectDictDataById(1L)).thenReturn(dictData(1L, "type_one"));
        when(dictDataMapper.selectDictDataById(2L)).thenReturn(null);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.deleteDictDataByIds(new Long[] { 1L, 2L }));

        assertEquals("字典数据不存在：2", e.getMessage());
        verify(dictDataMapper, never()).deleteDictDataByIds(any());
    }

    @Test
    void batchDeleteIsTransactional()
        throws NoSuchMethodException
    {
        Transactional tx = SysDictDataServiceImpl.class
                .getMethod("deleteDictDataByIds", Long[].class)
                .getAnnotation(Transactional.class);

        assertNotNull(tx);
        assertArrayEquals(new Class<?>[] { Exception.class }, tx.rollbackFor());
    }

    @Test
    void deleteBatchRefreshesAffectedTypesAfterCommit()
    {
        List<SysDictData> typeOneDatas = List.of(dictData(3L, "type_one"));
        List<SysDictData> typeTwoDatas = List.of(dictData(4L, "type_two"));
        when(dictDataMapper.selectDictDataById(1L)).thenReturn(dictData(1L, "type_one"));
        when(dictDataMapper.selectDictDataById(2L)).thenReturn(dictData(2L, "type_two"));
        when(dictDataMapper.selectDictDataByType("type_one")).thenReturn(typeOneDatas);
        when(dictDataMapper.selectDictDataByType("type_two")).thenReturn(typeTwoDatas);
        TransactionSynchronizationManager.initSynchronization();

        try (MockedStatic<DictUtils> dictUtils = mockStatic(DictUtils.class))
        {
            service.deleteDictDataByIds(new Long[] { 1L, 2L });

            verify(dictDataMapper).deleteDictDataByIds(aryEq(new Long[] { 1L, 2L }));
            dictUtils.verifyNoInteractions();

            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

            dictUtils.verify(() -> DictUtils.setDictCache("type_one", typeOneDatas));
            dictUtils.verify(() -> DictUtils.setDictCache("type_two", typeTwoDatas));
        }
    }
}
