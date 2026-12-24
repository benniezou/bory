package com.bory.web.controller.common.health;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;

import com.bory.common.annotation.Anonymous;
import com.bory.dms.storage.FileStorageHealthChecker;

/**
 * 轻量健康/就绪探针契约：存活探针不依赖外部资源，就绪探针检查 DB、Redis 与 DMS 存储且失败不泄露异常细节。
 */
class HealthControllerTest
{
    private static FileStorageHealthChecker storageChecker(FileStorageHealthChecker.Status status)
    {
        FileStorageHealthChecker checker = mock(FileStorageHealthChecker.class);
        when(checker.check()).thenReturn(status);
        return checker;
    }

    private static RedisConnectionFactory healthyRedisFactory()
    {
        RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
        RedisConnection redis = mock(RedisConnection.class);
        when(factory.getConnection()).thenReturn(redis);
        when(redis.ping()).thenReturn("PONG");
        return factory;
    }

    private static DataSource healthyDataSource() throws SQLException
    {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(2)).thenReturn(true);
        return dataSource;
    }

    @Test
    void liveReturnsUpWithoutTouchingDependencies() throws SQLException
    {
        DataSource dataSource = mock(DataSource.class);
        RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
        FileStorageHealthChecker checker = mock(FileStorageHealthChecker.class);

        ResponseEntity<Map<String, Object>> response = new HealthController(dataSource, factory, checker).live();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("UP", response.getBody().get("status"));
        verify(dataSource, never()).getConnection();
        verify(factory, never()).getConnection();
        verify(checker, never()).check();
    }

    @Test
    void readyReturnsUpWhenDatabaseRedisAndStorageAreHealthy() throws SQLException
    {
        DataSource dataSource = healthyDataSource();
        Connection connection = dataSource.getConnection();
        RedisConnectionFactory factory = healthyRedisFactory();
        RedisConnection redis = factory.getConnection();
        FileStorageHealthChecker checker = storageChecker(FileStorageHealthChecker.Status.UP);

        ResponseEntity<Map<String, Object>> response = new HealthController(dataSource, factory, checker).ready();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("UP", response.getBody().get("status"));
        @SuppressWarnings("unchecked")
        Map<String, String> components = (Map<String, String>) response.getBody().get("components");
        assertEquals("UP", components.get("db"));
        assertEquals("UP", components.get("redis"));
        assertEquals("UP", components.get("storage"));
        verify(connection).close();
        verify(redis).close();
    }

    @Test
    void readyReturnsUpWithStorageDisabledWhenFileModuleDisabled() throws SQLException
    {
        DataSource dataSource = healthyDataSource();
        RedisConnectionFactory factory = healthyRedisFactory();
        FileStorageHealthChecker checker = storageChecker(FileStorageHealthChecker.Status.DISABLED);

        ResponseEntity<Map<String, Object>> response = new HealthController(dataSource, factory, checker).ready();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("UP", response.getBody().get("status"));
        @SuppressWarnings("unchecked")
        Map<String, String> components = (Map<String, String>) response.getBody().get("components");
        assertEquals("DISABLED", components.get("storage"));
    }

    @Test
    void readyReturnsServiceUnavailableWhenDatabaseFailsWithoutLeakingDetails() throws SQLException
    {
        DataSource dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenThrow(new SQLException("jdbc:mysql://secret-host/aerps password=leak"));
        RedisConnectionFactory factory = healthyRedisFactory();
        FileStorageHealthChecker checker = storageChecker(FileStorageHealthChecker.Status.UP);

        ResponseEntity<Map<String, Object>> response = new HealthController(dataSource, factory, checker).ready();

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("DOWN", response.getBody().get("status"));
        @SuppressWarnings("unchecked")
        Map<String, String> components = (Map<String, String>) response.getBody().get("components");
        assertEquals("DOWN", components.get("db"));
        assertEquals("UP", components.get("redis"));
        assertEquals("UP", components.get("storage"));
        assertEquals(false, String.valueOf(response.getBody()).contains("secret-host"));
        assertEquals(false, String.valueOf(response.getBody()).contains("password"));
    }

    @Test
    void readyReturnsServiceUnavailableWhenRedisFailsWithoutLeakingDetails() throws SQLException
    {
        DataSource dataSource = healthyDataSource();
        RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
        when(factory.getConnection()).thenThrow(new RuntimeException("ERR invalid password token=leak"));
        FileStorageHealthChecker checker = storageChecker(FileStorageHealthChecker.Status.UP);

        ResponseEntity<Map<String, Object>> response = new HealthController(dataSource, factory, checker).ready();

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("DOWN", response.getBody().get("status"));
        @SuppressWarnings("unchecked")
        Map<String, String> components = (Map<String, String>) response.getBody().get("components");
        assertEquals("UP", components.get("db"));
        assertEquals("DOWN", components.get("redis"));
        assertEquals(false, String.valueOf(response.getBody()).contains("invalid password"));
        assertEquals(false, String.valueOf(response.getBody()).contains("token"));
    }

    @Test
    void readyReturnsServiceUnavailableWhenStorageDownWithoutLeakingDetails() throws SQLException
    {
        DataSource dataSource = healthyDataSource();
        RedisConnectionFactory factory = healthyRedisFactory();
        FileStorageHealthChecker checker = storageChecker(FileStorageHealthChecker.Status.DOWN);

        ResponseEntity<Map<String, Object>> response = new HealthController(dataSource, factory, checker).ready();

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("DOWN", response.getBody().get("status"));
        @SuppressWarnings("unchecked")
        Map<String, String> components = (Map<String, String>) response.getBody().get("components");
        assertEquals("UP", components.get("db"));
        assertEquals("UP", components.get("redis"));
        assertEquals("DOWN", components.get("storage"));
    }

    @Test
    void readyHidesStorageProbeExceptionDetails() throws SQLException
    {
        DataSource dataSource = healthyDataSource();
        RedisConnectionFactory factory = healthyRedisFactory();
        FileStorageHealthChecker checker = mock(FileStorageHealthChecker.class);
        when(checker.check()).thenThrow(new RuntimeException("root=/secret/bory-files permission denied"));

        ResponseEntity<Map<String, Object>> response = new HealthController(dataSource, factory, checker).ready();

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("DOWN", response.getBody().get("status"));
        assertEquals(false, String.valueOf(response.getBody()).contains("/secret/bory-files"));
        assertEquals(false, String.valueOf(response.getBody()).contains("permission denied"));
    }

    @Test
    void endpointsAreAnonymousGetMappings() throws Exception
    {
        assertNotNull(HealthController.class.getAnnotation(Anonymous.class), "健康探针需匿名可访问");
        assertEquals("/health", HealthController.class.getAnnotation(org.springframework.web.bind.annotation.RequestMapping.class).value()[0]);
        GetMapping live = HealthController.class.getMethod("live").getAnnotation(GetMapping.class);
        assertEquals("/live", live.value()[0]);
        GetMapping ready = HealthController.class.getMethod("ready").getAnnotation(GetMapping.class);
        assertEquals("/ready", ready.value()[0]);
    }
}
