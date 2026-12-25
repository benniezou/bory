package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.PurchaseApprovalRecord;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.domain.PurchaseReceiptItem;
import com.bory.purchase.mapper.PurchaseApprovalRecordMapper;
import com.bory.purchase.mapper.PurchaseOrderItemMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.purchase.mapper.PurchaseReceiptMapper;
import com.bory.purchase.service.support.PurchaseInfoFiller;
import com.bory.scm.supplier.control.service.IScmSupplierControlGuard;
import com.bory.scm.supplier.control.support.ScmSupplierControlModeSupport;
import com.bory.system.service.IConfigService;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.service.ISupplierService;
import com.bory.system.number.service.BusinessNumberService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 采购订单状态迁移与收货回写的并发纪律：
 * 审批/关闭/编辑/删除/收货都必须先经 selectByIdForUpdate 锁订单头，
 * 且已关闭订单不得再被审批生效。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseOrderTransitionLockTest
{
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PurchaseOrder.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseOrderItem.class);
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
    private IScmSupplierControlGuard supplierControlGuard;

    @InjectMocks
    private PurchaseOrderServiceImpl orderService;

    @BeforeEach
    void injectControlModeSupport() throws Exception
    {
        java.lang.reflect.Field f = PurchaseOrderServiceImpl.class.getDeclaredField("controlModeSupport");
        f.setAccessible(true);
        f.set(orderService, new ScmSupplierControlModeSupport(mock(IConfigService.class)));
    }

    @InjectMocks
    private PurchaseReceiptServiceImpl receiptService;

    @Test
    void approveUsesRowLockAndRejectsClosedOrder()
    {
        PurchaseOrder closed = new PurchaseOrder();
        closed.setId(9L);
        closed.setPoNo("PO-CLOSED");
        closed.setAuditStatus("0");
        closed.setPoStatus("3");
        when(purchaseOrderMapper.selectByIdForUpdate(9L)).thenReturn(closed);

        ServiceException ex = assertThrows(ServiceException.class, () -> orderService.approveOrder(9L, null, "tester"));
        assertTrue(ex.getMessage().contains("已关闭"), "已关闭订单审批必须被拒绝: " + ex.getMessage());
        verify(purchaseOrderMapper).selectByIdForUpdate(9L);
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
    }

    @Test
    void approveSuccessPathGoesThroughRowLock()
    {
        PurchaseOrder draft = new PurchaseOrder();
        draft.setId(7L);
        draft.setSupplierId(3L);
        draft.setAuditStatus("0");
        draft.setPoStatus("0");
        Supplier supplier = new Supplier();
        supplier.setId(3L);
        supplier.setStatus("0");
        when(supplierService.selectSupplierById(3L)).thenReturn(supplier);
        when(purchaseOrderMapper.selectByIdForUpdate(7L)).thenReturn(draft);
        when(purchaseOrderItemMapper.selectList(any())).thenReturn(List.of(new PurchaseOrderItem()));
        when(purchaseOrderMapper.updateById(any(PurchaseOrder.class))).thenReturn(1);

        assertEquals(1, orderService.approveOrder(7L, "价格复核无误", "tester"));
        verify(purchaseOrderMapper).selectByIdForUpdate(7L);
        verify(purchaseOrderMapper, never()).selectById(7L);
        ArgumentCaptor<PurchaseOrder> captor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(purchaseOrderMapper).updateById(captor.capture());
        assertEquals("2", captor.getValue().getAuditStatus());
        // 审批人/时间/意见必须与状态同条 UPDATE 落库（Q067）
        assertEquals("tester", captor.getValue().getApprovedBy());
        assertEquals("价格复核无误", captor.getValue().getAuditOpinion());
        assertNotNull(captor.getValue().getApprovedTime());
        // 每次成功的状态迁移都追加一条留痕
        ArgumentCaptor<PurchaseApprovalRecord> record = ArgumentCaptor.forClass(PurchaseApprovalRecord.class);
        verify(approvalRecordMapper).insert(record.capture());
        assertEquals("APPROVE", record.getValue().getAction());
        assertEquals("0", record.getValue().getFromStatus());
        assertEquals("2", record.getValue().getToStatus());
    }

    @Test
    void closeOrderGoesThroughRowLock()
    {
        PurchaseOrder waiting = new PurchaseOrder();
        waiting.setId(5L);
        // 关闭语义收紧后：仅已生效且执行中允许（见 PurchaseOrderCloseGuardTest）
        waiting.setAuditStatus("2");
        waiting.setPoStatus("0");
        when(purchaseOrderMapper.selectByIdForUpdate(5L)).thenReturn(waiting);
        when(purchaseOrderMapper.updateById(any(PurchaseOrder.class))).thenReturn(1);

        assertEquals(1, orderService.closeOrder(5L));
        verify(purchaseOrderMapper).selectByIdForUpdate(5L);
        ArgumentCaptor<PurchaseOrder> captor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(purchaseOrderMapper).updateById(captor.capture());
        assertEquals("3", captor.getValue().getPoStatus());
    }

    @Test
    void createReceiptLocksOrderBeforeStatusChecks()
    {
        PurchaseOrder draft = new PurchaseOrder();
        draft.setId(3L);
        draft.setPoNo("PO-DRAFT");
        draft.setAuditStatus("0");
        draft.setPoStatus("0");
        when(purchaseOrderMapper.selectByIdForUpdate(3L)).thenReturn(draft);

        PurchaseReceipt receipt = new PurchaseReceipt();
        receipt.setPoId(3L);
        PurchaseReceiptItem item = new PurchaseReceiptItem();
        item.setPoItemId(11L);
        receipt.setItems(List.of(item));

        ServiceException ex = assertThrows(ServiceException.class, () -> receiptService.createReceipt(receipt));
        assertTrue(ex.getMessage().contains("尚未审批生效"), ex.getMessage());
        verify(purchaseOrderMapper).selectByIdForUpdate(3L);
        verify(purchaseOrderMapper, never()).selectById(3L);
    }
}
