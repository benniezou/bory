package com.bory.system.service.impl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

import com.bory.common.core.redis.RedisCache;
import com.bory.common.exception.ServiceException;
import com.bory.system.domain.Config;
import com.bory.system.mapper.ConfigMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * P4-037：批量删除先整体校验再删，任一内置参数失败不得产生部分删除；
 * 缓存失效在事务提交后执行。
 */
class ConfigServiceImplDeleteTest
{
    private ConfigServiceImpl service;

    private ConfigMapper configMapper;

    private RedisCache redisCache;

    private Map<Long, Config> configs;

    @BeforeEach
    void setUp() throws Exception
    {
        service = new ConfigServiceImpl();
        configMapper = mock(ConfigMapper.class);
        redisCache = mock(RedisCache.class);
        configs = new HashMap<>();
        when(configMapper.selectConfig(any(Config.class))).thenAnswer(invocation ->
        {
            Config query = invocation.getArgument(0);
            return query == null ? null : configs.get(query.getConfigId());
        });
        inject("configMapper", configMapper);
        inject("redisCache", redisCache);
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
        Field f = ConfigServiceImpl.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(service, value);
    }

    private Config config(Long id, String key, String type)
    {
        Config config = new Config();
        config.setConfigId(id);
        config.setConfigKey(key);
        config.setConfigType(type);
        return config;
    }

    private void stubConfig(Long id, Config config)
    {
        configs.put(id, config);
    }

    @Test
    void builtInConfigRejectsWholeBatchBeforeAnyDelete()
    {
        stubConfig(1L, config(1L, "biz.key", "N"));
        stubConfig(2L, config(2L, "sys.builtin", "Y"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.deleteConfigByIds(new Long[] { 1L, 2L }));

        assertEquals("内置参数【sys.builtin】不能删除 ", e.getMessage());
        verify(configMapper, never()).deleteConfigByIds(any());
        verifyNoInteractions(redisCache);
    }

    @Test
    void missingConfigRejectsWholeBatchBeforeAnyDelete()
    {
        stubConfig(1L, config(1L, "biz.key", "N"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.deleteConfigByIds(new Long[] { 1L, 2L }));

        assertEquals("参数配置不存在：2", e.getMessage());
        verify(configMapper, never()).deleteConfigByIds(any());
        verifyNoInteractions(redisCache);
    }

    @Test
    void batchDeleteIsTransactional()
        throws NoSuchMethodException
    {
        Transactional tx = ConfigServiceImpl.class
                .getMethod("deleteConfigByIds", Long[].class)
                .getAnnotation(Transactional.class);

        assertNotNull(tx);
        assertArrayEquals(new Class<?>[] { Exception.class }, tx.rollbackFor());
    }

    @Test
    void rollbackKeepsCacheUntouched()
    {
        stubConfig(1L, config(1L, "biz.one", "N"));
        TransactionSynchronizationManager.initSynchronization();

        service.deleteConfigByIds(new Long[] { 1L });

        verify(redisCache, never()).deleteObject(any(String.class));
        TransactionSynchronizationManager.clearSynchronization();
        verifyNoInteractions(redisCache);
    }

    @Test
    void deletesBatchAndEvictsCacheAfterCommit()
    {
        stubConfig(1L, config(1L, "biz.one", "N"));
        stubConfig(2L, config(2L, "biz.two", "N"));
        TransactionSynchronizationManager.initSynchronization();

        service.deleteConfigByIds(new Long[] { 1L, 2L });

        verify(configMapper).deleteConfigByIds(aryEq(new Long[] { 1L, 2L }));
        verify(redisCache, never()).deleteObject(any(String.class));

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);

        verify(redisCache).deleteObject("sys_config:biz.one");
        verify(redisCache).deleteObject("sys_config:biz.two");
    }
}
