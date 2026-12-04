package com.bory.production.service.mrp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import com.bory.common.exception.ServiceException;
import com.bory.production.domain.MrpPlan;
import com.bory.production.domain.MrpPlanRun;
import com.bory.production.mapper.MrpPlanMapper;
import com.bory.production.mapper.MrpPlanRunMapper;
import com.bory.production.mapper.MrpRunLockMapper;
import com.bory.production.service.MrpRunRecorder;
import com.bory.system.service.IBusinessCodeService;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * MRP 全局闸门单测：单行锁互斥、陈旧持有接管、收尾释放。
 * <p>
 * 历史缺陷：全局互斥是「count(RUNNING) 通过后再插入」，检查与插入之间的竞态
 * 窗口会让两个计划同时运算。现在 start 先在 REQUIRES_NEW 事务里锁
 * mrp_run_lock 单行，本测试用动态代理替身验证分支行为。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
class MrpRunRecorderTest
{
    private static final long PLAN_ID = 6001L;

    private static final long STALE_RUN_ID = 5001L;

    @BeforeAll
    static void initTableInfo()
    {
        // 纯单测环境没有 MyBatis-Plus 上下文，LambdaUpdateWrapper 解析列前需先建表元数据缓存
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), MrpPlan.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), MrpPlanRun.class);
    }

    @Test
    @DisplayName("持有者仍是 RUNNING：拒绝启动，不插批次、不写持有")
    void runningHolderRejected() throws Exception
    {
        Fixture fixture = new Fixture();
        fixture.holder.set(STALE_RUN_ID);
        fixture.holderRun = run(STALE_RUN_ID, "RUNNING");

        ServiceException error = assertThrows(ServiceException.class,
                () -> fixture.recorder.start(PLAN_ID, "tester"));
        assertTrue(error.getMessage().contains("已有 MRP 运算批次在执行"), error.getMessage());
        assertEquals(0, fixture.inserted.size());
        assertEquals(0, fixture.holdCalls.get());
    }

    @Test
    @DisplayName("持有者已是终态：视为陈旧持有，接管并写新持有")
    void staleHolderTakenOver() throws Exception
    {
        Fixture fixture = new Fixture();
        fixture.holder.set(STALE_RUN_ID);
        fixture.holderRun = run(STALE_RUN_ID, "SUCCESS");

        MrpPlanRun started = fixture.recorder.start(PLAN_ID, "tester");

        assertNotNull(started.getId());
        assertEquals(1, fixture.inserted.size());
        assertEquals(1, fixture.holdCalls.get());
        assertEquals(started.getId(), fixture.heldRunId.get());
        assertEquals(PLAN_ID, fixture.heldPlanId.get());
    }

    @Test
    @DisplayName("闸门单行种子缺失：hold 影响 0 行时直接报错，提示执行迁移")
    void holdSeedMissingFails() throws Exception
    {
        Fixture fixture = new Fixture();
        fixture.holdResult = 0;

        ServiceException error = assertThrows(ServiceException.class,
                () -> fixture.recorder.start(PLAN_ID, "tester"));
        assertTrue(error.getMessage().contains("20261204"), error.getMessage());
    }

    @Test
    @DisplayName("成功收尾按 holder_run_id 条件释放闸门")
    void finishSuccessReleasesGate() throws Exception
    {
        Fixture fixture = new Fixture();

        fixture.recorder.finishSuccess(STALE_RUN_ID, PLAN_ID, null, "tester");

        assertEquals(1, fixture.releaseCalls.get());
        assertEquals(STALE_RUN_ID, fixture.releasedRunId.get());
    }

    @Test
    @DisplayName("失败收尾同样释放闸门")
    void finishFailureReleasesGate() throws Exception
    {
        Fixture fixture = new Fixture();

        fixture.recorder.finishFailure(STALE_RUN_ID, PLAN_ID, new IllegalStateException("boom"), "tester");

        assertEquals(1, fixture.releaseCalls.get());
        assertEquals(STALE_RUN_ID, fixture.releasedRunId.get());
    }

    private static MrpPlanRun run(long id, String status)
    {
        MrpPlanRun run = new MrpPlanRun();
        run.setId(id);
        run.setPlanId(PLAN_ID);
        run.setRunNo("MR-TEST-" + id);
        run.setStatus(status);
        run.setStartTime(LocalDateTime.now());
        return run;
    }

    /**
     * 替身夹具：全部 mapper 用动态代理按方法名分发，不依赖 Spring 与数据库。
     */
    private static class Fixture
    {
        final MrpRunRecorder recorder = new MrpRunRecorder();

        final AtomicReference<Long> holder = new AtomicReference<>();

        final AtomicReference<Long> heldRunId = new AtomicReference<>();

        final AtomicReference<Long> heldPlanId = new AtomicReference<>();

        final AtomicReference<Long> releasedRunId = new AtomicReference<>();

        final AtomicInteger holdCalls = new AtomicInteger();

        final AtomicInteger releaseCalls = new AtomicInteger();

        final List<MrpPlanRun> inserted = new ArrayList<>();

        MrpPlanRun holderRun;

        int holdResult = 1;

        Fixture() throws Exception
        {
            MrpRunLockMapper lockMapper = proxy(MrpRunLockMapper.class, (method, args) -> switch (method)
            {
                case "selectHolderForUpdate" -> holder.get();
                case "hold" ->
                {
                    heldRunId.set((Long) args[0]);
                    heldPlanId.set((Long) args[1]);
                    holdCalls.incrementAndGet();
                    yield holdResult;
                }
                case "release" ->
                {
                    releasedRunId.set((Long) args[0]);
                    releaseCalls.incrementAndGet();
                    yield 1;
                }
                default -> null;
            });
            MrpPlanRunMapper runMapper = proxy(MrpPlanRunMapper.class, (method, args) -> switch (method)
            {
                case "selectById" -> holderRun;
                case "selectCount" -> 0L;
                case "insert" ->
                {
                    inserted.add((MrpPlanRun) args[0]);
                    yield 1;
                }
                default -> 1;
            });
            MrpPlanMapper planMapper = proxy(MrpPlanMapper.class, (method, args) -> 1);
            IBusinessCodeService codeService = proxy(IBusinessCodeService.class,
                    (method, args) -> "MR-TEST-0001");

            inject(recorder, "runLockMapper", lockMapper);
            inject(recorder, "runMapper", runMapper);
            inject(recorder, "planMapper", planMapper);
            inject(recorder, "businessCodeService", codeService);
        }
    }

    @FunctionalInterface
    private interface Stub
    {
        Object invoke(String method, Object[] args) throws Exception;
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, Stub stub)
    {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type },
                (proxy, method, args) -> stub.invoke(method.getName(), args));
    }

    private static void inject(Object target, String field, Object value) throws Exception
    {
        Field declared = target.getClass().getDeclaredField(field);
        declared.setAccessible(true);
        declared.set(target, value);
    }
}
