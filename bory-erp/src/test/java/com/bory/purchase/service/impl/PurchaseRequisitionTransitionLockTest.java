package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseRequisition;
import com.bory.purchase.domain.PurchaseRequisitionItem;
import com.bory.purchase.domain.dto.PurchaseConvertDTO;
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
 * 采购申请状态迁移与转单：编辑/删除/审批/转单统一先锁申请头（当前读），
 * 与订单/收货的行锁纪律一致；转单剩余量按锁后快照消化，避免双人转单各生一张订单。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseRequisitionTransitionLockTest
{
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PurchaseRequisition.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseRequisitionItem.class);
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

    @Test
    void approveGoesThroughRowLock()
    {
        when(requisitionMapper.selectByIdForUpdate(10L)).thenReturn(requisition(10L, "PR-10", "0"));
        when(itemMapper.selectList(any())).thenReturn(List.of(item(101L, "5")));

        requisitionService.approveRequisition(10L, null, "tester");

        verify(requisitionMapper).selectByIdForUpdate(10L);
        verify(requisitionMapper, never()).selectById(any());
        ArgumentCaptor<PurchaseRequisition> captor = ArgumentCaptor.forClass(PurchaseRequisition.class);
        verify(requisitionMapper).updateById(captor.capture());
        assertEquals("2", captor.getValue().getAuditStatus());
    }

    @Test
    void convertLocksHeaderAndConsumesRemainderUnderSnapshot()
    {
        when(requisitionMapper.selectByIdForUpdate(11L)).thenReturn(requisition(11L, "PR-11", "2"));
        // 初始读取：已转 4 / 申请 10 → 剩余 6；回写后重读：已转 10 → 单据状态置已转订单
        when(itemMapper.selectList(any())).thenReturn(
                List.of(orderedItem(201L, "10", "4")), List.of(orderedItem(201L, "10", "10")));
        when(purchaseOrderService.createOrder(any())).thenReturn(77L);

        PurchaseConvertDTO dto = new PurchaseConvertDTO();
        dto.setPrId(11L);
        dto.setSupplierId(9L);

        Long poId = requisitionService.convertToOrder(dto);

        assertEquals(77L, poId);
        verify(requisitionMapper).selectByIdForUpdate(11L);
        verify(requisitionMapper, never()).selectById(any());

        ArgumentCaptor<PurchaseOrder> orderCaptor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(purchaseOrderService).createOrder(orderCaptor.capture());
        assertEquals(0, orderCaptor.getValue().getItems().get(0).getOrderQty()
                .compareTo(new BigDecimal("6")));

        ArgumentCaptor<PurchaseRequisitionItem> itemCaptor =
                ArgumentCaptor.forClass(PurchaseRequisitionItem.class);
        verify(itemMapper).updateById(itemCaptor.capture());
        assertEquals(0, itemCaptor.getValue().getOrderedQty().compareTo(new BigDecimal("10")));
        assertEquals("2", itemCaptor.getValue().getLineStatus());

        ArgumentCaptor<PurchaseRequisition> prCaptor = ArgumentCaptor.forClass(PurchaseRequisition.class);
        verify(requisitionMapper).updateById(prCaptor.capture());
        assertEquals("2", prCaptor.getValue().getPrStatus());
    }

    @Test
    void updateLocksHeaderBeforeStateCheck()
    {
        when(requisitionMapper.selectByIdForUpdate(12L)).thenReturn(requisition(12L, "PR-12", "0"));
        when(itemMapper.selectList(any())).thenReturn(List.of());

        PurchaseRequisition form = new PurchaseRequisition();
        form.setId(12L);
        PurchaseRequisitionItem item = new PurchaseRequisitionItem();
        item.setMaterialId(501L);
        item.setUnitId(9L);
        item.setApplyQty(new BigDecimal("3"));
        form.setItems(List.of(item));

        requisitionService.updateRequisition(form);

        verify(requisitionMapper).selectByIdForUpdate(12L);
        verify(requisitionMapper, never()).selectById(any());
        ArgumentCaptor<PurchaseRequisition> captor = ArgumentCaptor.forClass(PurchaseRequisition.class);
        verify(requisitionMapper).updateById(captor.capture());
        assertEquals("PR-12", captor.getValue().getPrNo());
    }

    private PurchaseRequisition requisition(Long id, String prNo, String auditStatus)
    {
        PurchaseRequisition pr = new PurchaseRequisition();
        pr.setId(id);
        pr.setPrNo(prNo);
        pr.setAuditStatus(auditStatus);
        pr.setPrStatus("0");
        return pr;
    }

    private PurchaseRequisitionItem item(Long id, String applyQty)
    {
        PurchaseRequisitionItem item = new PurchaseRequisitionItem();
        item.setId(id);
        item.setApplyQty(new BigDecimal(applyQty));
        item.setOrderedQty(BigDecimal.ZERO);
        item.setLineStatus("0");
        return item;
    }

    private PurchaseRequisitionItem orderedItem(Long id, String applyQty, String orderedQty)
    {
        PurchaseRequisitionItem item = item(id, applyQty);
        item.setOrderedQty(new BigDecimal(orderedQty));
        assertTrue(item.getOrderedQty().signum() >= 0);
        return item;
    }
}
