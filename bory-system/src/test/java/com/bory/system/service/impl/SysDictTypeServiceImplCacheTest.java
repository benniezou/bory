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
import com.bory.common.core.domain.entity.SysDictType;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DictUtils;
import com.bory.system.mapper.SysDictDataMapper;
import com.bory.system.mapper.SysDictTypeMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * P4-036：字典类型重命名时清理旧类型缓存，缓存回填延迟到事务提交后；
 * P4-037：批量删除先整体校验，任一类型已分配时不得部分删除。
 */
class SysDictTypeServiceImplCacheTest
{
    private SysDictTypeServiceImpl service;

    private SysDictTypeMapper dictTypeMapper;

    private SysDictDataMapper dictDataMapper;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new SysDictTypeServiceImpl();
        dictTypeMapper = mock(SysDictTypeMapper.class);
        dictDataMapper = mock(SysDictDataMapper.class);
        inject("dictTypeMapper", dictTypeMapper);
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
        Field f = SysDictTypeServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }

    private SysDictType dictType(Long id, String type, String name)
    {
        SysDictType dict = new SysDictType();
        dict.setDictId(id);
        dict.setDictType(type);
        dict.setDictName(name);
        return dict;
    }

    private SysDictData dictData(Long code, String type)
    {
        SysDictData data = new SysDictData();
        data.setDictCode(code);
        data.setDictType(type);
        return data;
    }

    @Test
    void updateRemovesOldKeyAndRefreshesNewKeyAfterCommit()
    {
        List<SysDictData> newDatas = List.of(dictData(11L, "new_type"));
        when(dictTypeMapper.selectDictTypeById(1L)).thenReturn(dictType(1L, "old_type", "旧字典"));
        when(dictDataMapper.selectDictDataByType("new_type")).thenReturn(newDatas);
        when(dictTypeMapper.updateDictType(any(SysDictType.class))).thenReturn(1);
        TransactionSynchronizationManager.initSynchronization();

        try (MockedStatic<DictUtils> dictUtils = mockStatic(DictUtils.class))
        {
            SysDictType update = dictType(1L, "new_type", "新字典");
            assertEquals(1, service.updateDictType(update));

            dictUtils.verifyNoInteractions();

            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

            dictUtils.verify(() -> DictUtils.removeDictCache("old_type"));
            dictUtils.verify(() -> DictUtils.setDictCache("new_type", newDatas));
        }
    }

    @Test
    void updateWithSameTypeRefreshesWithoutRemovingKey()
    {
        List<SysDictData> datas = List.of(dictData(11L, "same_type"));
        when(dictTypeMapper.selectDictTypeById(1L)).thenReturn(dictType(1L, "same_type", "字典"));
        when(dictDataMapper.selectDictDataByType("same_type")).thenReturn(datas);
        when(dictTypeMapper.updateDictType(any(SysDictType.class))).thenReturn(1);
        TransactionSynchronizationManager.initSynchronization();

        try (MockedStatic<DictUtils> dictUtils = mockStatic(DictUtils.class))
        {
            assertEquals(1, service.updateDictType(dictType(1L, "same_type", "字典")));

            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

            dictUtils.verify(() -> DictUtils.removeDictCache("same_type"), never());
            dictUtils.verify(() -> DictUtils.setDictCache("same_type", datas));
        }
    }

    @Test
    void deleteRejectsWholeBatchWhenAnyTypeIsAssigned()
    {
        when(dictTypeMapper.selectDictTypeById(1L)).thenReturn(dictType(1L, "free_type", "空闲"));
        when(dictTypeMapper.selectDictTypeById(2L)).thenReturn(dictType(2L, "used_type", "已用"));
        when(dictDataMapper.countDictDataByType("free_type")).thenReturn(0);
        when(dictDataMapper.countDictDataByType("used_type")).thenReturn(3);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.deleteDictTypeByIds(new Long[] { 1L, 2L }));

        assertEquals("已用已分配,不能删除", e.getMessage());
        verify(dictTypeMapper, never()).deleteDictTypeByIds(any());
    }

    @Test
    void deleteRejectsWholeBatchWhenAnyTypeMissing()
    {
        when(dictTypeMapper.selectDictTypeById(1L)).thenReturn(dictType(1L, "free_type", "空闲"));
        when(dictTypeMapper.selectDictTypeById(2L)).thenReturn(null);

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.deleteDictTypeByIds(new Long[] { 1L, 2L }));

        assertEquals("字典类型不存在：2", e.getMessage());
        verify(dictTypeMapper, never()).deleteDictTypeByIds(any());
    }

    @Test
    void updateDictTypeIsTransactional()
        throws NoSuchMethodException
    {
        Transactional tx = SysDictTypeServiceImpl.class
                .getMethod("updateDictType", SysDictType.class)
                .getAnnotation(Transactional.class);

        assertNotNull(tx);
        assertArrayEquals(new Class<?>[] { Exception.class }, tx.rollbackFor());
    }

    @Test
    void batchDeleteIsTransactional()
        throws NoSuchMethodException
    {
        Transactional tx = SysDictTypeServiceImpl.class
                .getMethod("deleteDictTypeByIds", Long[].class)
                .getAnnotation(Transactional.class);

        assertNotNull(tx);
        assertArrayEquals(new Class<?>[] { Exception.class }, tx.rollbackFor());
    }

    @Test
    void updateRollbackKeepsCacheUntouched()
    {
        when(dictTypeMapper.selectDictTypeById(1L)).thenReturn(dictType(1L, "old_type", "旧字典"));
        when(dictTypeMapper.updateDictType(any(SysDictType.class))).thenReturn(1);
        when(dictDataMapper.selectDictDataByType("new_type")).thenReturn(List.of());
        TransactionSynchronizationManager.initSynchronization();

        try (MockedStatic<DictUtils> dictUtils = mockStatic(DictUtils.class))
        {
            assertEquals(1, service.updateDictType(dictType(1L, "new_type", "新字典")));

            TransactionSynchronizationManager.clearSynchronization();

            dictUtils.verifyNoInteractions();
        }
    }

    @Test
    void deleteBatchEvictsCacheAfterCommit()
    {
        when(dictTypeMapper.selectDictTypeById(1L)).thenReturn(dictType(1L, "type_one", "一"));
        when(dictTypeMapper.selectDictTypeById(2L)).thenReturn(dictType(2L, "type_two", "二"));
        when(dictDataMapper.countDictDataByType("type_one")).thenReturn(0);
        when(dictDataMapper.countDictDataByType("type_two")).thenReturn(0);
        TransactionSynchronizationManager.initSynchronization();

        try (MockedStatic<DictUtils> dictUtils = mockStatic(DictUtils.class))
        {
            service.deleteDictTypeByIds(new Long[] { 1L, 2L });

            verify(dictTypeMapper).deleteDictTypeByIds(aryEq(new Long[] { 1L, 2L }));
            dictUtils.verifyNoInteractions();

            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

            dictUtils.verify(() -> DictUtils.removeDictCache("type_one"));
            dictUtils.verify(() -> DictUtils.removeDictCache("type_two"));
        }
    }
}
