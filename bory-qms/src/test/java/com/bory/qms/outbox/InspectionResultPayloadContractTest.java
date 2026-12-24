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
import com.bory.qms.inspection.domain.InspectionOrder;
import com.bory.qms.inspection.domain.InspectionTask;
import com.bory.qms.inspection.domain.dto.OrderConfirmDTO;
import com.bory.qms.inspection.mapper.InspectionOrderMapper;
import com.bory.qms.inspection.mapper.InspectionTaskMapper;
import com.bory.qms.inspection.service.impl.InspectionExecutionServiceImpl;
import com.bory.qms.noncon.service.INonconformanceService;
import com.bory.qms.outbox.service.IQualityOutboxService;
import com.bory.qms.statuslog.service.IStatusLogService;

/**
 * N-210：QMS→ERP 的检验结果报文键名同样是硬契约，此处钉住生产侧输出。
 * <p>
 * 消费侧 {@code OutboxConsumeTask#syncInspectionResult} 按 inspectionType/overallResult/orderId/inspectionNo/
 * materialId/batchNo/passQty/failQty 取数，且只认 IQC；键名或值的 JSON 类型改一处，现网表现是「库存不搬运」这类
 * 静默错账，而不是编译失败。两模块无依赖，写不出跨模块往返用例，所以把消费侧读哪些键写死在这里。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class InspectionResultPayloadContractTest
{
    /** 消费侧 syncInspectionResult 实际读取的键（passQty/failQty 按结论二选一，但都属契约） */
    private static final List<String> CONSUMER_KEYS = List.of(
            "inspectionType", "overallResult", "orderId", "inspectionNo", "materialId", "batchNo", "passQty", "failQty");

    /** 生产侧 enqueueInspectionResult 产出的全量键（改名即契约变更，需同步消费侧） */
    private static final List<String> PRODUCER_KEYS = List.of(
            "orderId", "inspectionNo", "taskId", "taskNo", "inspectionType", "sourceType", "sourceId", "materialId",
            "batchNo", "lotQty", "inspectedQty", "passQty", "failQty", "overallResult", "conclusion", "confirmedAt");

    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, InspectionOrder.class);
        TableInfoHelper.initTableInfo(assistant, InspectionTask.class);
    }

    @Mock
    private InspectionOrderMapper orderMapper;
    @Mock
    private InspectionTaskMapper taskMapper;
    @Mock
    private INonconformanceService nonconformanceService;
    @Mock
    private IStatusLogService statusLogService;
    @Mock
    private IQualityOutboxService outboxService;

    @InjectMocks
    private InspectionExecutionServiceImpl service;

    private InspectionTask task;
    private InspectionOrder order;

    @BeforeEach
    void setUp()
    {
        task = new InspectionTask();
        task.setId(11L);
        task.setTaskNo("QT-202612-0011");
        task.setInspectionType("IQC");
        task.setSourceType("PURCHASE_RECEIPT");
        task.setSourceId(9001L);
        task.setMaterialId(5001L);
        task.setBatchNo("B20261224");
        task.setLotQty(new BigDecimal("50"));
        task.setTaskStatus(QualityStatus.TaskStatus.IN_PROGRESS);

        order = new InspectionOrder();
        order.setId(77L);
        order.setInspectionNo("QI-202612-0007");
        order.setTaskId(11L);
        order.setOrderStatus(QualityStatus.OrderStatus.SUBMITTED);
        order.setInspectedQty(new BigDecimal("50"));
        order.setPassQty(new BigDecimal("48"));
        order.setFailQty(new BigDecimal("2"));
    }

    private void stubConfirmFlow()
    {
        when(orderMapper.selectById(77L)).thenReturn(order);
        when(orderMapper.update(any(InspectionOrder.class), any())).thenReturn(1);
        when(taskMapper.selectById(11L)).thenReturn(task);
    }

    private OrderConfirmDTO confirmDto(String result, String conclusion)
    {
        OrderConfirmDTO dto = new OrderConfirmDTO();
        dto.setResult(result);
        dto.setConclusion(conclusion);
        return dto;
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
        stubConfirmFlow();
        service.confirm(77L, confirmDto(QualityStatus.Result.PASS, "全数合格"), 9L);

        JSONObject payload = capturePayload();
        for (String key : CONSUMER_KEYS)
        {
            assertTrue(payload.containsKey(key), "消费侧要读的键缺失：" + key);
        }
    }

    @Test
    void payloadKeySetIsExactlyTheContractWhenReferencesArePresent()
    {
        stubConfirmFlow();
        service.confirm(77L, confirmDto(QualityStatus.Result.PASS, "全数合格"), 9L);

        assertEquals(sorted(PRODUCER_KEYS), sorted(capturePayload().keySet()),
                "键集合变更即跨模块契约变更，需同步 OutboxConsumeTask#syncInspectionResult");
    }

    @Test
    void idAndQuantityFieldsAreJsonStringsNotNumbers()
    {
        stubConfirmFlow();
        service.confirm(77L, confirmDto(QualityStatus.Result.PASS, "全数合格"), 9L);

        JSONObject payload = capturePayload();
        assertInstanceOf(String.class, payload.get("orderId"), "消费侧 longValue(payload.getString(\"orderId\"))");
        assertInstanceOf(String.class, payload.get("taskId"));
        assertInstanceOf(String.class, payload.get("sourceId"));
        assertInstanceOf(String.class, payload.get("materialId"));
        assertInstanceOf(String.class, payload.get("passQty"), "decimal 走 toPlainString，避免 48.00 变成数字后丢标度");
        assertInstanceOf(String.class, payload.get("failQty"));
        assertInstanceOf(String.class, payload.get("lotQty"));
        assertInstanceOf(String.class, payload.get("inspectedQty"));
        assertInstanceOf(String.class, payload.get("confirmedAt"));
        assertEquals("48", payload.getString("passQty"));
        assertEquals("2", payload.getString("failQty"));
    }

    /**
     * fastjson2 默认不写 null 值键：来源单据为空时是缺键而不是 "sourceId":null。
     * 这两个键消费侧不读，属于纯留痕字段，所以缺键不影响联动；改开 WriteMapNullValue 会改变报文形态。
     */
    @Test
    void absentReferencesAreOmittedFromWireRatherThanSentAsNull()
    {
        task.setSourceId(null);
        stubConfirmFlow();
        service.confirm(77L, confirmDto(QualityStatus.Result.PASS, null), 9L);

        JSONObject payload = capturePayload();
        assertFalse(payload.containsKey("sourceId"), "null 引用不应上线成 \"sourceId\":null");
        assertFalse(payload.containsKey("conclusion"));
        assertEquals(14, payload.size(), "缺 sourceId/conclusion 时应为 14 键");
        assertTrue(payload.containsKey("batchNo"), "消费侧必需的键不受引用为空影响");
    }

    /**
     * 结论为不合格时 passQty/failQty 同时上线，消费侧按 overallResult 二选一取数；
     * 这条钉住「不因 FAIL 就不再写 passQty」，否则消费侧改判定分支时会拿不到对照数量。
     */
    @Test
    void failConclusionStillCarriesBothQuantities()
    {
        stubConfirmFlow();
        service.confirm(77L, confirmDto(QualityStatus.Result.FAIL, "批次不合格"), 9L);

        JSONObject payload = capturePayload();
        assertEquals("FAIL", payload.getString("overallResult"));
        assertEquals("48", payload.getString("passQty"));
        assertEquals("2", payload.getString("failQty"));
    }

    /** 去重键/事件类型/聚合类型是消费侧路由与幂等的依据，改一处就等于换了一条链路 */
    @Test
    void enqueueRoutingFieldsMatchConsumerDispatch()
    {
        stubConfirmFlow();
        service.confirm(77L, confirmDto(QualityStatus.Result.PASS, "全数合格"), 9L);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> typeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> aggregateCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Long> idCaptor = ArgumentCaptor.forClass(Long.class);
        verify(outboxService).enqueue(keyCaptor.capture(), typeCaptor.capture(), aggregateCaptor.capture(),
                idCaptor.capture(), anyString());
        assertEquals("QMS:INSPECTION_RESULT:77", keyCaptor.getValue());
        assertEquals(QualityStatus.EventType.INSPECTION_RESULT, typeCaptor.getValue());
        assertEquals("INSPECTION_ORDER", aggregateCaptor.getValue());
        assertEquals(77L, idCaptor.getValue());
    }
}
