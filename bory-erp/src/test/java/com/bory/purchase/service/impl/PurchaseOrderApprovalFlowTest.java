package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.PurchaseApprovalRecord;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.mapper.PurchaseApprovalRecordMapper;
import com.bory.purchase.mapper.PurchaseOrderItemMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.purchase.mapper.PurchaseReceiptMapper;
import com.bory.scm.supplier.control.service.IScmSupplierControlGuard;
import com.bory.scm.supplier.control.support.ScmSupplierControlModeSupport;
import com.bory.system.service.IConfigService;
import com.bory.scm.supplier.service.ISupplierService;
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
 * 采购订单审批闭环（Q067 / BORY-12-0142）：
 * AUDIT_REJECTED(3) 必须有写入路径（reject），已生效必须可撤回（withdraw），
 * 每个动作都要落审批人/时间/意见快照并追加一条 purchase_approval_record 流水；
 * 所有状态迁移沿用 selectByIdForUpdate 行锁纪律。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseOrderApprovalFlowTest
{
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PurchaseOrder.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseOrderItem.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseReceipt.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseApprovalRecord.class);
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

    private PurchaseOrder order(Long id, String auditStatus, String poStatus)
    {
        PurchaseOrder order = new PurchaseOrder();
        order.setId(id);
        order.setPoNo("PO-" + id);
        order.setAuditStatus(auditStatus);
        order.setPoStatus(poStatus);
        return order;
    }

    @Test
    void rejectWritesRejectedStatusOpinionAndTrail()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(1L)).thenReturn(order(1L, "0", "0"));
        when(purchaseOrderMapper.updateById(any(PurchaseOrder.class))).thenReturn(1);

        assertEquals(1, orderService.rejectOrder(1L, "价格高于协议价，先谈价", "boss"));

        ArgumentCaptor<PurchaseOrder> captor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(purchaseOrderMapper).updateById(captor.capture());
        assertEquals("3", captor.getValue().getAuditStatus());
        assertEquals("价格高于协议价，先谈价", captor.getValue().getAuditOpinion());

        ArgumentCaptor<PurchaseApprovalRecord> record = ArgumentCaptor.forClass(PurchaseApprovalRecord.class);
        verify(approvalRecordMapper).insert(record.capture());
        assertEquals("PO", record.getValue().getDocType());
        assertEquals("PO-1", record.getValue().getDocNo());
        assertEquals("REJECT", record.getValue().getAction());
        assertEquals("0", record.getValue().getFromStatus());
        assertEquals("3", record.getValue().getToStatus());
        assertEquals("boss", record.getValue().getOperatorName());
        assertNotNull(record.getValue().getActionTime());
    }

    @Test
    void rejectRequiresOpinion()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(1L)).thenReturn(order(1L, "0", "0"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> orderService.rejectOrder(1L, " ", "boss"));
        assertTrue(ex.getMessage().contains("必须填写审批意见"), ex.getMessage());
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
        verify(approvalRecordMapper, never()).insert(any(PurchaseApprovalRecord.class));
    }

    @Test
    void rejectBlockedWhenOrderAlreadyApproved()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(1L)).thenReturn(order(1L, "2", "0"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> orderService.rejectOrder(1L, "想驳回", "boss"));
        assertTrue(ex.getMessage().contains("已生效请先撤销审批"), ex.getMessage());
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
    }

    @Test
    void withdrawClearsApprovalSnapshotAndWritesTrail()
    {
        PurchaseOrder approved = order(2L, "2", "0");
        approved.setApprovedBy("boss");
        when(purchaseOrderMapper.selectByIdForUpdate(2L)).thenReturn(approved);
        when(purchaseReceiptMapper.selectCount(any())).thenReturn(0L);

        assertEquals(1, orderService.withdrawOrder(2L, "需求变更重谈", "buyer"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaUpdateWrapper<PurchaseOrder>> wrapper =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(purchaseOrderMapper).update(isNull(), wrapper.capture());
        String sqlSet = wrapper.getValue().getSqlSet();
        // 撤销必须回落草稿并显式清空审批人/时间快照（updateById 写不了 null）
        assertTrue(sqlSet.contains("audit_status="), sqlSet);
        assertTrue(sqlSet.contains("approved_by="), sqlSet);
        assertTrue(sqlSet.contains("approved_time="), sqlSet);
        assertTrue(wrapper.getValue().getParamNameValuePairs().containsValue("0"),
                "audit_status 必须置回 0: " + wrapper.getValue().getParamNameValuePairs());
        assertTrue(wrapper.getValue().getParamNameValuePairs().containsValue("需求变更重谈"));

        ArgumentCaptor<PurchaseApprovalRecord> record = ArgumentCaptor.forClass(PurchaseApprovalRecord.class);
        verify(approvalRecordMapper).insert(record.capture());
        assertEquals("WITHDRAW", record.getValue().getAction());
        assertEquals("2", record.getValue().getFromStatus());
        assertEquals("0", record.getValue().getToStatus());
        assertEquals("buyer", record.getValue().getOperatorName());
    }

    @Test
    void withdrawBlockedWhenReceiptsExist()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(3L)).thenReturn(order(3L, "2", "1"));
        when(purchaseReceiptMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> orderService.withdrawOrder(3L, "想撤回", "buyer"));
        assertTrue(ex.getMessage().contains("不允许撤销审批"), ex.getMessage());
        verify(purchaseOrderMapper, never()).update(isNull(), any());
        verify(approvalRecordMapper, never()).insert(any(PurchaseApprovalRecord.class));
    }

    @Test
    void withdrawBlockedWhenClosed()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(4L)).thenReturn(order(4L, "2", "3"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> orderService.withdrawOrder(4L, null, "buyer"));
        assertTrue(ex.getMessage().contains("已关闭"), ex.getMessage());
        verify(approvalRecordMapper, never()).insert(any(PurchaseApprovalRecord.class));
    }

    @Test
    void approveWritesHeaderSnapshotAndTrail()
    {
        PurchaseOrder draft = order(5L, "0", "0");
        draft.setSupplierId(9L);
        com.bory.scm.supplier.domain.Supplier supplier = new com.bory.scm.supplier.domain.Supplier();
        supplier.setId(9L);
        supplier.setStatus("0");
        when(supplierService.selectSupplierById(9L)).thenReturn(supplier);
        when(purchaseOrderMapper.selectByIdForUpdate(5L)).thenReturn(draft);
        when(purchaseOrderItemMapper.selectList(any())).thenReturn(List.of(new PurchaseOrderItem()));
        when(purchaseOrderMapper.updateById(any(PurchaseOrder.class))).thenReturn(1);

        assertEquals(1, orderService.approveOrder(5L, null, "boss"));

        ArgumentCaptor<PurchaseOrder> captor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(purchaseOrderMapper).updateById(captor.capture());
        assertEquals("2", captor.getValue().getAuditStatus());
        assertEquals("boss", captor.getValue().getApprovedBy());
        assertNotNull(captor.getValue().getApprovedTime());
        assertNotNull(captor.getValue().getAuditOpinion(), "意见缺省也要有默认文案");

        ArgumentCaptor<PurchaseApprovalRecord> record = ArgumentCaptor.forClass(PurchaseApprovalRecord.class);
        verify(approvalRecordMapper).insert(record.capture());
        assertEquals("APPROVE", record.getValue().getAction());
        assertEquals("0", record.getValue().getFromStatus());
        assertEquals("2", record.getValue().getToStatus());
    }

    @Test
    void approveIdempotentSkipWritesNoTrail()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(6L)).thenReturn(order(6L, "2", "0"));

        assertEquals(1, orderService.approveOrder(6L, null, "boss"));
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
        verify(approvalRecordMapper, never()).insert(any(PurchaseApprovalRecord.class));
    }

    @Test
    void closeAlsoWritesTrail()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(7L)).thenReturn(order(7L, "2", "1"));
        when(purchaseOrderMapper.updateById(any(PurchaseOrder.class))).thenReturn(1);

        assertEquals(1, orderService.closeOrder(7L));

        ArgumentCaptor<PurchaseApprovalRecord> record = ArgumentCaptor.forClass(PurchaseApprovalRecord.class);
        verify(approvalRecordMapper).insert(record.capture());
        assertEquals("CLOSE", record.getValue().getAction());
        assertEquals("1", record.getValue().getFromStatus());
        assertEquals("3", record.getValue().getToStatus());
    }
}
