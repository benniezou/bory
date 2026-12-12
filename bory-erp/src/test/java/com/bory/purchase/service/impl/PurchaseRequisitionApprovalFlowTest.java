package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.PurchaseApprovalRecord;
import com.bory.purchase.domain.PurchaseRequisition;
import com.bory.purchase.domain.PurchaseRequisitionItem;
import com.bory.purchase.mapper.PurchaseApprovalRecordMapper;
import com.bory.purchase.mapper.PurchaseRequisitionItemMapper;
import com.bory.purchase.mapper.PurchaseRequisitionMapper;
import com.bory.purchase.service.IPurchaseOrderService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 采购申请审批闭环（Q067 / BORY-12-0142）：
 * AUDIT_REJECTED(3) 与 PR_CLOSED(3) 此前只有读侧守卫、没有写侧入口，
 * 本测试锁定 reject/withdraw/close 三个写入路径与 purchase_approval_record 留痕。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseRequisitionApprovalFlowTest
{
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PurchaseRequisition.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseRequisitionItem.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseApprovalRecord.class);
    }

    @Mock
    private PurchaseRequisitionMapper requisitionMapper;

    @Mock
    private PurchaseRequisitionItemMapper itemMapper;

    @Mock
    private PurchaseApprovalRecordMapper approvalRecordMapper;

    @Mock
    private IPurchaseOrderService purchaseOrderService;

    @InjectMocks
    private PurchaseRequisitionServiceImpl requisitionService;

    private PurchaseRequisition requisition(Long id, String auditStatus, String prStatus)
    {
        PurchaseRequisition pr = new PurchaseRequisition();
        pr.setId(id);
        pr.setPrNo("PR-" + id);
        pr.setAuditStatus(auditStatus);
        pr.setPrStatus(prStatus);
        return pr;
    }

    private PurchaseRequisitionItem item(Long id, String applyQty, String orderedQty)
    {
        PurchaseRequisitionItem item = new PurchaseRequisitionItem();
        item.setId(id);
        item.setLineNo(10);
        item.setApplyQty(new BigDecimal(applyQty));
        item.setOrderedQty(new BigDecimal(orderedQty));
        item.setLineStatus("0");
        return item;
    }

    @Test
    void rejectWritesRejectedStatusOpinionAndTrail()
    {
        when(requisitionMapper.selectByIdForUpdate(1L)).thenReturn(requisition(1L, "0", "0"));
        when(requisitionMapper.updateById(any(PurchaseRequisition.class))).thenReturn(1);

        assertEquals(1, requisitionService.rejectRequisition(1L, "需求不成立", "mgr"));

        ArgumentCaptor<PurchaseRequisition> captor = ArgumentCaptor.forClass(PurchaseRequisition.class);
        verify(requisitionMapper).updateById(captor.capture());
        assertEquals("3", captor.getValue().getAuditStatus());
        assertEquals("需求不成立", captor.getValue().getAuditOpinion());

        ArgumentCaptor<PurchaseApprovalRecord> record = ArgumentCaptor.forClass(PurchaseApprovalRecord.class);
        verify(approvalRecordMapper).insert(record.capture());
        assertEquals("PR", record.getValue().getDocType());
        assertEquals("PR-1", record.getValue().getDocNo());
        assertEquals("REJECT", record.getValue().getAction());
        assertEquals("0", record.getValue().getFromStatus());
        assertEquals("3", record.getValue().getToStatus());
        assertEquals("mgr", record.getValue().getOperatorName());
    }

    @Test
    void rejectRequiresOpinion()
    {
        when(requisitionMapper.selectByIdForUpdate(2L)).thenReturn(requisition(2L, "0", "0"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> requisitionService.rejectRequisition(2L, null, "mgr"));
        assertTrue(ex.getMessage().contains("必须填写审批意见"), ex.getMessage());
        verify(requisitionMapper, never()).updateById(any(PurchaseRequisition.class));
    }

    @Test
    void rejectBlockedWhenAlreadyApproved()
    {
        when(requisitionMapper.selectByIdForUpdate(3L)).thenReturn(requisition(3L, "2", "0"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> requisitionService.rejectRequisition(3L, "想驳回", "mgr"));
        assertTrue(ex.getMessage().contains("已通过请先撤销审批"), ex.getMessage());
        verify(approvalRecordMapper, never()).insert(any(PurchaseApprovalRecord.class));
    }

    @Test
    void withdrawClearsApprovalSnapshotAndWritesTrail()
    {
        PurchaseRequisition approved = requisition(4L, "2", "0");
        approved.setApprovedBy("mgr");
        when(requisitionMapper.selectByIdForUpdate(4L)).thenReturn(approved);
        when(itemMapper.selectList(any())).thenReturn(List.of(item(41L, "10", "0")));

        assertEquals(1, requisitionService.withdrawRequisition(4L, "预算取消", "buyer"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaUpdateWrapper<PurchaseRequisition>> wrapper =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(requisitionMapper).update(isNull(), wrapper.capture());
        String sqlSet = wrapper.getValue().getSqlSet();
        assertTrue(sqlSet.contains("audit_status="), sqlSet);
        assertTrue(sqlSet.contains("approved_by="), sqlSet);
        assertTrue(sqlSet.contains("approved_time="), sqlSet);
        assertTrue(wrapper.getValue().getParamNameValuePairs().containsValue("0"));
        assertTrue(wrapper.getValue().getParamNameValuePairs().containsValue("预算取消"));

        ArgumentCaptor<PurchaseApprovalRecord> record = ArgumentCaptor.forClass(PurchaseApprovalRecord.class);
        verify(approvalRecordMapper).insert(record.capture());
        assertEquals("WITHDRAW", record.getValue().getAction());
        assertEquals("2", record.getValue().getFromStatus());
        assertEquals("0", record.getValue().getToStatus());
    }

    @Test
    void withdrawBlockedWhenConverted()
    {
        when(requisitionMapper.selectByIdForUpdate(5L)).thenReturn(requisition(5L, "2", "1"));
        when(itemMapper.selectList(any())).thenReturn(List.of(item(51L, "10", "6")));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> requisitionService.withdrawRequisition(5L, null, "buyer"));
        assertTrue(ex.getMessage().contains("已发生转单"), ex.getMessage());
        verify(requisitionMapper, never()).update(isNull(), any());
        verify(approvalRecordMapper, never()).insert(any(PurchaseApprovalRecord.class));
    }

    @Test
    void closeWritesPrClosedAndTrail()
    {
        when(requisitionMapper.selectByIdForUpdate(6L)).thenReturn(requisition(6L, "2", "1"));
        when(requisitionMapper.updateById(any(PurchaseRequisition.class))).thenReturn(1);

        assertEquals(1, requisitionService.closeRequisition(6L, "剩余需求取消", "buyer"));

        ArgumentCaptor<PurchaseRequisition> captor = ArgumentCaptor.forClass(PurchaseRequisition.class);
        verify(requisitionMapper).updateById(captor.capture());
        assertEquals("3", captor.getValue().getPrStatus());

        ArgumentCaptor<PurchaseApprovalRecord> record = ArgumentCaptor.forClass(PurchaseApprovalRecord.class);
        verify(approvalRecordMapper).insert(record.capture());
        assertEquals("CLOSE", record.getValue().getAction());
        assertEquals("1", record.getValue().getFromStatus());
        assertEquals("3", record.getValue().getToStatus());
        assertEquals("剩余需求取消", record.getValue().getOpinion());
    }

    @Test
    void closeBlockedWhenFullyOrdered()
    {
        when(requisitionMapper.selectByIdForUpdate(7L)).thenReturn(requisition(7L, "2", "2"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> requisitionService.closeRequisition(7L, null, "buyer"));
        assertTrue(ex.getMessage().contains("已全部转订单"), ex.getMessage());
        verify(requisitionMapper, never()).updateById(any(PurchaseRequisition.class));
    }

    @Test
    void closeBlockedWhenNotApproved()
    {
        when(requisitionMapper.selectByIdForUpdate(8L)).thenReturn(requisition(8L, "0", "0"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> requisitionService.closeRequisition(8L, null, "buyer"));
        assertTrue(ex.getMessage().contains("仅已通过的采购申请允许关闭"), ex.getMessage());
    }

    @Test
    void approveWritesHeaderSnapshotAndTrail()
    {
        when(requisitionMapper.selectByIdForUpdate(9L)).thenReturn(requisition(9L, "0", "0"));
        when(itemMapper.selectList(any())).thenReturn(List.of(item(91L, "5", "0")));
        when(requisitionMapper.updateById(any(PurchaseRequisition.class))).thenReturn(1);

        assertEquals(1, requisitionService.approveRequisition(9L, "按计划执行", "mgr"));

        ArgumentCaptor<PurchaseRequisition> captor = ArgumentCaptor.forClass(PurchaseRequisition.class);
        verify(requisitionMapper).updateById(captor.capture());
        assertEquals("2", captor.getValue().getAuditStatus());
        assertEquals("mgr", captor.getValue().getApprovedBy());
        assertEquals("按计划执行", captor.getValue().getAuditOpinion());
        assertNotNull(captor.getValue().getApprovedTime());

        ArgumentCaptor<PurchaseApprovalRecord> record = ArgumentCaptor.forClass(PurchaseApprovalRecord.class);
        verify(approvalRecordMapper).insert(record.capture());
        assertEquals("APPROVE", record.getValue().getAction());
        assertEquals("mgr", record.getValue().getOperatorName());
    }
}
