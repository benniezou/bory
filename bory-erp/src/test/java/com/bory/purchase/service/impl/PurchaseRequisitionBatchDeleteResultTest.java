package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.PurchaseRequisition;
import com.bory.purchase.domain.PurchaseRequisitionItem;
import com.bory.purchase.domain.dto.BatchDeleteResult;
import com.bory.purchase.mapper.PurchaseApprovalRecordMapper;
import com.bory.purchase.mapper.PurchaseRequisitionItemMapper;
import com.bory.purchase.mapper.PurchaseRequisitionMapper;
import com.bory.purchase.service.IPurchaseOrderService;
import com.bory.purchase.service.support.PurchaseInfoFiller;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.ISysDeleteLogService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * P4-052：采购申请批量删除必须返回实际删除集合与被跳过集合（不存在的 ID），
 * 已转单申请仍整批抛出，不产生部分删除。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseRequisitionBatchDeleteResultTest
{
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PurchaseRequisition.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseRequisitionItem.class);
    }

    @Mock
    private PurchaseRequisitionMapper purchaseRequisitionMapper;

    @Mock
    private PurchaseRequisitionItemMapper purchaseRequisitionItemMapper;

    @Mock
    private PurchaseApprovalRecordMapper approvalRecordMapper;

    @Mock
    private IPurchaseOrderService purchaseOrderService;

    @Mock
    private BusinessNumberService businessNumberService;

    @Mock
    private PurchaseInfoFiller infoFiller;

    @Mock
    private ISysDeleteLogService deleteLogService;

    @InjectMocks
    private PurchaseRequisitionServiceImpl service;

    private PurchaseRequisition requisition(Long id, String prNo)
    {
        PurchaseRequisition requisition = new PurchaseRequisition();
        requisition.setId(id);
        requisition.setPrNo(prNo);
        requisition.setAuditStatus("0");
        requisition.setPrStatus("0");
        return requisition;
    }

    @Test
    void mixedIdsReturnDeletedAndSkipped()
    {
        when(purchaseRequisitionMapper.selectByIdForUpdate(201L)).thenReturn(requisition(201L, "PR-201"));
        when(purchaseRequisitionMapper.selectByIdForUpdate(888L)).thenReturn(null);
        when(purchaseRequisitionItemMapper.selectList(any())).thenReturn(List.of());

        BatchDeleteResult result = service.deleteRequisitionByIds(new Long[] { 201L, 888L });

        assertEquals(1, result.getDeletedCount());
        assertEquals(List.of(201L), result.getDeletedIds());
        assertEquals(List.of(888L), result.getSkippedIds());
        verify(purchaseRequisitionMapper).deleteById(201L);
        verify(purchaseRequisitionMapper, never()).deleteById(888L);
        verify(deleteLogService).record(eq("ERP"), eq("PURCHASE_REQUISITION"), eq(201L), eq("PR-201"), any(), isNull(), isNull());
    }

    @Test
    void convertedRequisitionAbortsWholeBatch()
    {
        when(purchaseRequisitionMapper.selectByIdForUpdate(202L)).thenReturn(requisition(202L, "PR-202"));
        PurchaseRequisitionItem converted = new PurchaseRequisitionItem();
        converted.setPrId(202L);
        converted.setOrderedQty(BigDecimal.ONE);
        when(purchaseRequisitionItemMapper.selectList(any())).thenReturn(List.of(converted));

        assertThrows(ServiceException.class, () -> service.deleteRequisitionByIds(new Long[] { 202L }));

        verify(purchaseRequisitionMapper, never()).deleteById(any(Long.class));
        verify(deleteLogService, never()).record(any(), any(), any(), any(), any(), any(), any());
    }
}
