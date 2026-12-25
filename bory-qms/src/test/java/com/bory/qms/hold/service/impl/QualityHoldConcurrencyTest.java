package com.bory.qms.hold.service.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicLong;
import java.util.List;

import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.bory.common.exception.ServiceException;
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.hold.domain.dto.HoldReleaseDTO;
import com.bory.qms.outbox.domain.IntegrationOutbox;
import com.bory.qms.hold.domain.QualityHold;
import com.bory.qms.hold.domain.QualityHoldEvent;
import com.bory.qms.outbox.mapper.IntegrationOutboxMapper;
import com.bory.qms.hold.mapper.QualityHoldEventMapper;
import com.bory.qms.hold.mapper.QualityHoldMapper;
import com.bory.qms.noncon.domain.Nonconformance;
import com.bory.qms.noncon.mapper.NonconformanceMapper;
import com.bory.qms.statuslog.service.IStatusLogService;
import com.bory.qms.outbox.service.IQualityOutboxService;
import com.bory.qms.outbox.service.impl.QualityOutboxServiceImpl;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Mock;

/**
 * 冻结释放/取消事件键唯一性（Q157 / SM-5.7-003 单测证据补强）。
 * <p>
 * 被测键构造点：{@code QualityHoldServiceImpl#enqueueHoldEvent} 以
 * {@code "QMS:HOLD_EVENT:" + eventId} 出队，eventId 取自 {@code insertEvent} 中
 * {@code eventMapper.insert(event)} 之后回填的 {@code event.getId()}
 * （实体为 {@code IdType.ASSIGN_ID}，真实 mapper 由 MyBatis-Plus 插入时赋值）。
 * 原第五阶段整改测试（fix/p1-20261212@f319563，未合入 main）以 Mockito 打桩
 * {@code eventMapper.insert} 且不回填 id，事件键实际为 {@code QMS:HOLD_EVENT:null}，
 * 唯一性从未被断言。本类让 insert 桩回填自增 id（模拟 MyBatis-Plus 行为），
 * 对事件键做键级断言：
 * </p>
 * <ul>
 * <li>释放/取消产出的事件键必须携带插入行 id，非 null 且符合 {@code QMS:HOLD_EVENT:<id>} 形态；</li>
 * <li>同一冻结单两次释放产出的 eventId 互不相同；</li>
 * <li>重复释放被状态守卫拦截（QualityHoldServiceImpl.release 仅允许
 * HELD/PARTIAL_RELEASE 进入），台账事件与发件箱各仅一条、键仅出现一次；</li>
 * <li>发件箱键级幂等：QualityOutboxServiceImpl.enqueue 先按 eventKey selectCount 判重，
 * 重复键不再 insert（库侧由 uk_qm_outbox_event_key 唯一键兜底）。</li>
 * </ul>
 * <p>
 * 口径说明（N-216 后更新）：release/cancel 已改为锁内重读
 * （{@code QualityHoldMapper#selectByIdForUpdate}）+ 条件更新查行数，本类的桩随之改指锁读；
 * 行锁与影响行数本身的守卫锚点在 {@code QualityHoldReleaseLockGuardTest}，
 * 本类继续只钉事件键（id 回填与键级唯一）。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class QualityHoldConcurrencyTest
{
    /** 事件键形态：QMS:HOLD_EVENT: + 插入行 id（纯数字，禁止 null） */
    private static final String KEY_PATTERN = "^QMS:HOLD_EVENT:\\d+$";

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, QualityHold.class);
        TableInfoHelper.initTableInfo(assistant, QualityHoldEvent.class);
        TableInfoHelper.initTableInfo(assistant, Nonconformance.class);
        TableInfoHelper.initTableInfo(assistant, IntegrationOutbox.class);
    }

    @Mock
    private QualityHoldMapper holdMapper;
    @Mock
    private QualityHoldEventMapper eventMapper;
    @Mock
    private NonconformanceMapper ncrMapper;
    @Mock
    private IStatusLogService statusLogService;
    @Mock
    private IQualityOutboxService outboxService;
    @Mock
    private IBusinessCodeService businessCodeService;
    @Mock
    private IntegrationOutboxMapper outboxMapper;

    @InjectMocks
    private QualityHoldServiceImpl service;

    private QualityHold hold;

    /** 模拟 MyBatis-Plus ASSIGN_ID：insert 成功后向实体回填自增 id */
    private final AtomicLong eventIdSeq = new AtomicLong(9000L);

    @BeforeEach
    void setUp()
    {
        hold = new QualityHold();
        hold.setId(5L);
        hold.setHoldNo("QH-2026-001");
        hold.setHoldQty(new BigDecimal("30"));
        hold.setReleasedQty(BigDecimal.ZERO);
        hold.setHoldStatus(QualityStatus.HoldStatus.HELD);
        // 条件更新按成功（1 行）打桩；0 行必抛的守卫在 QualityHoldReleaseLockGuardTest 钉
        lenient().when(holdMapper.update(any(), any())).thenReturn(1);
    }

    private void stubEventInsertBackfillingId()
    {
        when(eventMapper.insert(any(QualityHoldEvent.class))).thenAnswer(invocation ->
        {
            QualityHoldEvent event = invocation.getArgument(0, QualityHoldEvent.class);
            event.setId(eventIdSeq.incrementAndGet());
            return 1;
        });
    }

    @Test
    void releaseEventKeyCarriesBackfilledEventIdNotNull()
    {
        when(holdMapper.selectByIdForUpdate(5L)).thenReturn(hold);
        when(eventMapper.selectCount(any())).thenReturn(1L);
        stubEventInsertBackfillingId();

        service.release(dto("10"), 9L);

        ArgumentCaptor<QualityHoldEvent> eventCaptor = ArgumentCaptor.forClass(QualityHoldEvent.class);
        verify(eventMapper, times(1)).insert(eventCaptor.capture());
        QualityHoldEvent written = eventCaptor.getValue();
        assertEquals("QH-2026-001-RELEASE-2", written.getEventNo());
        assertEquals(0, new BigDecimal("10").compareTo(written.getEventQty()));
        Long eventId = written.getId();
        assertTrue(eventId != null && eventId > 0, "insert 桩应已回填事件行 id");

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(outboxService, times(1))
                .enqueue(keyCaptor.capture(), anyString(), anyString(), anyLong(), anyString());
        String eventKey = keyCaptor.getValue();
        assertNotEquals("QMS:HOLD_EVENT:null", eventKey, "事件键不得停留在 mock 未回填的 null 形态");
        assertTrue(eventKey.matches(KEY_PATTERN), "事件键应为 QMS:HOLD_EVENT:<id> 形态：" + eventKey);
        assertEquals("QMS:HOLD_EVENT:" + eventId, eventKey, "事件键必须取插入行 id");
        assertEquals(QualityStatus.HoldStatus.PARTIAL_RELEASE, hold.getHoldStatus());
    }

    @Test
    void releaseRejectsOverReleaseAndEmitsNoEvent()
    {
        hold.setReleasedQty(new BigDecimal("25"));
        when(holdMapper.selectByIdForUpdate(5L)).thenReturn(hold);

        assertThrows(ServiceException.class, () -> service.release(dto("10"), 9L));

        verify(eventMapper, never()).insert(any(QualityHoldEvent.class));
        verify(outboxService, never()).enqueue(any(), any(), any(), any(), any());
    }

    @Test
    void cancelEventKeyCarriesBackfilledEventIdAndCancelsOnce()
    {
        when(holdMapper.selectByIdForUpdate(5L)).thenReturn(hold);
        when(eventMapper.selectCount(any())).thenReturn(0L);
        stubEventInsertBackfillingId();

        service.cancel(5L, "客户取消", 9L);

        verify(holdMapper, times(1)).update(any(), any());
        assertEquals(QualityStatus.HoldStatus.CANCELLED, hold.getHoldStatus());
        ArgumentCaptor<QualityHoldEvent> eventCaptor = ArgumentCaptor.forClass(QualityHoldEvent.class);
        verify(eventMapper, times(1)).insert(eventCaptor.capture());
        QualityHoldEvent written = eventCaptor.getValue();
        assertEquals("QH-2026-001-CANCEL-1", written.getEventNo());

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(outboxService, times(1))
                .enqueue(keyCaptor.capture(), anyString(), anyString(), anyLong(), anyString());
        assertTrue(keyCaptor.getValue().matches(KEY_PATTERN), "取消事件键应为 QMS:HOLD_EVENT:<id>：" + keyCaptor.getValue());
        assertEquals("QMS:HOLD_EVENT:" + written.getId(), keyCaptor.getValue());

        // 取消后再取消被状态守卫拦截，不产生第二条事件/事件键
        assertThrows(ServiceException.class, () -> service.cancel(5L, "重复取消", 9L));
        verify(eventMapper, times(1)).insert(any(QualityHoldEvent.class));
        verify(outboxService, times(1)).enqueue(any(), any(), any(), any(), any());
    }

    @Test
    void twoReleasesProduceDistinctNonNullEventIds()
    {
        when(holdMapper.selectByIdForUpdate(5L)).thenReturn(hold);
        when(eventMapper.selectCount(any())).thenReturn(0L, 1L);
        stubEventInsertBackfillingId();

        service.release(dto("10"), 9L);
        assertEquals(QualityStatus.HoldStatus.PARTIAL_RELEASE, hold.getHoldStatus());
        service.release(dto("20"), 9L);
        assertEquals(QualityStatus.HoldStatus.RELEASED, hold.getHoldStatus());

        ArgumentCaptor<QualityHoldEvent> eventCaptor = ArgumentCaptor.forClass(QualityHoldEvent.class);
        verify(eventMapper, times(2)).insert(eventCaptor.capture());
        List<QualityHoldEvent> events = eventCaptor.getAllValues();
        Long firstId = events.get(0).getId();
        Long secondId = events.get(1).getId();
        assertTrue(firstId != null && secondId != null, "两次释放的事件行 id 均须回填非 null");
        assertNotEquals(firstId, secondId, "两次释放的事件行 id 必须互不相同");

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(outboxService, times(2))
                .enqueue(keyCaptor.capture(), anyString(), anyString(), anyLong(), anyString());
        List<String> keys = keyCaptor.getAllValues();
        for (String key : keys)
        {
            assertTrue(key.matches(KEY_PATTERN), "事件键应为 QMS:HOLD_EVENT:<id> 形态：" + key);
        }
        assertNotEquals(keys.get(0), keys.get(1), "两次释放的事件键不得相同");
        assertEquals("QMS:HOLD_EVENT:" + firstId, keys.get(0));
        assertEquals("QMS:HOLD_EVENT:" + secondId, keys.get(1));
    }

    @Test
    void duplicateFullReleaseEmitsSingleEventWithSingleKey()
    {
        when(holdMapper.selectByIdForUpdate(5L)).thenReturn(hold);
        when(eventMapper.selectCount(any())).thenReturn(0L);
        stubEventInsertBackfillingId();

        service.release(dto("30"), 9L);
        assertEquals(QualityStatus.HoldStatus.RELEASED, hold.getHoldStatus());

        // 重复释放：状态守卫（release 仅接受 HELD/PARTIAL_RELEASE）拦截，不再写事件/不再出队
        assertThrows(ServiceException.class, () -> service.release(dto("30"), 9L));
        assertThrows(ServiceException.class, () -> service.cancel(5L, "释放后再取消", 9L));

        ArgumentCaptor<QualityHoldEvent> eventCaptor = ArgumentCaptor.forClass(QualityHoldEvent.class);
        verify(eventMapper, times(1)).insert(eventCaptor.capture());
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(outboxService, times(1))
                .enqueue(keyCaptor.capture(), anyString(), anyString(), anyLong(), anyString());
        String eventKey = keyCaptor.getValue();
        assertTrue(eventKey.matches(KEY_PATTERN), "事件键应为 QMS:HOLD_EVENT:<id> 形态：" + eventKey);
        assertEquals("QMS:HOLD_EVENT:" + eventCaptor.getValue().getId(), eventKey);
        assertTrue(keyCaptor.getAllValues().stream().distinct().count() == 1, "重复释放后事件键仍只有一条");
    }

    /**
     * 发件箱键级幂等（A-05 口径）：{@code enqueue} 不做"先 selectCount 再 insert"，重复键交由
     * 库侧 {@code uk_qm_outbox_event_key} 唯一索引拒绝 —— 因此被索引拒绝时异常必须在 enqueue 内部
     * 吞掉，不能冒泡进业务事务（否则一次重复入队会连带回滚整单）。
     * 索引存在性已实测：正式库 aerps 与隔离实例 mysql2 的 {@code information_schema.statistics}
     * 里该键都是 {@code non_unique=0}，现网 {@code qm_integration_outbox} 4 行、event_key 4 个不同值。
     */
    @Test
    void outboxEnqueueToleratesUniqueIndexRejectionOnDuplicateKey() throws Exception
    {
        QualityOutboxServiceImpl outbox = new QualityOutboxServiceImpl();
        Field field = QualityOutboxServiceImpl.class.getDeclaredField("outboxMapper");
        field.setAccessible(true);
        field.set(outbox, outboxMapper);

        when(outboxMapper.insert(any(IntegrationOutbox.class)))
                .thenThrow(new org.springframework.dao.DuplicateKeyException(
                        "Duplicate entry 'QMS:HOLD_EVENT:9001' for key 'uk_qm_outbox_event_key'"))
                .thenReturn(1);

        assertDoesNotThrow(() -> outbox.enqueue("QMS:HOLD_EVENT:9001",
                QualityStatus.EventType.QUALITY_RELEASE, "QUALITY_HOLD", 5L, "{}"));
        outbox.enqueue("QMS:HOLD_EVENT:9002",
                QualityStatus.EventType.QUALITY_RELEASE, "QUALITY_HOLD", 5L, "{}");

        ArgumentCaptor<IntegrationOutbox> captor = ArgumentCaptor.forClass(IntegrationOutbox.class);
        verify(outboxMapper, times(2)).insert(captor.capture());
        assertEquals("QMS:HOLD_EVENT:9001", captor.getAllValues().get(0).getEventKey());
        assertEquals("QMS:HOLD_EVENT:9002", captor.getAllValues().get(1).getEventKey(),
                "上一次重复键被吞掉后，后续入队不得受影响");
    }

    private HoldReleaseDTO dto(String qty)
    {
        HoldReleaseDTO dto = new HoldReleaseDTO();
        dto.setHoldId(5L);
        dto.setReleaseQty(new BigDecimal(qty));
        dto.setReason("复检合格");
        return dto;
    }
}
