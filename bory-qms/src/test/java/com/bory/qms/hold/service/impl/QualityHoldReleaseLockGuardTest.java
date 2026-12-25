package com.bory.qms.hold.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.hold.domain.QualityHold;
import com.bory.qms.hold.domain.QualityHoldEvent;
import com.bory.qms.hold.domain.dto.HoldReleaseDTO;
import com.bory.qms.hold.mapper.QualityHoldEventMapper;
import com.bory.qms.hold.mapper.QualityHoldMapper;
import com.bory.qms.noncon.mapper.NonconformanceMapper;
import com.bory.qms.outbox.service.IQualityOutboxService;
import com.bory.qms.statuslog.service.IStatusLogService;
import com.bory.system.service.IBusinessCodeService;

/**
 * N-216：冻结释放/取消的「锁定读 + 条件更新查行数」守卫锚点。
 * <p>
 * 竞态本体：表 {@code qm_quality_hold} 无 version 列、全仓未注册乐观锁拦截器，
 * 原实现走 {@code selectById} 裸读 + {@code updateById} 盲写且不查影响行数，
 * 两条并发释放会丢失更新（账面仍是部分释放，实际放行量超过冻结量）。
 * </p>
 * <p>
 * 打桩刻意<b>不按方法名硬编码</b>新 API：{@code holdMapper} 用按调用名分派的默认应答，
 * 记录写路径实际用了哪个读法、并让「裸读」与「锁内重读」返回不同的行。这样修复前是真红
 * （读到陈旧行 → 超释放漏判；盲写 → 0 行不抛），修复后转绿，且把锁内读退回裸读、
 * 把条件更新退回盲写这两种退化都会被打红。
 * </p>
 */
class QualityHoldReleaseLockGuardTest
{
    private QualityHoldMapper holdMapper;
    private QualityHoldEventMapper eventMapper;
    private IQualityOutboxService outboxService;
    private IStatusLogService statusLogService;
    private QualityHoldServiceImpl service;

    /** 锁内重读到的行（真值）：已释放 25，再放 10 必超 */
    private QualityHold lockedRow;
    /** 无锁裸读到的行（陈旧）：已释放 0，放 10 看起来合法 */
    private QualityHold staleRow;
    /** update/updateById 的影响行数 */
    private int writeRows = 1;
    private final List<String> holdWrites = new ArrayList<>();
    private final List<String> holdReads = new ArrayList<>();

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, QualityHold.class);
        TableInfoHelper.initTableInfo(assistant, QualityHoldEvent.class);
    }

    private QualityHold row(String releasedQty, String status)
    {
        QualityHold hold = new QualityHold();
        hold.setId(5L);
        hold.setHoldNo("QH-2026-001");
        hold.setHoldQty(new BigDecimal("30"));
        hold.setReleasedQty(new BigDecimal(releasedQty));
        hold.setHoldStatus(status);
        return hold;
    }

    @BeforeEach
    void setUp() throws Exception
    {
        // 默认锁内行是「可合法释放」的，只有超释放用例把锁内值改成接近用满
        lockedRow = row("0", QualityStatus.HoldStatus.HELD);
        staleRow = row("0", QualityStatus.HoldStatus.HELD);

        holdMapper = mock(QualityHoldMapper.class, invocation ->
        {
            String name = invocation.getMethod().getName();
            if (name.startsWith("selectById"))
            {
                holdReads.add(name);
                return name.contains("ForUpdate") ? lockedRow : staleRow;
            }
            if (name.equals("update") || name.equals("updateById"))
            {
                holdWrites.add(name);
                return writeRows;
            }
            return org.mockito.Mockito.RETURNS_DEFAULTS.answer(invocation);
        });
        eventMapper = mock(QualityHoldEventMapper.class);
        when(eventMapper.selectCount(any())).thenReturn(0L);
        when(eventMapper.insert(any(QualityHoldEvent.class))).thenAnswer(invocation ->
        {
            invocation.getArgument(0, QualityHoldEvent.class).setId(9100L);
            return 1;
        });
        outboxService = mock(IQualityOutboxService.class);
        statusLogService = mock(IStatusLogService.class);

        service = new QualityHoldServiceImpl();
        inject(service, "holdMapper", holdMapper);
        inject(service, "eventMapper", eventMapper);
        inject(service, "ncrMapper", mock(NonconformanceMapper.class));
        inject(service, "statusLogService", statusLogService);
        inject(service, "outboxService", outboxService);
        inject(service, "businessCodeService", mock(IBusinessCodeService.class));
    }

    private static void inject(Object target, String field, Object value) throws Exception
    {
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass())
        {
            try
            {
                Field f = c.getDeclaredField(field);
                f.setAccessible(true);
                f.set(target, value);
                return;
            }
            catch (NoSuchFieldException ignored)
            {
                // 继续向父类找
            }
        }
        throw new NoSuchFieldException(field);
    }

    private HoldReleaseDTO dto(String qty)
    {
        HoldReleaseDTO dto = new HoldReleaseDTO();
        dto.setHoldId(5L);
        dto.setReleaseQty(new BigDecimal(qty));
        dto.setReason("复检合格");
        return dto;
    }

    /** ① 释放必须用锁定读取冻结行，退回裸 {@code selectById} 即打红 */
    @Test
    void releaseLoadsHoldUnderRowLock()
    {
        service.release(dto("10"), 9L);

        assertEquals(List.of("selectByIdForUpdate"), holdReads,
                "释放应在行锁内重读冻结记录，实际读法=" + holdReads);
    }

    /** ① 取消同理：取消是终态写入，陈旧读会放过本应拒绝的重复操作 */
    @Test
    void cancelLoadsHoldUnderRowLock()
    {
        service.cancel(5L, "客户取消", 9L);

        assertEquals(List.of("selectByIdForUpdate"), holdReads,
                "取消应在行锁内重读冻结记录，实际读法=" + holdReads);
    }

    /** ① 超释放判定取锁内值：陈旧行看着合法、锁内行已接近用满，必须拒 */
    @Test
    void releaseOverReleaseGuardJudgedFromLockedRow()
    {
        lockedRow = row("25", QualityStatus.HoldStatus.PARTIAL_RELEASE);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.release(dto("10"), 9L));

        assertTrue(ex.getMessage().contains("累计释放数量超过冻结数量"),
                "应命中超释放拦截，实际=" + ex.getMessage());
        assertEquals(List.of("selectByIdForUpdate"), holdReads, "超释放判定不得建立在裸读之上");
        assertTrue(holdWrites.isEmpty(), "已拒绝的释放不得写库");
        verify(eventMapper, never()).insert(any(QualityHoldEvent.class));
        verify(outboxService, never()).enqueue(any(), any(), any(), any(), any());
    }

    /** ② 更新影响 0 行必抛：并发对手已改这行，静默返回就是丢失更新 */
    @Test
    void releaseFailsLoudWhenUpdateTouchesNoRow()
    {
        writeRows = 0;

        ServiceException ex = assertThrows(ServiceException.class, () -> service.release(dto("10"), 9L));

        assertTrue(ex.getMessage().contains("已被他人变更"), "应提示刷新重试，实际=" + ex.getMessage());
        assertEquals(List.of("selectByIdForUpdate"), holdReads);
        verify(eventMapper, never()).insert(any(QualityHoldEvent.class));
        verify(outboxService, never()).enqueue(any(), any(), any(), any(), any());
        verify(statusLogService, never()).log(any(), any(), any(), any(), any(), any());
    }

    /** ② 取消侧同一守卫 */
    @Test
    void cancelFailsLoudWhenUpdateTouchesNoRow()
    {
        writeRows = 0;

        assertThrows(ServiceException.class, () -> service.cancel(5L, "客户取消", 9L));

        assertTrue(holdWrites.contains("update"), "取消应走条件更新，实际写法=" + holdWrites);
        verify(eventMapper, never()).insert(any(QualityHoldEvent.class));
        verify(statusLogService, never()).log(any(), any(), any(), any(), any(), any());
    }

    /** ② 条件更新带旧值：状态与已释放量都要进 where，否则等于只查行数不防改值 */
    @Test
    void releaseConditionalUpdateCarriesOldStatusAndOldReleasedQty()
    {
        lockedRow = row("25", QualityStatus.HoldStatus.PARTIAL_RELEASE);

        service.release(dto("3"), 9L);

        ArgumentCaptor<AbstractWrapper> captor = ArgumentCaptor.forClass(AbstractWrapper.class);
        verify(holdMapper, times(1)).update(any(), captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = captor.getValue();
        String sql = wrapper.getSqlSegment();
        Collection<Object> params = wrapper.getParamNameValuePairs().values();

        assertTrue(sql.contains("hold_status"), "where 段应含状态旧值，实际=" + sql);
        assertTrue(sql.contains("released_qty"), "where 段应含已释放量旧值，实际=" + sql);
        assertTrue(sql.contains("id"), "where 段应含主键，实际=" + sql);
        assertTrue(params.contains(QualityStatus.HoldStatus.PARTIAL_RELEASE),
                "状态旧值应为读到的 PARTIAL_RELEASE，实际参数=" + params);
        assertTrue(params.stream().anyMatch(p -> p instanceof BigDecimal
                && ((BigDecimal) p).compareTo(new BigDecimal("25")) == 0),
                "已释放量旧值应为锁内读到的 25，实际参数=" + params);
    }

    /** ③ 事件号不再另加自拼风险：release/cancel 只在更新成功后写事件，锁段内串行 */
    @Test
    void writePathsUseConditionalUpdateOnlyAndGuardEventInsert() throws IOException
    {
        String impl = read("src/main/java/com/bory/qms/hold/service/impl/QualityHoldServiceImpl.java");
        String release = between(impl, "public void release(", "\n    @Override");
        String cancel = between(impl, "public void cancel(", "\n    private Long insertEvent");

        for (String body : List.of(release, cancel))
        {
            assertTrue(body.contains("getForUpdate("), "写路径应走锁定读辅助方法");
            assertFalse(body.contains(" = get("), "写路径不得用无锁读装冻结行");
            assertFalse(body.contains("holdMapper.updateById("), "写路径不得残留盲写 updateById");
            assertTrue(body.contains("!= 1"), "写路径必须断言影响行数");
        }
        assertFalse(impl.contains("holdMapper.updateById("), "整文件不应再有 updateById 盲写");
        assertTrue(impl.contains("holdMapper.selectByIdForUpdate(id)"), "锁定读辅助方法须落到 for update 语句");
        for (String body : List.of(release, cancel))
        {
            int updateAt = body.indexOf("holdMapper.update(");
            int insertAt = body.indexOf("insertEvent(hold,");
            assertTrue(updateAt > 0 && insertAt > updateAt, "事件写入必须排在条件更新成功之后");
        }
    }

    /** ① Mapper 侧锁读形态：同模块 InspectionTaskMapper 的 for update 纪律 */
    @Test
    void holdMapperExposesLockingReadOnHoldTable()
    {
        Method method = null;
        for (Method declared : QualityHoldMapper.class.getDeclaredMethods())
        {
            if ("selectByIdForUpdate".equals(declared.getName()))
            {
                method = declared;
            }
        }
        assertTrue(method != null, "QualityHoldMapper 应声明 selectByIdForUpdate(Long)，锁定读是超释放判定的前提");
        assertEquals(QualityHold.class, method.getReturnType(), "锁读应返回冻结记录本体");

        Select select = annotation(method, Select.class);
        String sql = String.join(" ", select.value()).replaceAll("\\s+", " ").trim().toLowerCase();
        assertTrue(sql.startsWith("select * from qm_quality_hold where id = #{id}"),
                "锁读应按主键取整行，实际=" + sql);
        assertTrue(sql.endsWith("for update"), "锁读必须以 for update 结尾，实际=" + sql);
    }

    /** 反向锚点：两条写路径都必须在事务里，否则行锁随语句结束即释放 */
    @Test
    void releaseAndCancelStayInsideRollbackForTransactional() throws Exception
    {
        for (String name : List.of("release", "cancel"))
        {
            Method method = List.of(QualityHoldServiceImpl.class.getDeclaredMethods()).stream()
                    .filter(m -> m.getName().equals(name))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("方法签名变更：" + name));
            org.springframework.transaction.annotation.Transactional tx =
                    method.getAnnotation(org.springframework.transaction.annotation.Transactional.class);
            assertTrue(tx != null && tx.rollbackFor().length == 1
                            && tx.rollbackFor()[0] == Exception.class,
                    name + " 必须 @Transactional(rollbackFor = Exception.class)，锁才覆盖整段");
        }
    }

    /** 反向锚点：守卫不得改变释放的合法结果（0 已释放放满 30 → RELEASED，事件与发件箱各一条） */
    @Test
    void legalFullReleaseStillWritesEventAndOutboxOnce()
    {
        service.release(dto("30"), 9L);

        ArgumentCaptor<QualityHoldEvent> events = ArgumentCaptor.forClass(QualityHoldEvent.class);
        verify(eventMapper, times(1)).insert(events.capture());
        assertEquals("QH-2026-001-RELEASE-1", events.getValue().getEventNo());
        verify(outboxService, times(1)).enqueue(any(), any(), any(), any(), any());
        verify(statusLogService, times(1)).log(any(), any(), any(), any(), any(), any());
        assertEquals(List.of("selectByIdForUpdate"), holdReads);

        ArgumentCaptor<AbstractWrapper> captor = ArgumentCaptor.forClass(AbstractWrapper.class);
        verify(holdMapper, times(1)).update(any(), captor.capture());
        Collection<Object> params = captor.getValue().getParamNameValuePairs().values();
        assertTrue(params.contains(QualityStatus.HoldStatus.RELEASED),
                "放满应把状态推进到 RELEASED，实际参数=" + params);
        assertTrue(params.stream().anyMatch(p -> p instanceof BigDecimal
                && ((BigDecimal) p).compareTo(new BigDecimal("30")) == 0),
                "已释放量应写为 30，实际参数=" + params);
    }

    private static <A extends Annotation> A annotation(Method method, Class<A> type)
    {
        A found = method.getAnnotation(type);
        assertTrue(found != null, method.getName() + " 缺少 @" + type.getSimpleName());
        return found;
    }

    private static String read(String relative) throws IOException
    {
        return Files.readString(Path.of(relative), StandardCharsets.UTF_8);
    }

    private static String between(String text, String from, String to)
    {
        int a = text.indexOf(from);
        assertTrue(a >= 0, "定位失败：" + from);
        int b = text.indexOf(to, a);
        assertTrue(b > a, "定位失败：" + to);
        return text.substring(a, b);
    }
}
