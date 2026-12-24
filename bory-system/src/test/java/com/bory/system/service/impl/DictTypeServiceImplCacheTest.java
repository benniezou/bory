package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.common.core.domain.entity.DictData;
import com.bory.common.core.domain.entity.DictType;
import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DictUtils;
import com.bory.common.utils.spring.SpringUtils;
import com.bory.system.mapper.DictDataMapper;
import com.bory.system.mapper.DictTypeMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * P4-036：字典类型重命名时清理旧类型缓存，缓存回填延迟到事务提交后；
 * P4-037：批量删除先整体校验，任一类型已分配时不得部分删除。
 */
class DictTypeServiceImplCacheTest
{
    private DictTypeServiceImpl service;

    private DictTypeMapper dictTypeMapper;

    private DictDataMapper dictDataMapper;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new DictTypeServiceImpl();
        dictTypeMapper = mock(DictTypeMapper.class);
        dictDataMapper = mock(DictDataMapper.class);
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
        Field f = DictTypeServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }

    private DictType dictType(Long id, String type, String name)
    {
        DictType dict = new DictType();
        dict.setDictId(id);
        dict.setDictType(type);
        dict.setDictName(name);
        return dict;
    }

    private DictData dictData(Long code, String type)
    {
        DictData data = new DictData();
        data.setDictCode(code);
        data.setDictType(type);
        data.setDictSort(0L);
        return data;
    }

    @Test
    void startupCacheWarmupWithRedisDownDegradesAndLogs() throws Exception
    {
        when(dictDataMapper.selectDictDataList(any(DictData.class)))
                .thenReturn(List.of(dictData(11L, "type_a")));
        ConfigurableListableBeanFactory beanFactory = mock(ConfigurableListableBeanFactory.class);
        RedisCache redisCache = mock(RedisCache.class);
        when(beanFactory.getBean(RedisCache.class)).thenReturn(redisCache);
        doThrow(new RuntimeException("redis down")).when(redisCache)
                .setCacheObject(eq("sys_dict:type_a"), any(), anyInt(), any());

        Logger dictLogger = (Logger) LoggerFactory.getLogger(DictUtils.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        dictLogger.addAppender(appender);
        try
        {
            setBeanFactory(beanFactory);
            assertDoesNotThrow(() -> service.init());
        }
        finally
        {
            setBeanFactory(null);
            dictLogger.detachAppender(appender);
        }

        assertTrue(appender.list.stream().anyMatch(event -> event.getLevel() == Level.ERROR
                && event.getFormattedMessage().contains("字典缓存写入失败")
                && event.getThrowableProxy() != null));
    }

    @Test
    void startupDatabaseFailureIsNotSwallowed()
    {
        when(dictDataMapper.selectDictDataList(any(DictData.class)))
                .thenThrow(new IllegalStateException("db down"));

        assertThrows(IllegalStateException.class, () -> service.init());
    }

    private static void setBeanFactory(ConfigurableListableBeanFactory beanFactory) throws Exception
    {
        Field field = SpringUtils.class.getDeclaredField("beanFactory");
        field.setAccessible(true);
        field.set(null, beanFactory);
    }

    @Test
    void updateRemovesOldKeyAndRefreshesNewKeyAfterCommit()
    {
        List<DictData> newDatas = List.of(dictData(11L, "new_type"));
        when(dictTypeMapper.selectDictTypeById(1L)).thenReturn(dictType(1L, "old_type", "旧字典"));
        when(dictDataMapper.selectDictDataByType("new_type")).thenReturn(newDatas);
        when(dictTypeMapper.updateDictType(any(DictType.class))).thenReturn(1);
        TransactionSynchronizationManager.initSynchronization();

        try (MockedStatic<DictUtils> dictUtils = mockStatic(DictUtils.class))
        {
            DictType update = dictType(1L, "new_type", "新字典");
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
        List<DictData> datas = List.of(dictData(11L, "same_type"));
        when(dictTypeMapper.selectDictTypeById(1L)).thenReturn(dictType(1L, "same_type", "字典"));
        when(dictDataMapper.selectDictDataByType("same_type")).thenReturn(datas);
        when(dictTypeMapper.updateDictType(any(DictType.class))).thenReturn(1);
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
        Transactional tx = DictTypeServiceImpl.class
                .getMethod("updateDictType", DictType.class)
                .getAnnotation(Transactional.class);

        assertNotNull(tx);
        assertArrayEquals(new Class<?>[] { Exception.class }, tx.rollbackFor());
    }

    @Test
    void batchDeleteIsTransactional()
        throws NoSuchMethodException
    {
        Transactional tx = DictTypeServiceImpl.class
                .getMethod("deleteDictTypeByIds", Long[].class)
                .getAnnotation(Transactional.class);

        assertNotNull(tx);
        assertArrayEquals(new Class<?>[] { Exception.class }, tx.rollbackFor());
    }

    @Test
    void updateRollbackKeepsCacheUntouched()
    {
        when(dictTypeMapper.selectDictTypeById(1L)).thenReturn(dictType(1L, "old_type", "旧字典"));
        when(dictTypeMapper.updateDictType(any(DictType.class))).thenReturn(1);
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
