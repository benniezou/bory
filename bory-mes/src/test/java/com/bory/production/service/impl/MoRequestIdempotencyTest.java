package com.bory.production.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;

import com.bory.inventory.service.IInventoryIssueService;
import com.bory.inventory.service.IStockReceiptService;
import com.bory.production.domain.ProductionOrder;
import com.bory.production.domain.ProductionOrderStateLog;
import com.bory.production.domain.ProductionWorkReport;
import com.bory.production.domain.dto.MoCompleteRequest;
import com.bory.production.domain.dto.MoPickRequest;
import com.bory.production.mapper.ProductionOrderMapper;
import com.bory.production.mapper.ProductionOrderStateLogMapper;
import com.bory.production.mapper.ProductionWorkReportMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * MES 请求级幂等（SM-5.7-005）：领料/报工/完工按 requestId 命中工单状态日志幂等键，
 * 重试直接返回首次结果，不重复扣料、累计工时或入库。
 */
class MoRequestIdempotencyTest
{
    private ProductionOrderMapper moMapper;
    private ProductionOrderStateLogMapper stateLogMapper;
    private ProductionWorkReportMapper reportMapper;
    private IInventoryIssueService issueService;
    private IStockReceiptService receiptService;
    private ProductionOrderServiceImpl service;

    @BeforeEach
    void setUp()
    {
        moMapper = mock(ProductionOrderMapper.class);
        stateLogMapper = mock(ProductionOrderStateLogMapper.class);
        reportMapper = mock(ProductionWorkReportMapper.class);
        issueService = mock(IInventoryIssueService.class);
        receiptService = mock(IStockReceiptService.class);
        service = new ProductionOrderServiceImpl();
        inject(service, "moMapper", moMapper);
        inject(service, "stateLogMapper", stateLogMapper);
        inject(service, "reportMapper", reportMapper);
        inject(service, "issueService", issueService);
        inject(service, "receiptService", receiptService);
    }

    @Test
    void duplicatePickReturnsPriorIssueNosWithoutIssuingAgain()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo());
        when(stateLogMapper.countByIdempotencyKey(1L, "PICK:req-pick")).thenReturn(1);
        when(stateLogMapper.selectOne(any())).thenReturn(log("{\"issueNos\":\"ISS-1,ISS-2\"}"));

        MoPickRequest request = new MoPickRequest();
        request.setMoId(1L);
        request.setRequestId(" req-pick ");

        assertEquals(List.of("ISS-1", "ISS-2"), service.pickMaterials(request, "tester"));
        verifyNoInteractions(issueService);
    }

    @Test
    void duplicateReportReturnsPriorReportWithoutInsertingAgain()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo());
        when(stateLogMapper.countByIdempotencyKey(1L, "REPORT:req-report")).thenReturn(1);
        when(stateLogMapper.selectOne(any())).thenReturn(log("{\"reportNo\":\"RPT-2026-001\"}"));
        ProductionWorkReport existing = new ProductionWorkReport();
        existing.setId(5L);
        existing.setReportNo("RPT-2026-001");
        when(reportMapper.selectOne(any())).thenReturn(existing);

        ProductionWorkReport request = new ProductionWorkReport();
        request.setMoId(1L);
        request.setRequestId("req-report");

        assertEquals(5L, service.reportWork(request, "tester").getId());
        verify(reportMapper, never()).insert(any(ProductionWorkReport.class));
    }

    @Test
    void duplicateCompletionReturnsPriorReceiptWithoutPostingAgain()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo());
        when(stateLogMapper.countByIdempotencyKey(1L, "COMPLETE:req-complete")).thenReturn(1);
        when(stateLogMapper.selectOne(any())).thenReturn(log("{\"receiptId\":\"123\"}"));

        MoCompleteRequest request = new MoCompleteRequest();
        request.setMoId(1L);
        request.setRequestId("req-complete");

        assertEquals(123L, service.completeMo(request, "tester"));
        verifyNoInteractions(receiptService);
    }

    private ProductionOrder mo()
    {
        ProductionOrder mo = new ProductionOrder();
        mo.setId(1L);
        mo.setMoNo("MO-2026-001");
        mo.setMoStatus("RELEASED");
        return mo;
    }

    private ProductionOrderStateLog log(String payload)
    {
        ProductionOrderStateLog log = new ProductionOrderStateLog();
        log.setOrderId(1L);
        log.setExtPayload(payload);
        return log;
    }

    private static void inject(Object target, String field, Object value)
    {
        try
        {
            Field f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }
}
