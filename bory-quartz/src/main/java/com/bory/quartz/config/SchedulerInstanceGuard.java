package com.bory.quartz.config;

import java.net.InetAddress;
import java.time.Duration;
import java.util.List;
import jakarta.annotation.PostConstruct;
import org.quartz.Scheduler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 调度实例自检：心跳登记 + 多实例告警 + 非调度节点待机。
 *
 * <p>多实例同时开调度时，任务级互斥（见 AbstractJob）保证同一触发时刻只执行一次；
 * 本组件负责把「只应有一个调度节点」的部署约束显性化。</p>
 *
 * @author bory
 */
@Component
public class SchedulerInstanceGuard
{
    private static final Logger log = LoggerFactory.getLogger(SchedulerInstanceGuard.class);
    private static final String HEARTBEAT_PREFIX = "bory:scheduler:instance:";

    @Value("${bory.scheduler.enabled:true}")
    private boolean schedulerEnabled;

    @Value("${server.port:8080}")
    private int serverPort;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private Scheduler scheduler;

    @PostConstruct
    public void startupCheck()
    {
        if (!schedulerEnabled)
        {
            return;
        }
        registerHeartbeat();
        try (Cursor<String> cursor = stringRedisTemplate.scan(
                ScanOptions.scanOptions().match(HEARTBEAT_PREFIX + "*").count(100).build()))
        {
            List<String> others = cursor.stream()
                    .filter(key -> !key.equals(ownHeartbeatKey()))
                    .toList();
            if (!others.isEmpty())
            {
                log.error("检测到 {} 个其他调度实例在线({})：多实例调度已由任务级互斥兜底，但请按部署规范仅保留一个调度节点，其余节点设置 bory.scheduler.enabled=false",
                        others.size(), others);
            }
        }
        catch (Exception e)
        {
            log.warn("调度实例自检失败（不影响调度）：prefix={}", HEARTBEAT_PREFIX, e);
        }
    }

    @Scheduled(fixedDelay = 30000, initialDelay = 30000)
    public void heartbeat()
    {
        if (schedulerEnabled)
        {
            registerHeartbeat();
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void applySchedulerSwitch()
    {
        if (schedulerEnabled)
        {
            return;
        }
        try
        {
            scheduler.standby();
            log.warn("bory.scheduler.enabled=false：本节点调度器已待机，不触发任何定时任务");
        }
        catch (Exception e)
        {
            log.error("设置调度器待机失败", e);
        }
    }

    private void registerHeartbeat()
    {
        String heartbeatKey = ownHeartbeatKey();
        try
        {
            stringRedisTemplate.opsForValue().set(heartbeatKey,
                    String.valueOf(System.currentTimeMillis()), Duration.ofSeconds(90));
        }
        catch (Exception e)
        {
            log.warn("调度心跳写入失败：key={}", heartbeatKey, e);
        }
    }

    private String ownHeartbeatKey()
    {
        String host;
        try
        {
            host = InetAddress.getLocalHost().getHostName();
        }
        catch (Exception e)
        {
            log.warn("获取本机主机名失败，调度心跳键主机名回退为 unknown", e);
            host = "unknown";
        }
        return HEARTBEAT_PREFIX + host + ":" + serverPort + ":" + ProcessHandle.current().pid();
    }
}
