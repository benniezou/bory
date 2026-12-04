package com.bory.mold.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.mold.domain.Mold;
import com.bory.mold.domain.MoldLifeRecord;
import com.bory.mold.domain.MoldStatusLog;
import com.bory.mold.domain.MoldTypeConfig;
import com.bory.mold.domain.dto.AdjustLifeDTO;
import com.bory.mold.domain.dto.ChangeDesignLifeDTO;
import com.bory.mold.domain.dto.MoldLifeRecordQuery;
import com.bory.mold.domain.dto.MoldWarningQuery;
import com.bory.mold.domain.dto.ReleaseLifeDTO;
import com.bory.mold.domain.vo.MoldLifeRecordVO;
import com.bory.mold.domain.vo.WarningRefreshResult;
import com.bory.mold.mapper.MoldLifeRecordMapper;
import com.bory.mold.mapper.MoldMapper;
import com.bory.mold.mapper.MoldStatusLogMapper;
import com.bory.mold.service.impl.MoldLifeServiceImpl;
import com.bory.mold.support.MoldLifeLevels;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 寿命调整/设计寿命/放行/预警刷新单测（design §5.4 / §7.3 / §9）
 * <p>
 * 覆盖：调整越界与同步回写、锁定态不自动解锁、设计寿命重算与留痕幂等、
 * 放行额度累加与条件解锁、预警排序条件、任务刷新等级与兜底锁定的幂等。
 * Mapper/外部服务用动态代理替身，服务实例反射注入，不依赖数据库与 Spring 容器。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
class MoldLifeServiceTest
{
    private static final Set<String> LEVELS = Set.of(
            MoldLifeLevels.NONE, MoldLifeLevels.WARNING, MoldLifeLevels.ALARM, MoldLifeLevels.CRITICAL);

    @BeforeAll
    static void initLambdaCache()
    {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        TableInfoHelper.initTableInfo(assistant, Mold.class);
        TableInfoHelper.initTableInfo(assistant, MoldLifeRecord.class);
    }

    @Test
    @DisplayName("人工调整 +50：写 ADJUST:<雪花> 台账，current/remaining/rate 同步，不触发状态变更")
    void adjustIncreaseWritesRecordAndSyncsLifeColumns()
    {
        Fixture fx = new Fixture();

        MoldLifeRecord record = service(fx).adjustLife(adjustDto(new BigDecimal("50"), "试模补录"), "tester");

        assertNotNull(record.getId());
        assertEquals("ADJUST", record.getChangeType());
        assertEquals("MANUAL", record.getSourceType());
        assertEquals("ADJUST:" + record.getId(), record.getIdemKey());
        assertEquals("ADJUST:" + record.getId(), record.getSourceRef());
        assertEquals(0, new BigDecimal("50").compareTo(record.getChangeQty()));
        assertEquals(0, new BigDecimal("700").compareTo(record.getBeforeLife()));
        assertEquals(0, new BigDecimal("750").compareTo(record.getAfterLife()));
        assertEquals("OUTPUT_QTY", record.getLifeMethod());
        assertEquals("试模补录", record.getReason());
        assertEquals(1, fx.lifeRecords.size());

        assertTrue(fx.moldWrapper.getSqlSet().contains("current_life"));
        assertTrue(fx.moldWrapper.getSqlSet().contains("remaining_life"));
        assertTrue(fx.moldWrapper.getSqlSet().contains("life_rate"));
        assertTrue(fx.moldWrapper.getSqlSet().contains("life_warning_level"));
        assertNumber(fx.moldWrapper, "750");
        assertNumber(fx.moldWrapper, "250");
        assertNumber(fx.moldWrapper, "75.0000");
        assertEquals("WARNING", fx.mold.getLifeWarningLevel());
        // 不自动解锁/锁定：调整只改数值
        assertTrue(fx.stateCalls.isEmpty());
    }

    @Test
    @DisplayName("人工调整 -200：寿命回退，等级降到 NONE")
    void adjustDecreaseRollsBackLife()
    {
        Fixture fx = new Fixture();

        MoldLifeRecord record = service(fx).adjustLife(adjustDto(new BigDecimal("-200"), "读数录错"), "tester");

        assertEquals(0, new BigDecimal("-200").compareTo(record.getChangeQty()));
        assertEquals(0, new BigDecimal("500").compareTo(record.getAfterLife()));
        assertNumber(fx.moldWrapper, "500");
        assertNumber(fx.moldWrapper, "50.0000");
        assertEquals("NONE", fx.mold.getLifeWarningLevel());
        assertTrue(fx.stateCalls.isEmpty());
    }

    @Test
    @DisplayName("调整 -1000 导致累计寿命为负：拒绝且不写台账/不更新")
    void adjustBelowZeroRejected()
    {
        Fixture fx = new Fixture();

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).adjustLife(adjustDto(new BigDecimal("-1000"), "巨额冲减"), "tester"));

        assertTrue(ex.getMessage().contains("不能为负数"));
        assertTrue(fx.lifeRecords.isEmpty());
        assertEquals(0, fx.moldUpdates);
        assertTrue(fx.stateCalls.isEmpty());
    }

    @Test
    @DisplayName("调整数量为 0：拒绝")
    void adjustZeroRejected()
    {
        Fixture fx = new Fixture();

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).adjustLife(adjustDto(BigDecimal.ZERO, "无效调整"), "tester"));

        assertTrue(ex.getMessage().contains("不能为0"));
        assertTrue(fx.lifeRecords.isEmpty());
    }

    @Test
    @DisplayName("LOCKED 模具调整后仍保持锁定：解锁必须走放行")
    void adjustKeepsLockedStatus()
    {
        Fixture fx = new Fixture();
        fx.mold.setStatus("LOCKED");

        service(fx).adjustLife(adjustDto(new BigDecimal("10"), "补录"), "tester");

        assertEquals("LOCKED", fx.mold.getStatus());
        assertTrue(fx.stateCalls.isEmpty());
        assertEquals(1, fx.moldUpdates);
    }

    @Test
    @DisplayName("修改设计寿命 1000→2000：remaining/rate/warning_life 重算并写 before==after 状态日志")
    void changeDesignLifeRecalculatesBaselineAndLogs()
    {
        Fixture fx = new Fixture();

        Mold result = service(fx).changeDesignLife(designDto(new BigDecimal("2000"), "客户延长寿命要求"), "tester");

        assertEquals(0, new BigDecimal("2000").compareTo(result.getDesignLife()));
        assertEquals(0, new BigDecimal("1300").compareTo(result.getRemainingLife()));
        assertEquals(0, new BigDecimal("35.0000").compareTo(result.getLifeRate()));
        assertEquals(0, new BigDecimal("1400.000").compareTo(result.getWarningLife()));
        assertEquals("NONE", result.getLifeWarningLevel());
        assertEquals("AVAILABLE", result.getStatus());

        assertTrue(fx.moldWrapper.getSqlSet().contains("design_life"));
        assertTrue(fx.moldWrapper.getSqlSet().contains("warning_life"));
        assertNumber(fx.moldWrapper, "2000");
        assertNumber(fx.moldWrapper, "1400.000");
        assertNumber(fx.moldWrapper, "35.0000");

        assertEquals(1, fx.statusLogs.size());
        MoldStatusLog statusLog = fx.statusLogs.get(0);
        assertEquals("AVAILABLE", statusLog.getBeforeStatus());
        assertEquals("AVAILABLE", statusLog.getAfterStatus());
        assertEquals("MANUAL", statusLog.getSourceType());
        assertTrue(statusLog.getChangeReason().contains("1000 → 2000"));
        assertTrue(statusLog.getChangeReason().contains("原因：客户延长寿命要求"));
        // 不改变状态（不自动解锁）
        assertTrue(fx.stateCalls.isEmpty());
    }

    @Test
    @DisplayName("设计寿命与库内相同：幂等返回，不更新也不重复留痕")
    void changeDesignLifeSameValueIsIdempotent()
    {
        Fixture fx = new Fixture();

        Mold result = service(fx).changeDesignLife(designDto(new BigDecimal("1000.000"), "无变化"), "tester");

        assertEquals(0, new BigDecimal("1000").compareTo(result.getDesignLife()));
        assertEquals(0, fx.moldUpdates);
        assertTrue(fx.statusLogs.isEmpty());
        assertTrue(fx.stateCalls.isEmpty());
    }

    @Test
    @DisplayName("设计寿命 ≤0：拒绝")
    void changeDesignLifeRejectsNonPositive()
    {
        Fixture fx = new Fixture();

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).changeDesignLife(designDto(BigDecimal.ZERO, "非法基线"), "tester"));

        assertTrue(ex.getMessage().contains("必须大于0"));
        assertEquals(0, fx.moldUpdates);
        assertTrue(fx.statusLogs.isEmpty());
    }

    @Test
    @DisplayName("LOCKED 放行足额：额度累加并恢复 AVAILABLE，状态日志含放行量/审批人/原因")
    void releaseUnlocksWhenQuotaCoversOverrun()
    {
        Fixture fx = new Fixture();
        fx.mold.setStatus("LOCKED");
        fx.mold.setCurrentLife(new BigDecimal("1050"));

        Mold result = service(fx).releaseLife(5001L, releaseDto(new BigDecimal("100"), "客户同意带病生产"),
                "approver");

        assertEquals(0, new BigDecimal("100").compareTo(result.getLifeReleaseQty()));
        assertEquals("AVAILABLE", result.getStatus());
        assertTrue(fx.moldWrapper.getSqlSet().contains("life_release_qty"));
        assertNumber(fx.moldWrapper, "100");

        assertEquals(List.of("AVAILABLE|MANUAL|null"), fx.stateCalls);
        assertTrue(fx.stateReason.contains("超寿命放行 +100"));
        assertTrue(fx.stateReason.contains("累计放行 100"));
        assertTrue(fx.stateReason.contains("审批人：approver"));
        assertTrue(fx.stateReason.contains("原因：客户同意带病生产"));
        assertTrue(fx.statusLogs.isEmpty());
    }

    @Test
    @DisplayName("多次放行额度累加：仍未覆盖超寿命量时保持 LOCKED 并留痕")
    void releaseAccumulatesAndStaysLockedWhenStillShort()
    {
        Fixture fx = new Fixture();
        fx.mold.setStatus("LOCKED");
        fx.mold.setCurrentLife(new BigDecimal("1200"));
        fx.mold.setLifeReleaseQty(new BigDecimal("100"));

        Mold result = service(fx).releaseLife(5001L, releaseDto(new BigDecimal("50"), "追加放行"), "approver");

        assertEquals(0, new BigDecimal("150").compareTo(result.getLifeReleaseQty()));
        assertEquals("LOCKED", result.getStatus());
        assertNumber(fx.moldWrapper, "150");
        assertTrue(fx.stateCalls.isEmpty());

        assertEquals(1, fx.statusLogs.size());
        MoldStatusLog statusLog = fx.statusLogs.get(0);
        assertEquals("LOCKED", statusLog.getBeforeStatus());
        assertEquals("LOCKED", statusLog.getAfterStatus());
        assertTrue(statusLog.getChangeReason().contains("累计放行 150"));
        assertTrue(statusLog.getChangeReason().contains("保持锁定"));
    }

    @Test
    @DisplayName("非锁定态放行：只累加额度并留痕，状态不变")
    void releaseOnNonLockedMoldKeepsStatus()
    {
        Fixture fx = new Fixture();
        fx.mold.setCurrentLife(new BigDecimal("900"));

        Mold result = service(fx).releaseLife(5001L, releaseDto(new BigDecimal("100"), "提前备案"), "approver");

        assertEquals(0, new BigDecimal("100").compareTo(result.getLifeReleaseQty()));
        assertEquals("AVAILABLE", result.getStatus());
        assertTrue(fx.stateCalls.isEmpty());
        assertEquals(1, fx.statusLogs.size());
        assertTrue(fx.statusLogs.get(0).getChangeReason().contains("无需解锁"));
    }

    @Test
    @DisplayName("放行数量 ≤0：拒绝")
    void releaseRejectsNonPositiveQty()
    {
        Fixture fx = new Fixture();
        fx.mold.setStatus("LOCKED");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service(fx).releaseLife(5001L, releaseDto(BigDecimal.ZERO, "非法放行"), "approver"));

        assertTrue(ex.getMessage().contains("必须大于0"));
        assertEquals(0, fx.moldUpdates);
        assertTrue(fx.stateCalls.isEmpty());
    }

    @Test
    @DisplayName("预警刷新：等级按阈值升级、超寿命 AVAILABLE 兜底锁定，重复执行幂等")
    void refreshUpdatesLevelsAndLocksOverrunIdempotently()
    {
        Fixture fx = new Fixture();
        Mold warning = lifeMold("AVAILABLE");
        warning.setId(5001L);
        warning.setCurrentLife(new BigDecimal("900"));
        warning.setLifeWarningLevel("NONE");
        Mold overrun = lifeMold("AVAILABLE");
        overrun.setId(5002L);
        overrun.setCurrentLife(new BigDecimal("1100"));
        overrun.setLifeWarningLevel("NONE");
        Mold locked = lifeMold("LOCKED");
        locked.setId(5003L);
        locked.setCurrentLife(new BigDecimal("1200"));
        locked.setLifeWarningLevel("CRITICAL");
        Mold noBaseline = lifeMold("DRAFT");
        noBaseline.setId(5004L);
        noBaseline.setDesignLife(BigDecimal.ZERO);
        fx.scanMolds.addAll(List.of(warning, overrun, locked, noBaseline));

        WarningRefreshResult first = service(fx).refreshWarningLevels();

        assertEquals(4, first.scanned());
        assertEquals(2, first.levelUpdated());
        assertEquals(1, first.locked());
        assertEquals("ALARM", warning.getLifeWarningLevel());
        assertEquals("CRITICAL", overrun.getLifeWarningLevel());
        assertEquals("LOCKED", overrun.getStatus());
        assertEquals(List.of("LOCKED|MANUAL|null"), fx.stateCalls);
        assertEquals(2, fx.moldUpdates);

        // 同一时刻重复执行：等级未变不更新，状态已锁定不再写日志
        WarningRefreshResult second = service(fx).refreshWarningLevels();

        assertEquals(4, second.scanned());
        assertEquals(0, second.levelUpdated());
        assertEquals(0, second.locked());
        assertEquals(2, fx.moldUpdates);
        assertEquals(1, fx.stateCalls.size());
    }

    @Test
    @DisplayName("台账分页：按时间倒序，行内补模具编号/名称快照")
    void selectRecordPageFillsMoldBriefAndOrdersByTime()
    {
        Fixture fx = new Fixture();
        MoldLifeRecord record = new MoldLifeRecord();
        record.setId(6001L);
        record.setMoldId(5001L);
        record.setChangeType("ADJUST");
        record.setCreateTime(new Date());
        fx.recordPage = new Page<>(1, 10);
        fx.recordPage.setRecords(List.of(record));
        fx.moldBatch.add(fx.mold);
        MoldLifeRecordQuery query = new MoldLifeRecordQuery();
        query.setMoldId(5001L);
        query.setChangeType("ADJUST");
        query.setBeginTime("2026-12-01");
        query.setEndTime("2026-12-05");

        IPage<MoldLifeRecordVO> page = service(fx).selectRecordPage(new Page<>(1, 10), query);

        assertEquals(1, page.getRecords().size());
        assertEquals("MU-001", page.getRecords().get(0).getMoldCode());
        assertEquals("一号模具", page.getRecords().get(0).getMoldName());
        assertTrue(fx.recordWrapper.getSqlSegment().contains("create_time >="));
        assertTrue(fx.recordWrapper.getSqlSegment().contains("create_time <"));
        assertTrue(fx.recordWrapper.getSqlSegment().contains("ORDER BY create_time DESC"));
    }

    @Test
    @DisplayName("预警列表：默认只取 WARNING/ALARM/CRITICAL，按等级 FIELD 排序")
    void selectWarningPageOrdersByLevel()
    {
        Fixture fx = new Fixture();
        fx.warningPage = new Page<>(1, 10);
        fx.warningPage.setRecords(List.of(fx.mold));

        service(fx).selectWarningPage(new Page<>(1, 10), new MoldWarningQuery());

        assertTrue(fx.warningWrapper.getSqlSegment().contains("life_warning_level IN"));
        assertTrue(fx.warningWrapper.getSqlSegment().contains(
                "ORDER BY FIELD(life_warning_level, 'CRITICAL', 'ALARM', 'WARNING') ASC, life_rate DESC, id DESC"));

        MoldWarningQuery levelQuery = new MoldWarningQuery();
        levelQuery.setLifeWarningLevel("ALARM");
        service(fx).selectWarningPage(new Page<>(1, 10), levelQuery);
        assertTrue(fx.warningWrapper.getSqlSegment().contains("life_warning_level ="));
    }

    // ---------- 夹具 ----------

    private static class Fixture
    {
        private final Mold mold = lifeMold("AVAILABLE");
        private final List<Mold> scanMolds = new ArrayList<>();
        private final List<Mold> moldBatch = new ArrayList<>();
        private final List<MoldLifeRecord> lifeRecords = new ArrayList<>();
        private final List<MoldStatusLog> statusLogs = new ArrayList<>();
        private final List<String> stateCalls = new ArrayList<>();
        private String stateReason;
        private LambdaUpdateWrapper<Mold> moldWrapper;
        private int moldUpdates;
        private Page<MoldLifeRecord> recordPage = new Page<>();
        private LambdaQueryWrapper<MoldLifeRecord> recordWrapper;
        private Page<Mold> warningPage = new Page<>();
        private LambdaQueryWrapper<Mold> warningWrapper;
        private final List<MoldTypeConfig> typeConfigs = List.of(typeConfig());
    }

    private static Mold lifeMold(String status)
    {
        Mold mold = new Mold();
        mold.setId(5001L);
        mold.setMoldCode("MU-001");
        mold.setMoldName("一号模具");
        mold.setTypeCode("INJECTION");
        mold.setStatus(status);
        mold.setEnabled(1);
        mold.setLifeMethod("OUTPUT_QTY");
        mold.setDesignLife(new BigDecimal("1000"));
        mold.setCurrentLife(new BigDecimal("700"));
        mold.setRemainingLife(new BigDecimal("300"));
        mold.setLifeRate(new BigDecimal("70.0000"));
        mold.setLifeReleaseQty(BigDecimal.ZERO);
        mold.setLifeWarningLevel("NONE");
        return mold;
    }

    private static MoldTypeConfig typeConfig()
    {
        MoldTypeConfig config = new MoldTypeConfig();
        config.setTypeCode("INJECTION");
        config.setWarningRate(new BigDecimal("70"));
        config.setAlarmRate(new BigDecimal("85"));
        config.setCriticalRate(new BigDecimal("95"));
        return config;
    }

    private static AdjustLifeDTO adjustDto(BigDecimal changeQty, String reason)
    {
        AdjustLifeDTO dto = new AdjustLifeDTO();
        dto.setMoldId(5001L);
        dto.setChangeQty(changeQty);
        dto.setReason(reason);
        return dto;
    }

    private static ChangeDesignLifeDTO designDto(BigDecimal designLife, String reason)
    {
        ChangeDesignLifeDTO dto = new ChangeDesignLifeDTO();
        dto.setMoldId(5001L);
        dto.setDesignLife(designLife);
        dto.setReason(reason);
        return dto;
    }

    private static ReleaseLifeDTO releaseDto(BigDecimal qty, String reason)
    {
        ReleaseLifeDTO dto = new ReleaseLifeDTO();
        dto.setQty(qty);
        dto.setReason(reason);
        return dto;
    }

    @SuppressWarnings("unchecked")
    private static MoldLifeServiceImpl service(Fixture fx)
    {
        MoldLifeServiceImpl service = new MoldLifeServiceImpl();
        inject(service, "moldMapper", proxy(MoldMapper.class, (name, args) -> {
            switch (name)
            {
                case "selectByIdForUpdate":
                    return fx.mold;
                case "selectBatchIds":
                    return fx.moldBatch;
                case "selectList":
                    return fx.scanMolds;
                case "selectPage":
                    fx.warningWrapper = (LambdaQueryWrapper<Mold>) args[1];
                    return fx.warningPage;
                case "update":
                    fx.moldWrapper = (LambdaUpdateWrapper<Mold>) args[1];
                    fx.moldUpdates++;
                    applyWarningLevel(fx, fx.moldWrapper);
                    return 1;
                default:
                    throw new UnsupportedOperationException("未预期的 Mapper 调用: " + name);
            }
        }));
        inject(service, "moldLifeRecordMapper", proxy(MoldLifeRecordMapper.class, (name, args) -> {
            switch (name)
            {
                case "insert":
                    fx.lifeRecords.add((MoldLifeRecord) args[0]);
                    return 1;
                case "selectPage":
                    fx.recordWrapper = (LambdaQueryWrapper<MoldLifeRecord>) args[1];
                    return fx.recordPage;
                default:
                    throw new UnsupportedOperationException("未预期的 Mapper 调用: " + name);
            }
        }));
        inject(service, "moldStatusLogMapper", proxy(MoldStatusLogMapper.class, (name, args) -> {
            if ("insert".equals(name))
            {
                fx.statusLogs.add((MoldStatusLog) args[0]);
                return 1;
            }
            throw new UnsupportedOperationException("未预期的 Mapper 调用: " + name);
        }));
        inject(service, "moldStateService", proxy(IMoldStateService.class, (name, args) -> {
            if ("changeStatus".equals(name))
            {
                fx.stateCalls.add(args[1] + "|" + args[2] + "|" + args[3]);
                fx.stateReason = (String) args[4];
                for (Mold candidate : allMolds(fx))
                {
                    if (candidate.getId().equals(args[0]))
                    {
                        candidate.setStatus((String) args[1]);
                    }
                }
                return null;
            }
            throw new UnsupportedOperationException("未预期的服务调用: " + name);
        }));
        inject(service, "moldTypeConfigService", proxy(IMoldTypeConfigService.class, (name, args) ->
        {
            if ("selectTypeList".equals(name))
            {
                return fx.typeConfigs;
            }
            throw new UnsupportedOperationException("未预期的服务调用: " + name);
        }));
        return service;
    }

    /** 模拟预警等级更新：从 update wrapper 参数中还原 (id, level) 并回写到夹具对象 */
    private static void applyWarningLevel(Fixture fx, LambdaUpdateWrapper<Mold> wrapper)
    {
        // 参数映射在首次渲染 SQL 片段时才填充，替身需先触发一次
        wrapper.getSqlSet();
        wrapper.getSqlSegment();
        Long moldId = null;
        String level = null;
        for (Object value : wrapper.getParamNameValuePairs().values())
        {
            if (value instanceof Long)
            {
                moldId = (Long) value;
            }
            if (value instanceof String && LEVELS.contains(value))
            {
                level = (String) value;
            }
        }
        if (moldId == null || level == null)
        {
            return;
        }
        for (Mold candidate : allMolds(fx))
        {
            if (moldId.equals(candidate.getId()))
            {
                candidate.setLifeWarningLevel(level);
            }
        }
    }

    private static List<Mold> allMolds(Fixture fx)
    {
        List<Mold> molds = new ArrayList<>(fx.scanMolds);
        if (!molds.contains(fx.mold))
        {
            molds.add(fx.mold);
        }
        return molds;
    }

    private static void assertNumber(LambdaUpdateWrapper<Mold> wrapper, String expected)
    {
        boolean matched = wrapper.getParamNameValuePairs().values().stream()
                .filter(BigDecimal.class::isInstance)
                .map(BigDecimal.class::cast)
                .anyMatch(value -> value.compareTo(new BigDecimal(expected)) == 0);
        assertTrue(matched, "未找到期望的寿命数值：" + expected);
    }

    private static void inject(Object target, String fieldName, Object value)
    {
        try
        {
            Field field = MoldLifeServiceImpl.class.getDeclaredField(fieldName);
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
