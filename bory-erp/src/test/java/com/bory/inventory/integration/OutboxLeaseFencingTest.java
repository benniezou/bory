package com.bory.inventory.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bory.inventory.domain.OutboxEvent;
import com.bory.inventory.mapper.OutboxMapper;
import org.apache.ibatis.annotations.Update;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

/**
 * N-182 剩余项：领取后超时被别的实例回收时，原持有者的回写必须被拒。
 *
 * <p>竞态实况：A 领取（PROCESSING）后卡在慢查询上超过 {@code STALE_MINUTES}，B 按
 * {@code selectConsumable} 的 stale 分支重新领取并开始执行；A 醒来后无条件 {@code markSuccess}
 * 把 B 在途的行改成 SUCCESS，随后 B 失败又 {@code markFailed} 把它改回 FAILED 并自增重试——
 * 事件状态与库存实况分叉，积压指标也跟着失真。守卫放在 WHERE 里（与 dataproc
 * {@code ApiOutboundTaskMapper.requeueLocalThrottle} 的 {@code lease_token} fencing 同构），
 * Java 侧必须检查影响行数，0 行即租约已失，要出声而不是假装写成功。</p>
 */
class OutboxLeaseFencingTest
{
    private static final String LEASE_LOST_MARKER = "租约";

    private ListAppender<ILoggingEvent> appender;
    private Logger logger;

    @BeforeEach
    void attachLogAppender()
    {
        appender = new ListAppender<>();
        appender.start();
        logger = (Logger) LoggerFactory.getLogger(OutboxConsumeTask.class);
        logger.addAppender(appender);
    }

    @AfterEach
    void detachLogAppender()
    {
        logger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void markSuccessOnlyWritesWhileStillHoldingTheLease()
    {
        assertSingleRowStateWriteCarriesPrecondition("markSuccess");
    }

    @Test
    void markFailedOnlyWritesWhileStillHoldingTheLease()
    {
        assertSingleRowStateWriteCarriesPrecondition("markFailed");
    }

    /** 单行状态回写必须自带状态前提，否则等于允许过期持有者改写新主人的行。 */
    private static void assertSingleRowStateWriteCarriesPrecondition(String methodName)
    {
        String sql = updateSqlOf(methodName);

        assertTrue(Pattern.compile("(?is)\\bwhere\\b.*?publish_status\\s*=\\s*'processing'")
                .matcher(sql).find(),
                methodName + " 的 WHERE 缺 publish_status='PROCESSING' 前提，租约被回收后仍会覆盖新持有者的状态: " + sql);
    }

    @Test
    void lostLeaseOnSuccessIsReportedInsteadOfSwallowed()
    {
        task(leaseAwareMapper(List.of(holdWithZeroQty(41L)), 0, 1)).consume();

        ILoggingEvent event = leaseLostLog();
        assertNotNull(event, "markSuccess 返回 0（租约已失）却没有任何提示，运维只能看到状态与实况不符");
        assertEquals(Level.WARN, event.getLevel());
        assertTrue(event.getFormattedMessage().contains("outbox=41"),
                "租约丢失日志必须点明是哪一行，否则多行批次里无从定位: " + event.getFormattedMessage());
    }

    /** 与上一条配对：证明 marker 判据真的在区分「0 行」而不是恒真。 */
    @Test
    void heldLeaseOnSuccessStaysSilent()
    {
        task(leaseAwareMapper(List.of(holdWithZeroQty(42L)), 1, 1)).consume();

        assertTrue(leaseLostLogs().isEmpty(),
                "租约仍在手上却报租约丢失，说明判据把正常路径也算进去了: " + leaseLostLogs());
    }

    @Test
    void lostLeaseOnFailureIsReportedToo()
    {
        task(leaseAwareMapper(List.of(unknownType(43L)), 1, 0)).consume();

        assertEquals(1, leaseLostLogs().size(), "markFailed 返回 0 时必须同样出声");
    }

    /** 租约丢失是一行的事，不能中断整批——否则一个卡死的实例能把积压清下去的机会一起带走。 */
    @Test
    void lostLeaseDoesNotStopTheBatch()
    {
        List<Long> marked = new ArrayList<>();
        OutboxMapper mapper = (OutboxMapper) Proxy.newProxyInstance(OutboxMapper.class.getClassLoader(),
                new Class<?>[] { OutboxMapper.class }, (proxy, method, args) -> switch (method.getName())
                {
                    case "selectConsumable" -> List.of(holdWithZeroQty(44L), holdWithZeroQty(45L));
                    case "claim" -> 1;
                    case "markSuccess" ->
                    {
                        marked.add((Long) args[0]);
                        yield marked.size() == 1 ? 0 : 1;
                    }
                    default -> 0;
                });
        OutboxConsumeTask task = new OutboxConsumeTask();
        setField(task, "outboxMapper", mapper);

        task.consume();

        assertEquals(List.of(44L, 45L), marked, "第一行租约丢失后第二批没有被消费");
    }

    // ---------- 夹具 ----------

    private static OutboxConsumeTask task(OutboxMapper mapper)
    {
        OutboxConsumeTask task = new OutboxConsumeTask();
        setField(task, "outboxMapper", mapper);
        return task;
    }

    private static void setField(Object target, String name, Object value)
    {
        try
        {
            java.lang.reflect.Field field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            field.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException("OutboxConsumeTask 缺 " + name + " 字段，判据需复核", e);
        }
    }

    /** markSuccess/markFailed 的影响行数由参数指定，用于区分「租约在手」与「租约已失」。 */
    private static OutboxMapper leaseAwareMapper(List<OutboxEvent> events, int successRows, int failedRows)
    {
        return (OutboxMapper) Proxy.newProxyInstance(OutboxMapper.class.getClassLoader(),
                new Class<?>[] { OutboxMapper.class }, (proxy, method, args) -> switch (method.getName())
                {
                    case "selectConsumable" -> events;
                    case "claim" -> 1;
                    case "markSuccess" -> successRows;
                    case "markFailed" -> failedRows;
                    default -> 0;
                });
    }

    private List<ILoggingEvent> leaseLostLogs()
    {
        return appender.list.stream()
                .filter(e -> e.getFormattedMessage().contains(LEASE_LOST_MARKER))
                .toList();
    }

    private ILoggingEvent leaseLostLog()
    {
        List<ILoggingEvent> logs = leaseLostLogs();
        return logs.isEmpty() ? null : logs.get(0);
    }

    private static String updateSqlOf(String methodName)
    {
        for (Method m : OutboxMapper.class.getMethods())
        {
            if (m.getName().equals(methodName))
            {
                Update update = m.getAnnotation(Update.class);
                assertNotNull(update, methodName + " 缺 @Update 注解");
                return String.join(" ", update.value()).replaceAll("\\s+", " ");
            }
        }
        throw new AssertionError("OutboxMapper 没有方法 " + methodName);
    }

    /** qty=0 的冻结事件：sync 在取库存前直接返回，构成一条不牵入任何协作者的成功路径。 */
    private static OutboxEvent holdWithZeroQty(long id)
    {
        OutboxEvent event = new OutboxEvent();
        event.setId(id);
        event.setEventKey("QMS:QUALITY_HOLD:" + id);
        event.setEventType("QUALITY_HOLD");
        event.setPublishStatus("PROCESSING");
        event.setRetryCount(0);
        event.setPayloadJson("{\"holdId\":\"10\",\"holdNo\":\"QH-2026-001\",\"materialId\":\"5001\",\"qty\":\"0\"}");
        return event;
    }

    /** 未落地的 eventType 让 sync 抛错，构成失败路径。 */
    private static OutboxEvent unknownType(long id)
    {
        OutboxEvent event = new OutboxEvent();
        event.setId(id);
        event.setEventKey("QMS:UNKNOWN:" + id);
        event.setEventType("UNKNOWN_KIND");
        event.setPublishStatus("PROCESSING");
        event.setRetryCount(0);
        return event;
    }
}
