package com.bory.dataproc.service.impl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.security.CredentialCipher;
import com.bory.dataproc.domain.AuthDefinition;
import com.bory.dataproc.mapper.AuthCorpMapper;
import com.bory.dataproc.mapper.AuthDefinitionMapper;
import com.bory.dataproc.mapper.AuthInfoMapper;
import com.bory.dataproc.service.IAuthDefinitionService;
import com.bory.dataproc.service.IAuthInfoService;
import com.bory.system.helper.UserInfoHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * A-01 验收：应用级联删除的 @Transactional 必须经 Spring 代理生效。
 * 单条/批量入口均委托 AuthInfoTxService；应用删除失败时定义/参数删除整体回滚。
 */
class AuthInfoDeleteTransactionTest
{
    private AuthInfoMapper apiAppMapper;

    private AuthCorpMapper apiCorpMapper;

    private AuthDefinitionMapper definitionMapper;

    private UserInfoHelper userInfoHelper;

    private CredentialCipher credentialCipher;

    private IAuthDefinitionService definitionService;

    private RecordingTransactionManager transactionManager;

    private AnnotationConfigApplicationContext context;

    private IAuthInfoService authInfoService;

    @BeforeEach
    void setUp()
    {
        apiAppMapper = mock(AuthInfoMapper.class);
        apiCorpMapper = mock(AuthCorpMapper.class);
        definitionMapper = mock(AuthDefinitionMapper.class);
        userInfoHelper = mock(UserInfoHelper.class);
        credentialCipher = mock(CredentialCipher.class);
        definitionService = mock(IAuthDefinitionService.class);
        transactionManager = new RecordingTransactionManager();

        context = new AnnotationConfigApplicationContext();
        context.register(ProxyConfig.class);
        context.registerBean("transactionManager", RecordingTransactionManager.class, () -> transactionManager);
        context.registerBean(AuthInfoMapper.class, () -> apiAppMapper);
        context.registerBean(AuthCorpMapper.class, () -> apiCorpMapper);
        context.registerBean(AuthDefinitionMapper.class, () -> definitionMapper);
        context.registerBean(IAuthDefinitionService.class, () -> definitionService);
        context.registerBean(AuthInfoTxService.class,
                () -> new AuthInfoTxService(apiAppMapper, definitionMapper, definitionService));
        context.registerBean(AuthInfoServiceImpl.class, AuthInfoServiceImpl::new);
        // 以既有单例注册 mock：跳过 Mockito 子类上父类 @Autowired 字段的容器注入
        context.getBeanFactory().registerSingleton("userInfoHelper", userInfoHelper);
        context.getBeanFactory().registerSingleton("credentialCipher", credentialCipher);
        context.refresh();
        authInfoService = context.getBean(IAuthInfoService.class);
    }

    @AfterEach
    void tearDown()
    {
        if (context != null)
        {
            context.close();
        }
    }

    @Test
    @DisplayName("A01-TC-01 单条入口：定义删除与应用删除处于同一事务并一次提交")
    void singleDeleteRunsCascadeInOneTransaction()
    {
        when(definitionMapper.selectList(any())).thenReturn(List.of(definition(11L, 1L), definition(12L, 1L)));
        doAnswer(invocation -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive(), "定义删除必须处于事务中");
            transactionManager.events.add("deleteDefinition");
            assertArrayEquals(new Long[] { 11L, 12L }, invocation.getArgument(0, Long[].class));
            return 1;
        }).when(definitionService).deleteDefinitionByIds(any(Long[].class));
        when(apiAppMapper.deleteByIds(anyList())).thenAnswer(invocation -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive(), "应用删除必须处于事务中");
            transactionManager.events.add("deleteApp");
            return 1;
        });

        int rows = authInfoService.deleteApiAppById(1L);

        assertEquals(1, rows);
        assertEquals(List.of("begin", "deleteDefinition", "deleteApp", "commit"), transactionManager.events);
    }

    @Test
    @DisplayName("A01-TC-02 应用删除失败：定义/参数删除同事务回滚，不单独提交")
    void appDeleteFailureRollsBackDefinitionDeletion()
    {
        when(definitionMapper.selectList(any())).thenReturn(List.of(definition(11L, 1L)));
        doAnswer(invocation -> {
            transactionManager.events.add("deleteDefinition");
            return 1;
        }).when(definitionService).deleteDefinitionByIds(any(Long[].class));
        when(apiAppMapper.deleteByIds(anyList())).thenAnswer(invocation -> {
            transactionManager.events.add("deleteApp");
            throw new RuntimeException("模拟应用删除失败");
        });

        RuntimeException ex = assertThrows(RuntimeException.class, () -> authInfoService.deleteApiAppById(1L));

        assertEquals("模拟应用删除失败", ex.getMessage());
        assertEquals(List.of("begin", "deleteDefinition", "deleteApp", "rollback"), transactionManager.events);
        assertFalse(transactionManager.events.contains("commit"));
    }

    @Test
    @DisplayName("A01-TC-03 定义删除失败：回滚且不执行应用删除")
    void definitionDeleteFailureSkipsAppDeleteAndRollsBack()
    {
        when(definitionMapper.selectList(any())).thenReturn(List.of(definition(11L, 1L)));
        doAnswer(invocation -> {
            transactionManager.events.add("deleteDefinition");
            throw new ServiceException("模拟定义删除失败");
        }).when(definitionService).deleteDefinitionByIds(any(Long[].class));

        assertThrows(ServiceException.class, () -> authInfoService.deleteApiAppById(1L));

        assertEquals(List.of("begin", "deleteDefinition", "rollback"), transactionManager.events);
        verify(apiAppMapper, never()).deleteByIds(anyList());
    }

    @Test
    @DisplayName("A01-TC-04 批量与单条入口均委托 AuthInfoTxService")
    void bothEntryPointsDelegateToTxService()
    {
        AuthInfoTxService txService = mock(AuthInfoTxService.class);
        AuthInfoServiceImpl service = new AuthInfoServiceImpl();
        setField(service, "authInfoTxService", txService);
        when(txService.deleteApiAppByIds(any(Long[].class))).thenReturn(1, 2);

        assertEquals(1, service.deleteApiAppByIds(new Long[] { 1L, 2L }));
        assertEquals(2, service.deleteApiAppById(3L));

        ArgumentCaptor<Long[]> captor = ArgumentCaptor.forClass(Long[].class);
        verify(txService, times(2)).deleteApiAppByIds(captor.capture());
        assertArrayEquals(new Long[] { 1L, 2L }, captor.getAllValues().get(0));
        assertArrayEquals(new Long[] { 3L }, captor.getAllValues().get(1));
    }

    @Test
    @DisplayName("A01-TC-00 静态守卫：事务边界位于 AuthInfoTxService，原实现不再声明事务")
    void transactionBoundaryDeclaredOnTxService() throws Exception
    {
        Method txDelete = AuthInfoTxService.class.getDeclaredMethod("deleteApiAppByIds", Long[].class);
        Transactional annotation = txDelete.getAnnotation(Transactional.class);
        assertNotNull(annotation, "AuthInfoTxService.deleteApiAppByIds 必须声明 @Transactional");
        assertTrue(Arrays.asList(annotation.rollbackFor()).contains(Exception.class));
        assertEquals(Propagation.REQUIRED, annotation.propagation());

        assertNull(AuthInfoServiceImpl.class.getAnnotation(Transactional.class));
        assertNull(AuthInfoServiceImpl.class.getMethod("deleteApiAppByIds", Long[].class)
                .getAnnotation(Transactional.class));
        assertNull(AuthInfoServiceImpl.class.getMethod("deleteApiAppById", Long.class)
                .getAnnotation(Transactional.class));
        Field txField = AuthInfoServiceImpl.class.getDeclaredField("authInfoTxService");
        assertEquals(AuthInfoTxService.class, txField.getType());
        assertThrows(NoSuchFieldException.class,
                () -> AuthInfoServiceImpl.class.getDeclaredField("definitionMapper"));
    }

    private AuthDefinition definition(Long id, Long appId)
    {
        AuthDefinition definition = new AuthDefinition();
        definition.setId(id);
        definition.setAppId(appId);
        return definition;
    }

    private static void setField(Object target, String fieldName, Object value)
    {
        try
        {
            Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    @Configuration
    @EnableTransactionManagement
    static class ProxyConfig
    {
    }

    private static final class RecordingTransactionManager extends AbstractPlatformTransactionManager
    {
        private final List<String> events = new ArrayList<>();

        @Override
        protected Object doGetTransaction()
        {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition)
        {
            events.add("begin");
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status)
        {
            events.add("commit");
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status)
        {
            events.add("rollback");
        }
    }
}
