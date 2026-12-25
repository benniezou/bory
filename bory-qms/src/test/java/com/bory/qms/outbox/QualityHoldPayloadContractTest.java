package com.bory.qms.outbox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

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
import com.bory.qms.hold.domain.QualityHold;
import com.bory.qms.hold.domain.QualityHoldEvent;
import com.bory.qms.hold.domain.dto.HoldReleaseDTO;
import com.bory.qms.hold.mapper.QualityHoldEventMapper;
import com.bory.qms.hold.mapper.QualityHoldMapper;
import com.bory.qms.hold.service.impl.QualityHoldServiceImpl;
import com.bory.qms.noncon.domain.Nonconformance;
import com.bory.qms.noncon.mapper.NonconformanceMapper;
import com.bory.qms.outbox.domain.IntegrationOutbox;
import com.bory.qms.outbox.service.IQualityOutboxService;
import com.bory.qms.statuslog.service.IStatusLogService;
import com.bory.system.service.IBusinessCodeService;

/**
 * N-210：质量冻结事件的报文键名是 QMS 到 ERP 的硬契约，此处钉住生产侧输出。
 * <p>
 * 消费侧在 {@code bory-erp} 的 {@code OutboxConsumeTask#syncHoldOrRelease}（按 holdId/holdNo/materialId/
 * batchNo/warehouseId/locationId/qty 逐键取值，holdId 或 holdNo 取不到直接抛错），但两个模块之间没有依赖，
 * 写不出跨模块往返用例；且既有测试对 payload 一律用 anyString()，改键名或把 qty 从字符串换成数字都不会有用例变红。
 * 本类改为把「消费侧读哪些键、值必须是什么 JSON 类型」写死在生产侧断言里。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class QualityHoldPayloadContractTest
{
    /** 消费侧 OutboxConsumeTask#syncHoldOrRelease 实际读取的键 */
    private static final List<String> CONSUMER_KEYS = List.of(
            "holdId", "holdNo", "materialId", "batchNo", "warehouseId", "locationId", "qty");

    /** 生产侧当前产出的全量键（改名即视为契约变更，需同步消费侧） */
    private static final List<String> PRODUCER_KEYS = List.of(
            "schemaVersion", "holdId", "holdNo", "ncrId", "eventType", "inventoryRefType", "inventoryRefId",
            "materialId", "batchNo", "warehouseId", "locationId", "qty", "holdStatus", "reason");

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

    @InjectMocks
    private QualityHoldServiceImpl service;

    private final AtomicLong eventIdSeq = new AtomicLong(9000L);
    private QualityHold hold;

    @BeforeEach
    void setUp()
    {
        hold = new QualityHold();
        hold.setId(5L);
        hold.setHoldNo("QH-2026-001");
        hold.setHoldQty(new BigDecimal("30"));
        hold.setReleasedQty(BigDecimal.ZERO);
        hold.setHoldStatus(QualityStatus.HoldStatus.HELD);
        hold.setNcrId(null);
        hold.setInventoryRefType("INVENTORY_REF");
        hold.setInventoryRefId(77L);
        hold.setMaterialId(5001L);
        hold.setBatchNo("B20261224");
        hold.setWarehouseId(9L);
        hold.setLocationId(11L);
    }

    private List<String> sorted(java.util.Collection<String> keys)
    {
        return keys.stream().sorted().toList();
    }

    private JSONObject capturePayload()
    {
        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(outboxService, times(1))
                .enqueue(anyString(), anyString(), anyString(), anyLong(), payloadCaptor.capture());
        return JSON.parseObject(payloadCaptor.getValue());
    }

    private void stubReleaseFlow()
    {
        when(holdMapper.selectByIdForUpdate(5L)).thenReturn(hold);
        when(holdMapper.update(any(), any())).thenReturn(1);
        when(eventMapper.insert(any(QualityHoldEvent.class))).thenAnswer(invocation ->
        {
            QualityHoldEvent event = invocation.getArgument(0, QualityHoldEvent.class);
            event.setId(eventIdSeq.incrementAndGet());
            return 1;
        });
    }

    private HoldReleaseDTO releaseDto(String qty)
    {
        HoldReleaseDTO dto = new HoldReleaseDTO();
        dto.setHoldId(5L);
        dto.setReleaseQty(new BigDecimal(qty));
        dto.setReason("复检合格释放");
        return dto;
    }

    @Test
    void releasePayloadContainsEveryKeyConsumerReads()
    {
        stubReleaseFlow();
        service.release(releaseDto("10"), 9L);

        JSONObject payload = capturePayload();
        for (String key : CONSUMER_KEYS)
        {
            assertTrue(payload.containsKey(key), "消费侧要读的键缺失：" + key);
        }
    }

    @Test
    void releasePayloadKeySetIsExactlyTheContractWhenReferencesArePresent()
    {
        hold.setNcrId(66L);
        stubReleaseFlow();
        service.release(releaseDto("10"), 9L);

        assertEquals(sorted(PRODUCER_KEYS), sorted(capturePayload().keySet()),
                "键集合变更即跨模块契约变更，需同步 OutboxConsumeTask 与消费侧用例");
    }

    /**
     * fastjson2 默认不写 null 值键，所以「引用为空」在报文里表现为缺键而非 "ncrId":null。
     * 消费侧 OutboxConsumeTask#listCandidates 把缺 warehouseId/locationId 当「不按仓库/地点过滤」，
     * 与冻结单本身可跨仓库冻结的语义一致；这条一旦改成 WriteMapNullValue，报文形态就变了，必须留用例。
     */
    @Test
    void absentReferencesAreOmittedFromWireRatherThanSentAsNull()
    {
        stubReleaseFlow();
        service.release(releaseDto("10"), 9L);

        JSONObject payload = capturePayload();
        assertTrue(!payload.containsKey("ncrId"), "null 引用不应上线成 \"ncrId\":null");
        assertEquals(13, payload.size(), "缺 ncrId 时应为 13 键");
        assertNotNull(payload.getString("batchNo"));
    }

    @Test
    void quantityFieldsAreJsonStringsNotNumbers()
    {
        stubReleaseFlow();
        service.release(releaseDto("10"), 9L);

        JSONObject payload = capturePayload();
        assertInstanceOf(String.class, payload.get("qty"), "qty 必须是字符串，消费侧按 payload.getString(\"qty\") 取数");
        assertInstanceOf(String.class, payload.get("holdId"), "BIGINT id 走字符串出口，防前端/下游精度丢失");
        assertInstanceOf(String.class, payload.get("materialId"));
        assertInstanceOf(String.class, payload.get("warehouseId"));
        assertInstanceOf(String.class, payload.get("locationId"));
        assertEquals(0, new BigDecimal(payload.getString("qty")).compareTo(new BigDecimal("10")));
    }

    @Test
    void schemaVersionStaysOnPayloadForConsumerForwardCompat()
    {
        stubReleaseFlow();
        service.release(releaseDto("10"), 9L);

        assertEquals(1, capturePayload().getIntValue("schemaVersion"));
    }
}
