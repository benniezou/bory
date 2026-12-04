package com.bory.mold.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.mold.domain.Mold;
import com.bory.mold.domain.MoldStatusLog;
import com.bory.mold.mapper.MoldMapper;
import com.bory.mold.mapper.MoldStatusLogMapper;
import com.bory.mold.service.impl.MoldStateServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 模具状态机单测：迁移表合法性、CAS 冲突、状态日志写入与同状态幂等。
 * <p>
 * Mapper 用动态代理替身，服务实例反射注入，不依赖数据库；
 * updateStatusCas 的 SQL 条件由 Mapper 负责，这里验证调用参数与分支。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
class MoldStateServiceTest
{
    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), Mold.class);
    }

    @Test
    @DisplayName("DRAFT → PENDING_ACCEPTANCE：CAS 更新并写状态日志（空来源归一为 MANUAL）")
    void changeWritesStatusLog()
    {
        List<MoldStatusLog> logs = new ArrayList<>();
        List<String> casTargets = new ArrayList<>();
        MoldStateServiceImpl service = service(mold("DRAFT"), 1, logs, casTargets);

        service.changeStatus(1001L, "PENDING_ACCEPTANCE", null, null, "提交验收", "tester");

        assertEquals(List.of("DRAFT:PENDING_ACCEPTANCE"), casTargets);
        assertEquals(1, logs.size());
        MoldStatusLog log = logs.get(0);
        assertEquals(1001L, log.getMoldId().longValue());
        assertEquals("DRAFT", log.getBeforeStatus());
        assertEquals("PENDING_ACCEPTANCE", log.getAfterStatus());
        assertEquals("MANUAL", log.getSourceType());
        assertEquals("提交验收", log.getChangeReason());
        assertEquals("tester", log.getCreateBy());
        assertNotNull(log.getCreateTime());
    }

    @Test
    @DisplayName("DRAFT 直接 AVAILABLE：非法迁移被拒，不写日志")
    void rejectsIllegalTransition()
    {
        List<MoldStatusLog> logs = new ArrayList<>();
        List<String> casTargets = new ArrayList<>();
        MoldStateServiceImpl service = service(mold("DRAFT"), 1, logs, casTargets);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1001L, "AVAILABLE", "MANUAL", null, "跳级", "tester"));

        assertTrue(ex.getMessage().contains("非法状态迁移"));
        assertTrue(ex.getMessage().contains("草稿"));
        assertTrue(ex.getMessage().contains("可用"));
        assertTrue(casTargets.isEmpty());
        assertTrue(logs.isEmpty());
    }

    @Test
    @DisplayName("SCRAPPED 不可逆：迁回 AVAILABLE 被拒")
    void scrappedIsTerminal()
    {
        MoldStateServiceImpl service = service(mold("SCRAPPED"), 1, new ArrayList<>(), new ArrayList<>());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1001L, "AVAILABLE", "MANUAL", null, "复活", "tester"));

        assertTrue(ex.getMessage().contains("非法状态迁移"));
    }

    @Test
    @DisplayName("CAS rows=0：并发改动被识别为状态冲突")
    void casFailureRaisesConflict()
    {
        List<MoldStatusLog> logs = new ArrayList<>();
        MoldStateServiceImpl service = service(mold("DRAFT"), 0, logs, new ArrayList<>());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.changeStatus(1001L, "PENDING_ACCEPTANCE", "MANUAL", null, "提交验收", "tester"));

        assertTrue(ex.getMessage().contains("已被其他人变更"));
        assertTrue(logs.isEmpty());
    }

    @Test
    @DisplayName("目标状态与当前相同时幂等返回：不做 CAS、不写日志")
    void sameStatusIsIdempotent()
    {
        List<MoldStatusLog> logs = new ArrayList<>();
        List<String> casTargets = new ArrayList<>();
        MoldStateServiceImpl service = service(mold("AVAILABLE"), 1, logs, casTargets);

        service.changeStatus(1001L, "AVAILABLE", "MANUAL", null, "重复提交", "tester");

        assertTrue(casTargets.isEmpty());
        assertTrue(logs.isEmpty());
    }

    @Test
    @DisplayName("未知目标状态被拒")
    void rejectsUnknownStatus()
    {
        MoldStateServiceImpl service = service(mold("DRAFT"), 1, new ArrayList<>(), new ArrayList<>());

        assertThrows(ServiceException.class,
                () -> service.changeStatus(1001L, "WHATEVER", "MANUAL", null, null, "tester"));
    }

    private static Mold mold(String status)
    {
        Mold mold = new Mold();
        mold.setId(1001L);
        mold.setMoldCode("M-001");
        mold.setStatus(status);
        return mold;
    }

    private static MoldStateServiceImpl service(Mold mold, int casRows, List<MoldStatusLog> logs,
            List<String> casTargets)
    {
        MoldStateServiceImpl service = new MoldStateServiceImpl();
        inject(service, "moldMapper", proxy(MoldMapper.class, (methodName, args) -> {
            switch (methodName)
            {
                case "selectByIdForUpdate":
                    return mold;
                case "updateStatusCas":
                    casTargets.add(args[1] + ":" + args[2]);
                    return casRows;
                default:
                    throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
            }
        }));
        inject(service, "moldStatusLogMapper", proxy(MoldStatusLogMapper.class, (methodName, args) -> {
            if ("insert".equals(methodName))
            {
                logs.add((MoldStatusLog) args[0]);
                return 1;
            }
            throw new UnsupportedOperationException("未预期的 Mapper 调用: " + methodName);
        }));
        return service;
    }

    private static void inject(Object target, String fieldName, Object value)
    {
        try
        {
            Field field = MoldStateServiceImpl.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException("注入替身失败: " + fieldName, e);
        }
    }

    @FunctionalInterface
    private interface FakeHandler
    {
        Object invoke(String methodName, Object[] args) throws Exception;
    }

    private static <T> T proxy(Class<T> type, FakeHandler handler)
    {
        InvocationHandler invocationHandler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class)
            {
                switch (method.getName())
                {
                    case "toString":
                        return type.getSimpleName() + "替身";
                    case "hashCode":
                        return System.identityHashCode(proxy);
                    case "equals":
                        return proxy == args[0];
                    default:
                        throw new UnsupportedOperationException(method.getName());
                }
            }
            return handler.invoke(method.getName(), args == null ? new Object[0] : args);
        };
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, invocationHandler));
    }
}
