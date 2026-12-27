package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.dataproc.outbound.config.OutboundProperties;
import com.bory.dataproc.outbound.service.DeadLetterAlerter;

/**
 * 死信告警窗口内存有界与清理策略测试。
 */
@DisplayName("外呼死信告警：窗口容量上限、空闲归零清理与摘要行为")
class OutboundDeadLetterAlerterTest
{
    @Test
    @DisplayName("大量不同 key 涌入时窗口 map 不超过 MAX_WINDOWS")
    void windowMapIsBoundedUnderDistinctKeys()
    {
        OutboundProperties props = new OutboundProperties();
        props.getAlert().setMaxPerMinute(100_000);
        DeadLetterAlerter alerter = new DeadLetterAlerter(props);
        alerter.setChannel((title, markdown) -> { });

        int total = DeadLetterAlerter.MAX_WINDOWS + 300;
        for (int i = 0; i < total; i++)
        {
            alerter.onDeadLetter("T", "task-" + i, "host-" + i, "HTTP_5XX", "E");
            assertTrue(alerter.windowCount() <= DeadLetterAlerter.MAX_WINDOWS,
                    "窗口数超过上限: " + alerter.windowCount());
        }
        assertEquals(DeadLetterAlerter.MAX_WINDOWS, alerter.windowCount());
        for (int i = 0; i < 500; i++)
        {
            alerter.onDeadLetter("T", "task-extra-" + i, "host-extra-" + i, "TIMEOUT", "E2");
        }
        assertEquals(DeadLetterAlerter.MAX_WINDOWS, alerter.windowCount());
    }

    @Test
    @DisplayName("空闲且已归零的窗口会被驱逐，未发计数在清理后仍能补发且不重复")
    void idleEmptiedWindowsAreEvictedWithoutLosingDigest()
    {
        OutboundProperties props = new OutboundProperties();
        props.getAlert().setMaxPerMinute(100_000);
        props.getAlert().setWindow(Duration.ofMillis(40));
        RecordingAlerter alerter = new RecordingAlerter(props);

        alerter.onDeadLetter("T", "task-1", "host", "HTTP_5XX", "E1");
        assertEquals(1, alerter.count(), "窗口内首条死信应发送");
        assertEquals(1, alerter.windowCount());
        sleep(70L);
        alerter.flushDigest();
        assertEquals(1, alerter.count(), "无待发计数时 flushDigest 不应再发");
        assertEquals(0, alerter.windowCount(), "空闲且已归零的窗口应被清理");

        // 重新产生同一 key：首条立即发送，第二条静默累加
        alerter.onDeadLetter("T", "task-2", "host", "HTTP_5XX", "E1");
        alerter.onDeadLetter("T", "task-3", "host", "HTTP_5XX", "E1");
        assertEquals(2, alerter.count());
        assertEquals(1, alerter.windowCount());
        alerter.flushDigest();
        assertEquals(2, alerter.count(), "窗口未到期不得提前补发");
        assertEquals(1, alerter.windowCount());

        sleep(70L);
        alerter.flushDigest();
        assertEquals(3, alerter.count(), "窗口到期后应补发静默失败");
        assertTrue(alerter.titles.get(2).startsWith("外呼失败累计："), alerter.titles.get(2));
        assertEquals(1, alerter.windowCount(), "刚发送归零的窗口应保留到空闲超时，避免窗口语义丢失");

        sleep(70L);
        alerter.flushDigest();
        assertEquals(3, alerter.count());
        assertEquals(0, alerter.windowCount(), "归零并空闲超过窗口的条目最终必须被驱逐");

        alerter.flushDigest();
        assertEquals(3, alerter.count(), "驱逐后不得重发旧摘要");
        assertEquals(3, alerter.sentTotal());
    }

    @Test
    @DisplayName("现有告警摘要行为不变：窗口内静默、到期汇总扣减已发数量")
    void digestBehaviorIsUnchanged()
    {
        OutboundProperties props = new OutboundProperties();
        props.getAlert().setMaxPerMinute(100_000);
        props.getAlert().setWindow(Duration.ZERO);
        RecordingAlerter alerter = new RecordingAlerter(props);

        alerter.onDeadLetter("T_LOOP", "task-a", "host-a", "HTTP_5XX", "E1");
        alerter.onDeadLetter("T_LOOP", "task-b", "host-a", "HTTP_5XX", "E1");
        assertEquals(2, alerter.count(), "window=0 时每条都应走窗口判断发送路径");
        assertEquals(2, alerter.sentTotal());
        assertTrue(alerter.titles.get(0).startsWith("外呼死信告警："));

        alerter.flushDigest();
        assertEquals(2, alerter.count(), "已发送计数应已扣减，重复 flush 不得再发");
    }

    private static void sleep(long millis)
    {
        try
        {
            Thread.sleep(millis);
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    private static final class RecordingAlerter extends DeadLetterAlerter
    {
        final List<String> titles = Collections.synchronizedList(new ArrayList<>());

        RecordingAlerter(OutboundProperties props)
        {
            super(props);
            setChannel((title, markdown) -> titles.add(title));
        }

        int count()
        {
            return titles.size();
        }
    }
}
