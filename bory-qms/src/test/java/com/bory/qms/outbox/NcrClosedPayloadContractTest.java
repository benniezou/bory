package com.bory.qms.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.hold.service.IQualityHoldService;
import com.bory.qms.noncon.domain.Nonconformance;
import com.bory.qms.noncon.domain.NonconformanceDisposition;
import com.bory.qms.noncon.mapper.NonconformanceDispositionMapper;
import com.bory.qms.noncon.mapper.NonconformanceMapper;
import com.bory.qms.noncon.service.impl.NonconformanceServiceImpl;
import com.bory.qms.outbox.service.IQualityOutboxService;
import com.bory.qms.statuslog.service.IStatusLogService;

/**
 * N-210：NCR 关闭报文的键名契约（第三个事件面）。
 * <p>
 * 消费侧 {@code OutboxConsumeTask#syncNcrClosed} 读 ncrId/ncrNo/materialId/batchNo/defectQty，
 * 且「payload 不携带处置方式，直查 qm_nonconformance_disposition」——所以生产侧多写一个 dispositionType
 * 不会让联动生效，只会让人误以为已生效。这类口径只能靠用例钉住。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class NcrClosedPayloadContractTest
{
    /** 消费侧 syncNcrClosed 实际读取的键 */
    private static final List<String> CONSUMER_KEYS = List.of("ncrId", "ncrNo", "materialId", "batchNo", "defectQty");

    /** 生产侧 close 里 payload 的全量键 */
    private static final List<String> PRODUCER_KEYS = List.of(
            "ncrId", "ncrNo", "sourceType", "sourceTaskId", "sourceOrderId", "materialId", "batchNo", "defectQty",
            "closedAt");

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Nonconformance.class);
        TableInfoHelper.initTableInfo(assistant, NonconformanceDisposition.class);
    }

    @Mock
    private NonconformanceMapper ncrMapper;
    @Mock
    private NonconformanceDispositionMapper dispositionMapper;
    @Mock
    private IQualityHoldService holdService;
    @Mock
    private IStatusLogService statusLogService;
    @Mock
    private IQualityOutboxService outboxService;

    @InjectMocks
    private NonconformanceServiceImpl service;

    private Nonconformance ncr;

    @BeforeEach
    void setUp()
    {
        ncr = new Nonconformance();
        ncr.setId(3001L);
        ncr.setNcrNo("QR-202612-0003");
        ncr.setSourceType("INSPECTION");
        ncr.setSourceTaskId(11L);
        ncr.setSourceOrderId(77L);
        ncr.setMaterialId(5001L);
        ncr.setBatchNo("B20261224");
        ncr.setDefectQty(new BigDecimal("20"));
        ncr.setNcrStatus(QualityStatus.NcrStatus.PROCESSING);
    }

    private void stubCloseFlow()
    {
        NonconformanceDisposition disposition = new NonconformanceDisposition();
        disposition.setId(4401L);
        disposition.setNcrId(3001L);
        disposition.setDispositionType("SCRAP");
        disposition.setDispositionQty(new BigDecimal("20"));
        disposition.setDecisionStatus(QualityStatus.DispositionStatus.COMPLETED);
        when(ncrMapper.selectById(3001L)).thenReturn(ncr);
        when(dispositionMapper.selectList(any())).thenReturn(List.of(disposition));
        when(holdService.selectActiveByNcr(3001L)).thenReturn(List.of());
    }

    private List<String> sorted(java.util.Collection<String> keys)
    {
        return keys.stream().sorted().toList();
    }

    private JSONObject capturePayload()
    {
        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(outboxService, times(1)).enqueue(anyString(), anyString(), anyString(), anyLong(),
                payloadCaptor.capture());
        return JSON.parseObject(payloadCaptor.getValue());
    }

    @Test
    void everyKeyConsumerReadsIsOnTheWire()
    {
        stubCloseFlow();
        service.close(3001L, 9L);

        JSONObject payload = capturePayload();
        for (String key : CONSUMER_KEYS)
        {
            assertTrue(payload.containsKey(key), "消费侧要读的键缺失：" + key);
        }
    }

    @Test
    void payloadKeySetIsExactlyTheContractWhenReferencesArePresent()
    {
        stubCloseFlow();
        service.close(3001L, 9L);

        assertEquals(sorted(PRODUCER_KEYS), sorted(capturePayload().keySet()),
                "键集合变更即跨模块契约变更，需同步 OutboxConsumeTask#syncNcrClosed");
    }

    /**
     * 处置方式（SCRAP/RETURN/…）刻意不上线：消费侧直查处置表判定，避免报文与库内状态两套口径。
     * 有人想「顺手」把 dispositionType 塞进 payload 时，这条会红，逼他先对齐消费侧。
     */
    @Test
    void dispositionTypeIsDeliberatelyNotOnTheWire()
    {
        stubCloseFlow();
        service.close(3001L, 9L);

        JSONObject payload = capturePayload();
        assertFalse(payload.containsKey("dispositionType"), "处置方式由消费侧直查 qm_nonconformance_disposition");
        assertEquals(9, payload.size());
    }

    @Test
    void idAndQuantityFieldsAreJsonStringsNotNumbers()
    {
        stubCloseFlow();
        service.close(3001L, 9L);

        JSONObject payload = capturePayload();
        assertInstanceOf(String.class, payload.get("ncrId"));
        assertInstanceOf(String.class, payload.get("sourceTaskId"));
        assertInstanceOf(String.class, payload.get("sourceOrderId"));
        assertInstanceOf(String.class, payload.get("materialId"), "消费侧 longValue(payload.getString(\"materialId\"))");
        assertInstanceOf(String.class, payload.get("defectQty"), "decimal 走 toPlainString");
        assertInstanceOf(String.class, payload.get("closedAt"));
        assertEquals(0, new BigDecimal(payload.getString("defectQty")).compareTo(new BigDecimal("20")));
    }

    @Test
    void absentSourceReferencesAreOmittedFromWireRatherThanSentAsNull()
    {
        ncr.setSourceTaskId(null);
        ncr.setSourceOrderId(null);
        stubCloseFlow();
        service.close(3001L, 9L);

        JSONObject payload = capturePayload();
        assertFalse(payload.containsKey("sourceTaskId"), "null 引用不应上线成 \"sourceTaskId\":null");
        assertFalse(payload.containsKey("sourceOrderId"));
        assertEquals(7, payload.size(), "缺两个来源引用时应为 7 键");
        assertTrue(payload.containsKey("defectQty"), "消费侧必需的键不受引用为空影响");
    }

    @Test
    void enqueueRoutingFieldsMatchConsumerDispatch()
    {
        stubCloseFlow();
        service.close(3001L, 9L);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> typeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> aggregateCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Long> idCaptor = ArgumentCaptor.forClass(Long.class);
        verify(outboxService).enqueue(keyCaptor.capture(), typeCaptor.capture(), aggregateCaptor.capture(),
                idCaptor.capture(), anyString());
        assertEquals("QMS:NCR_CLOSED:3001", keyCaptor.getValue());
        assertEquals(QualityStatus.EventType.NCR_CLOSED, typeCaptor.getValue());
        assertEquals("NONCONFORMANCE", aggregateCaptor.getValue());
        assertEquals(3001L, idCaptor.getValue());
    }
}
