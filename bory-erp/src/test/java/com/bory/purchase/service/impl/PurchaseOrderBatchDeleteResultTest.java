package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.domain.dto.BatchDeleteResult;
import com.bory.purchase.mapper.PurchaseApprovalRecordMapper;
import com.bory.purchase.mapper.PurchaseOrderItemMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.purchase.mapper.PurchaseReceiptMapper;
import com.bory.purchase.service.support.PurchaseInfoFiller;
import com.bory.scm.supplier.service.ISupplierService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IDeleteLogService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * P4-052：采购订单批量删除必须返回实际删除集合与被跳过集合（不存在的 ID），
 * 而任一单据业务违规时仍整批抛出、不产生部分删除。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseOrderBatchDeleteResultTest
{
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PurchaseOrder.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseOrderItem.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseReceipt.class);
    }

    @Mock
    private PurchaseOrderMapper purchaseOrderMapper;

    @Mock
    private PurchaseOrderItemMapper purchaseOrderItemMapper;

    @Mock
    private PurchaseReceiptMapper purchaseReceiptMapper;

    @Mock
    private PurchaseApprovalRecordMapper approvalRecordMapper;

    @Mock
    private BusinessNumberService businessNumberService;

    @Mock
    private PurchaseInfoFiller infoFiller;

    @Mock
    private ISupplierService supplierService;

    @Mock
    private IDeleteLogService deleteLogService;

    @InjectMocks
    private PurchaseOrderServiceImpl service;

    private PurchaseOrder order(Long id, String poNo, String auditStatus)
    {
        PurchaseOrder order = new PurchaseOrder();
        order.setId(id);
        order.setPoNo(poNo);
        order.setAuditStatus(auditStatus);
        order.setPoStatus("0");
        return order;
    }

    @Test
    void mixedIdsReturnDeletedAndSkipped()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(101L)).thenReturn(order(101L, "PO-101", "0"));
        when(purchaseOrderMapper.selectByIdForUpdate(999L)).thenReturn(null);
        when(purchaseReceiptMapper.selectCount(any())).thenReturn(0L);

        BatchDeleteResult result = service.deleteOrderByIds(new Long[] { 101L, 999L });

        assertEquals(1, result.getDeletedCount());
        assertEquals(List.of(101L), result.getDeletedIds());
        assertEquals(List.of(999L), result.getSkippedIds());
        verify(purchaseOrderMapper).deleteById(101L);
        verify(purchaseOrderMapper, never()).deleteById(999L);
        verify(deleteLogService).record(eq("ERP"), eq("PURCHASE_ORDER"), eq(101L), eq("PO-101"), any(), isNull(), isNull());
    }

    @Test
    void nonDraftOrderAbortsWholeBatch()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(102L)).thenReturn(order(102L, "PO-102", "2"));

        assertThrows(ServiceException.class, () -> service.deleteOrderByIds(new Long[] { 102L }));

        verify(purchaseOrderMapper, never()).deleteById(any(Long.class));
        verify(deleteLogService, never()).record(any(), any(), any(), any(), any(), any(), any());
    }
}
