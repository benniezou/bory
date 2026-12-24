package com.bory.framework.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.beans.factory.ListableBeanFactory;

import com.alibaba.druid.pool.DruidDataSource;
import com.bory.common.enums.DataSourceType;
import com.bory.framework.datasource.DynamicDataSource;
import com.bory.framework.datasource.DynamicDataSourceContextHolder;

/**
 * START-05-01 / START-05-02：主从数据源启动初始化、连通性校验与杜绝从库静默回退。
 */
class DataSourceStartupContractTest
{
    @AfterEach
    void clearDataSourceContext()
    {
        DynamicDataSourceContextHolder.clearDataSourceType();
    }

    @Test
    void healthyDataSourceInitializesAndExecutesSelectOne() throws Exception
    {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        Statement statement = mock(Statement.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);

        DataSourceStartupValidator.initializeAndValidate(dataSource, "master");

        verify(statement).execute("SELECT 1");
        verify(statement).close();
        verify(connection).close();
    }

    @Test
    void druidDataSourceIsExplicitlyInitializedBeforeValidation() throws Exception
    {
        DruidDataSource druidDataSource = mock(DruidDataSource.class);
        when(druidDataSource.getConnection()).thenThrow(new SQLException("stop after init"));

        assertThrows(IllegalStateException.class,
                () -> DataSourceStartupValidator.initializeAndValidate(druidDataSource, "master"));

        org.mockito.InOrder inOrder = org.mockito.Mockito.inOrder(druidDataSource);
        inOrder.verify(druidDataSource).init();
        inOrder.verify(druidDataSource).getConnection();
    }

    @Test
    void unreachableDataSourceFailsFastWithoutLeakingSecrets()
    {
        DataSource dataSource = mock(DataSource.class);
        try
        {
            when(dataSource.getConnection()).thenThrow(new SQLException("access denied password=topsecret"));
        }
        catch (SQLException e)
        {
            throw new IllegalStateException(e);
        }

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> DataSourceStartupValidator.initializeAndValidate(dataSource, "master"));

        assertTrue(exception.getMessage().contains("master"), exception.getMessage());
        assertTrue(exception.getMessage().contains("校验失败"), exception.getMessage());
        assertTrue(exception.getCause() instanceof SQLException);
        assertFalse(exception.getMessage().contains("topsecret"), exception.getMessage());
    }

    @Test
    void slaveDisabledDoesNotAccessSlaveBean() throws Exception
    {
        DataSource master = healthyDataSource();
        ListableBeanFactory beanFactory = mock(ListableBeanFactory.class);

        DynamicDataSource dynamicDataSource = new DruidConfig().dataSource(master, beanFactory, false);

        assertNotNull(dynamicDataSource);
        verify(master).getConnection();
        verify(beanFactory, never()).getBean(anyString(), eq(DataSource.class));
        verify(beanFactory, never()).getBean(anyString());
    }

    @Test
    void slaveEnabledWithBrokenConnectionFailsFast() throws Exception
    {
        DataSource master = healthyDataSource();
        DataSource slave = mock(DataSource.class);
        when(slave.getConnection()).thenThrow(new SQLException("Unknown database 'bory_slave'"));
        ListableBeanFactory beanFactory = mock(ListableBeanFactory.class);
        when(beanFactory.getBean("slaveDataSource", DataSource.class)).thenReturn(slave);

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> new DruidConfig().dataSource(master, beanFactory, true));

        assertTrue(exception.getMessage().contains("slave"), exception.getMessage());
        assertTrue(exception.getMessage().contains("校验失败"), exception.getMessage());
        verify(slave).getConnection();
    }

    @Test
    void slaveEnabledButBeanCreationFailsIsNotSwallowed() throws Exception
    {
        DataSource master = healthyDataSource();
        ListableBeanFactory beanFactory = mock(ListableBeanFactory.class);
        when(beanFactory.getBean("slaveDataSource", DataSource.class))
                .thenThrow(new BeanCreationException("slaveDataSource", "bad slave config"));

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> new DruidConfig().dataSource(master, beanFactory, true));

        assertTrue(exception.getMessage().contains("slave"), exception.getMessage());
        assertTrue(exception.getMessage().contains("初始化失败"), exception.getMessage());
    }

    @Test
    void missingSlaveRouteDoesNotSilentlyFallbackToMaster() throws Exception
    {
        DataSource master = healthyDataSource();
        Connection connection = mock(Connection.class);
        when(master.getConnection()).thenReturn(connection);
        DynamicDataSource dynamicDataSource = new DynamicDataSource(master,
                Map.of(DataSourceType.MASTER.name(), master));

        DynamicDataSourceContextHolder.setDataSourceType(DataSourceType.SLAVE.name());
        assertThrows(IllegalStateException.class, dynamicDataSource::getConnection);
        verify(master, never()).getConnection();

        DynamicDataSourceContextHolder.clearDataSourceType();
        assertSame(connection, dynamicDataSource.getConnection());
        verify(master, times(1)).getConnection();
    }

    private static DataSource healthyDataSource() throws Exception
    {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        Statement statement = mock(Statement.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
        return dataSource;
    }
}
