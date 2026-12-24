package com.bory.web.controller.common.health;

import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Anonymous;
import com.bory.dms.storage.FileStorageHealthChecker;

/**
 * 轻量健康探测端点：/health/live 只反映进程存活，/health/ready 检查数据库、Redis 与 DMS 文件存储可用性。
 * 响应只含状态摘要，不返回底层异常细节；对外网关应阻断 /prod-api/health/ 暴露。
 */
@Anonymous
@RestController
@RequestMapping("/health")
public class HealthController
{
    private static final Logger log = LoggerFactory.getLogger(HealthController.class);

    private static final int DB_VALIDATION_TIMEOUT_SECONDS = 2;

    private final DataSource dataSource;

    private final RedisConnectionFactory redisConnectionFactory;

    private final FileStorageHealthChecker storageHealthChecker;

    public HealthController(DataSource dataSource, RedisConnectionFactory redisConnectionFactory,
            FileStorageHealthChecker storageHealthChecker)
    {
        this.dataSource = dataSource;
        this.redisConnectionFactory = redisConnectionFactory;
        this.storageHealthChecker = storageHealthChecker;
    }

    @GetMapping("/live")
    public ResponseEntity<Map<String, Object>> live()
    {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "UP");
        return ResponseEntity.ok(body);
    }

    @GetMapping("/ready")
    public ResponseEntity<Map<String, Object>> ready()
    {
        boolean databaseUp = checkDatabase();
        boolean redisUp = checkRedis();
        String storageStatus = checkStorage();

        Map<String, String> components = new LinkedHashMap<>();
        components.put("db", databaseUp ? "UP" : "DOWN");
        components.put("redis", redisUp ? "UP" : "DOWN");
        components.put("storage", storageStatus);

        boolean ready = databaseUp && redisUp && !"DOWN".equals(storageStatus);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", ready ? "UP" : "DOWN");
        body.put("components", components);
        return ResponseEntity.status(ready ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }

    private String checkStorage()
    {
        try
        {
            return storageHealthChecker.check().name();
        }
        catch (Exception e)
        {
            log.warn("文件存储就绪探测失败: {}", e.getClass().getSimpleName());
            return "DOWN";
        }
    }

    private boolean checkDatabase()
    {
        try (Connection connection = dataSource.getConnection())
        {
            return connection.isValid(DB_VALIDATION_TIMEOUT_SECONDS);
        }
        catch (Exception e)
        {
            log.warn("数据库就绪探测失败: {}", e.getClass().getSimpleName());
            return false;
        }
    }

    private boolean checkRedis()
    {
        RedisConnection connection = null;
        try
        {
            connection = redisConnectionFactory.getConnection();
            return "PONG".equalsIgnoreCase(connection.ping());
        }
        catch (Exception e)
        {
            log.warn("Redis 就绪探测失败: {}", e.getClass().getSimpleName());
            return false;
        }
        finally
        {
            if (connection != null)
            {
                try
                {
                    connection.close();
                }
                catch (Exception e)
                {
                    log.warn("Redis 就绪探测连接关闭失败: {}", e.getClass().getSimpleName());
                }
            }
        }
    }
}
