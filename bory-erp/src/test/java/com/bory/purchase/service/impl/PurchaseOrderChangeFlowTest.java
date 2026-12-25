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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.purchase.domain.PurchaseApprovalRecord;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderChange;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.domain.dto.PurchaseOrderChangeDTO;
import com.bory.purchase.mapper.PurchaseApprovalRecordMapper;
import com.bory.purchase.mapper.PurchaseOrderChangeMapper;
import com.bory.purchase.mapper.PurchaseOrderItemMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.purchase.mapper.PurchaseReceiptMapper;
import com.bory.purchase.service.support.PurchaseInfoFiller;
import com.bory.scm.supplier.control.service.IScmSupplierControlGuard;
import com.bory.scm.supplier.control.support.ScmSupplierControlModeSupport;
import com.bory.system.service.IConfigService;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.service.ISupplierService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

/**
 * 采购订单变更通道（Q069 / BORY-12-0144）：
 * updateOrder 仍只放行草稿/驳回；已生效订单必须走变更单——提交只冻结前后 JSON 快照与原因、
 * 不动订单，审批通过才按 after 快照回写订单头与明细（行明细增量协调）并留审批记录，
 * 驳回不改订单；变更单审批沿用变更单行锁 + 订单头行锁，已审批幂等、旧快照版本不符拒绝套用。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseOrderChangeFlowTest
{
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, PurchaseOrder.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseOrderItem.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseOrderChange.class);
        TableInfoHelper.initTableInfo(assistant, PurchaseApprovalRecord.class);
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
    private PurchaseOrderChangeMapper changeMapper;

    @Mock
    private ISupplierService supplierService;

    @Mock
    private IScmSupplierControlGuard supplierControlGuard;

    @Mock
    private MaterialInfoFiller materialInfoFiller;

    @Mock
    private PurchaseInfoFiller infoFiller;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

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
        order.setSupplierId(9L);
        order.setBuyerUserId(3L);
        order.setOrderDate(LocalDate.of(2026, 12, 1));
        order.setDeliveryDate(LocalDate.of(2026, 12, 20));
        order.setCurrency("CNY");
        order.setTaxRate(new BigDecimal("13.00"));
        order.setPaymentDays(30);
        order.setUntaxedAmount(new BigDecimal("44.25"));
        order.setTaxAmount(new BigDecimal("5.75"));
        order.setTotalAmount(new BigDecimal("50.00"));
        order.setAuditStatus(auditStatus);
        order.setPoStatus(poStatus);
        order.setDelFlag("0");
        order.setVersion(1);
        order.setApprovedBy("boss");
        order.setApprovedTime(LocalDateTime.of(2026, 12, 2, 9, 0));
        order.setAuditOpinion("审批通过，订单生效");
        return order;
    }

    private PurchaseOrderItem item(Long id, Long poId, BigDecimal qty, BigDecimal price)
    {
        PurchaseOrderItem item = new PurchaseOrderItem();
        item.setId(id);
        item.setPoId(poId);
        item.setLineNo(10);
        item.setMaterialId(500L);
        item.setUnitId(1L);
        item.setOrderQty(qty);
        item.setUnitPrice(price);
        item.setTaxRate(new BigDecimal("13.00"));
        item.setDeliveryDate(LocalDate.of(2026, 12, 20));
        item.setReceivedQty(BigDecimal.ZERO);
        item.setQualifiedQty(BigDecimal.ZERO);
        item.setLineStatus("0");
        item.setAssetFlag("0");
        return item;
    }

    private void stubPurchasable()
    {
        Supplier supplier = new Supplier();
        supplier.setId(9L);
        supplier.setSupplierName("测试供应商");
        supplier.setStatus("0");
        when(supplierService.selectSupplierById(9L)).thenReturn(supplier);
        Material material = new Material();
        material.setId(500L);
        material.setMaterialCode("M-500");
        material.setMaterialName("测试物料");
        material.setStatus("0");
        when(materialInfoFiller.loadMaterials(any())).thenReturn(Map.of(500L, material));
    }

    private PurchaseOrder proposedOrder(Long orderId, Long itemId, BigDecimal price)
    {
        PurchaseOrder proposed = new PurchaseOrder();
        proposed.setId(orderId);
        proposed.setSupplierId(9L);
        proposed.setBuyerUserId(3L);
        proposed.setOrderDate(LocalDate.of(2026, 12, 1));
        proposed.setDeliveryDate(LocalDate.of(2026, 12, 25));
        proposed.setCurrency("CNY");
        proposed.setTaxRate(new BigDecimal("13.00"));
        proposed.setPaymentDays(30);
        List<PurchaseOrderItem> items = new ArrayList<>();
        items.add(item(itemId, orderId, new BigDecimal("10"), price));
        proposed.setItems(items);
        return proposed;
    }

    private PurchaseOrderChange pendingChange(Long id, Long poId, String afterData, Integer poVersion)
    {
        PurchaseOrderChange change = new PurchaseOrderChange();
        change.setId(id);
        change.setChangeNo("PO-" + poId + "-C01");
        change.setPoId(poId);
        change.setPoNo("PO-" + poId);
        change.setPoVersion(poVersion);
        change.setChangeType("PRICE");
        change.setChangeReason("供应商调价");
        change.setBeforeData("{}");
        change.setAfterData(afterData);
        change.setAuditStatus("1");
        change.setApplyBy("buyer");
        change.setApplyTime(LocalDateTime.of(2026, 12, 3, 10, 0));
        return change;
    }

    private PurchaseOrderChangeDTO changeDto(Long orderId, PurchaseOrder proposed)
    {
        PurchaseOrderChangeDTO dto = new PurchaseOrderChangeDTO();
        dto.setOrderId(orderId);
        dto.setChangeType("PRICE");
        dto.setChangeReason("供应商调价，含税单价 5.00 -> 6.00");
        dto.setOrder(proposed);
        return dto;
    }

    @Test
    void updateOrderStillRejectedForApprovedOrder()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(31L)).thenReturn(order(31L, "2", "0"));

        PurchaseOrder payload = proposedOrder(31L, 100L, new BigDecimal("6.00"));
        payload.setVersion(1);

        ServiceException ex = assertThrows(ServiceException.class, () -> orderService.updateOrder(payload));
        assertTrue(ex.getMessage().contains("仅草稿或已驳回状态的采购订单允许修改"), ex.getMessage());
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
        verify(purchaseOrderItemMapper, never()).insert(any(PurchaseOrderItem.class));
    }

    @Test
    void draftOrderStillEditableViaUpdateOrder()
    {
        PurchaseOrder draft = order(30L, "0", "0");
        draft.setVersion(0);
        draft.setApprovedBy(null);
        draft.setApprovedTime(null);
        draft.setAuditOpinion(null);
        when(purchaseOrderMapper.selectByIdForUpdate(30L)).thenReturn(draft);
        stubPurchasable();
        when(purchaseOrderMapper.updateById(any(PurchaseOrder.class))).thenReturn(1);
        when(purchaseOrderItemMapper.selectList(any())).thenReturn(List.of());

        PurchaseOrder payload = proposedOrder(30L, null, new BigDecimal("5.00"));
        payload.setVersion(0);

        assertEquals(1, orderService.updateOrder(payload));
        ArgumentCaptor<PurchaseOrder> captor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(purchaseOrderMapper).updateById(captor.capture());
        assertEquals("PO-30", captor.getValue().getPoNo());
        assertEquals("0", captor.getValue().getAuditStatus(), "草稿编辑不得改写审批状态");
    }

    @Test
    void submitChangeFreezesSnapshotsWithoutTouchingOrder()
    {
        PurchaseOrder approved = order(10L, "2", "0");
        when(purchaseOrderMapper.selectByIdForUpdate(10L)).thenReturn(approved);
        when(purchaseOrderItemMapper.selectList(any()))
                .thenReturn(List.of(item(100L, 10L, new BigDecimal("10"), new BigDecimal("5.00"))));
        when(changeMapper.selectCount(any())).thenReturn(0L);
        stubPurchasable();

        PurchaseOrder proposed = proposedOrder(10L, 100L, new BigDecimal("6.00"));
        Long changeId = orderService.submitOrderChange(changeDto(10L, proposed), "buyer");

        assertNotNull(changeId, "变更单ID必须返回");
        ArgumentCaptor<PurchaseOrderChange> captor = ArgumentCaptor.forClass(PurchaseOrderChange.class);
        verify(changeMapper).insert(captor.capture());
        PurchaseOrderChange saved = captor.getValue();
        assertEquals("PO-10-C01", saved.getChangeNo());
        assertEquals(10L, saved.getPoId());
        assertEquals("PO-10", saved.getPoNo());
        assertEquals(1, saved.getPoVersion());
        assertEquals("PRICE", saved.getChangeType());
        assertEquals("供应商调价，含税单价 5.00 -> 6.00", saved.getChangeReason());
        assertEquals("1", saved.getAuditStatus(), "提交后变更单处于审批中");
        assertEquals("buyer", saved.getApplyBy());
        assertNotNull(saved.getApplyTime());
        assertNotNull(saved.getBeforeData());
        assertNotNull(saved.getAfterData());

        PurchaseOrder before = objectMapper.readValue(saved.getBeforeData(), PurchaseOrder.class);
        PurchaseOrder after = objectMapper.readValue(saved.getAfterData(), PurchaseOrder.class);
        assertEquals(new BigDecimal("50.00"), before.getTotalAmount());
        assertEquals(1, before.getItems().size());
        assertEquals(new BigDecimal("5.00"), before.getItems().get(0).getUnitPrice());
        assertEquals(new BigDecimal("60.00"), after.getTotalAmount());
        assertEquals(1, after.getItems().size());
        assertEquals(new BigDecimal("6.00"), after.getItems().get(0).getUnitPrice());
        assertEquals("PO-10", after.getPoNo());
        assertEquals("2", after.getAuditStatus(), "变更后快照沿用订单已生效状态");

        // 未审批变更不得改动订单与明细
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
        verify(purchaseOrderMapper, never()).update(any(), any());
        verify(purchaseOrderItemMapper, never()).insert(any(PurchaseOrderItem.class));
        verify(purchaseOrderItemMapper, never()).updateById(any(PurchaseOrderItem.class));
        verify(purchaseOrderItemMapper, never()).deleteById(any());
    }

    @Test
    void draftOrderCannotSubmitChange()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(32L)).thenReturn(order(32L, "0", "0"));
        PurchaseOrderChangeDTO dto = changeDto(32L, proposedOrder(32L, 100L, new BigDecimal("6.00")));
        ServiceException ex = assertThrows(ServiceException.class, () -> orderService.submitOrderChange(dto, "buyer"));
        assertTrue(ex.getMessage().contains("草稿或已驳回"), ex.getMessage());
        verify(changeMapper, never()).insert(any(PurchaseOrderChange.class));
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
    }

    @Test
    void rejectedOrderCannotSubmitChange()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(33L)).thenReturn(order(33L, "3", "0"));
        PurchaseOrderChangeDTO dto = changeDto(33L, proposedOrder(33L, 100L, new BigDecimal("6.00")));
        ServiceException ex = assertThrows(ServiceException.class, () -> orderService.submitOrderChange(dto, "buyer"));
        assertTrue(ex.getMessage().contains("草稿或已驳回"), ex.getMessage());
        verify(changeMapper, never()).insert(any(PurchaseOrderChange.class));
    }

    @Test
    void closedOrderCannotSubmitChange()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(34L)).thenReturn(order(34L, "2", "3"));
        PurchaseOrderChangeDTO dto = changeDto(34L, proposedOrder(34L, 100L, new BigDecimal("6.00")));
        ServiceException ex = assertThrows(ServiceException.class, () -> orderService.submitOrderChange(dto, "buyer"));
        assertTrue(ex.getMessage().contains("已关闭"), ex.getMessage());
        verify(changeMapper, never()).insert(any(PurchaseOrderChange.class));
    }

    @Test
    void approveChangeAppliesOrderAndItemsAndRecordsApproval()
    {
        PurchaseOrder current = order(10L, "2", "0");
        PurchaseOrderItem oldItem = item(100L, 10L, new BigDecimal("10"), new BigDecimal("5.00"));
        oldItem.setReceivedQty(new BigDecimal("2"));
        oldItem.setQualifiedQty(new BigDecimal("2"));
        oldItem.setLineStatus("1");
        PurchaseOrder proposed = proposedOrder(10L, 100L, new BigDecimal("6.00"));
        // 新增一行未收货明细，验证行明细增量协调（既有行更新 + 新行插入）
        PurchaseOrderItem newItem = item(null, 10L, new BigDecimal("5"), new BigDecimal("4.00"));
        newItem.setLineNo(20);
        proposed.getItems().add(newItem);
        PurchaseOrderChange change = pendingChange(20L, 10L, objectMapper.writeValueAsString(proposed), 1);

        when(changeMapper.selectByIdForUpdate(20L)).thenReturn(change);
        when(purchaseOrderMapper.selectByIdForUpdate(10L)).thenReturn(current);
        stubPurchasable();
        when(purchaseOrderMapper.updateById(any(PurchaseOrder.class))).thenReturn(1);
        when(purchaseOrderItemMapper.selectList(any())).thenReturn(List.of(oldItem));
        when(changeMapper.updateById(any(PurchaseOrderChange.class))).thenReturn(1);

        int rows = orderService.approveOrderChange(20L, "同意调价", "boss");

        assertEquals(1, rows);
        verify(purchaseOrderMapper).selectByIdForUpdate(10L);
        ArgumentCaptor<PurchaseOrder> orderCaptor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(purchaseOrderMapper).updateById(orderCaptor.capture());
        PurchaseOrder updatedOrder = orderCaptor.getValue();
        assertEquals("PO-10", updatedOrder.getPoNo(), "单号不可被变更改写");
        assertEquals("2", updatedOrder.getAuditStatus(), "变更不重置审批状态");
        assertEquals("0", updatedOrder.getPoStatus());
        assertEquals("boss", updatedOrder.getApprovedBy(), "原审批快照保持不变");
        assertEquals(1, updatedOrder.getVersion(), "带锁定读到的版本号做乐观锁更新");
        // 10*6.00 + 5*4.00 = 80.00
        assertEquals(new BigDecimal("80.00"), updatedOrder.getTotalAmount());

        ArgumentCaptor<PurchaseOrderItem> updateItem = ArgumentCaptor.forClass(PurchaseOrderItem.class);
        verify(purchaseOrderItemMapper).updateById(updateItem.capture());
        assertEquals(100L, updateItem.getValue().getId());
        assertEquals(new BigDecimal("6.00"), updateItem.getValue().getUnitPrice());
        assertEquals(new BigDecimal("2"), updateItem.getValue().getReceivedQty(), "已收货数量以库内为准");
        assertEquals("1", updateItem.getValue().getLineStatus(), "行状态以库内为准");

        ArgumentCaptor<PurchaseOrderItem> insertItem = ArgumentCaptor.forClass(PurchaseOrderItem.class);
        verify(purchaseOrderItemMapper).insert(insertItem.capture());
        assertEquals(500L, insertItem.getValue().getMaterialId());
        assertEquals(new BigDecimal("4.00"), insertItem.getValue().getUnitPrice());

        ArgumentCaptor<PurchaseOrderChange> changeCaptor = ArgumentCaptor.forClass(PurchaseOrderChange.class);
        verify(changeMapper).updateById(changeCaptor.capture());
        PurchaseOrderChange saved = changeCaptor.getValue();
        assertEquals(20L, saved.getId());
        assertEquals("2", saved.getAuditStatus());
        assertEquals("boss", saved.getApproveBy());
        assertEquals("同意调价", saved.getApproveOpinion());
        assertNotNull(saved.getApproveTime());
    }

    @Test
    void approveChangeIsIdempotentWhenAlreadyApproved()
    {
        PurchaseOrderChange change = pendingChange(21L, 10L, "{}", 1);
        change.setAuditStatus("2");
        when(changeMapper.selectByIdForUpdate(21L)).thenReturn(change);

        assertEquals(1, orderService.approveOrderChange(21L, "重复审批", "boss"));
        verify(purchaseOrderMapper, never()).selectByIdForUpdate(any());
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
        verify(changeMapper, never()).updateById(any(PurchaseOrderChange.class));
    }

    @Test
    void approveChangeRejectedWhenChangeAlreadyRejected()
    {
        PurchaseOrderChange change = pendingChange(22L, 10L, "{}", 1);
        change.setAuditStatus("3");
        when(changeMapper.selectByIdForUpdate(22L)).thenReturn(change);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> orderService.approveOrderChange(22L, "通过", "boss"));
        assertTrue(ex.getMessage().contains("仅审批中的采购订单变更单允许审批通过"), ex.getMessage());
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
        verify(changeMapper, never()).updateById(any(PurchaseOrderChange.class));
    }

    @Test
    void approveChangeBlockedWhenOrderVersionAdvanced()
    {
        PurchaseOrderChange change = pendingChange(23L, 10L, "{}", 0);
        when(changeMapper.selectByIdForUpdate(23L)).thenReturn(change);
        when(purchaseOrderMapper.selectByIdForUpdate(10L)).thenReturn(order(10L, "2", "0"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> orderService.approveOrderChange(23L, "通过", "boss"));
        assertTrue(ex.getMessage().contains("采购订单已发生变化"), ex.getMessage());
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
        verify(changeMapper, never()).updateById(any(PurchaseOrderChange.class));
    }

    @Test
    void approveChangeBlockedWhenOrderClosed()
    {
        PurchaseOrderChange change = pendingChange(24L, 10L, "{}", 1);
        when(changeMapper.selectByIdForUpdate(24L)).thenReturn(change);
        when(purchaseOrderMapper.selectByIdForUpdate(10L)).thenReturn(order(10L, "2", "3"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> orderService.approveOrderChange(24L, "通过", "boss"));
        assertTrue(ex.getMessage().contains("已关闭"), ex.getMessage());
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
    }

    @Test
    void rejectChangeRecordsOpinionAndDoesNotTouchOrder()
    {
        PurchaseOrderChange change = pendingChange(25L, 10L, "{}", 1);
        when(changeMapper.selectByIdForUpdate(25L)).thenReturn(change);
        when(changeMapper.updateById(any(PurchaseOrderChange.class))).thenReturn(1);

        assertEquals(1, orderService.rejectOrderChange(25L, "价格不符合协议价", "boss"));

        ArgumentCaptor<PurchaseOrderChange> captor = ArgumentCaptor.forClass(PurchaseOrderChange.class);
        verify(changeMapper).updateById(captor.capture());
        PurchaseOrderChange saved = captor.getValue();
        assertEquals(25L, saved.getId());
        assertEquals("3", saved.getAuditStatus());
        assertEquals("boss", saved.getApproveBy());
        assertEquals("价格不符合协议价", saved.getApproveOpinion());
        assertNotNull(saved.getApproveTime());
        // 驳回绝不触碰订单与明细
        verify(purchaseOrderMapper, never()).selectByIdForUpdate(any());
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
        verify(purchaseOrderItemMapper, never()).updateById(any(PurchaseOrderItem.class));
        verify(purchaseOrderItemMapper, never()).insert(any(PurchaseOrderItem.class));
        verify(purchaseOrderItemMapper, never()).deleteById(any());
    }

    @Test
    void rejectChangeRequiresOpinion()
    {
        PurchaseOrderChange change = pendingChange(26L, 10L, "{}", 1);
        when(changeMapper.selectByIdForUpdate(26L)).thenReturn(change);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> orderService.rejectOrderChange(26L, " ", "boss"));
        assertTrue(ex.getMessage().contains("必须填写审批意见"), ex.getMessage());
        verify(changeMapper, never()).updateById(any(PurchaseOrderChange.class));
    }

    @Test
    void rejectChangeBlockedAfterApproved()
    {
        PurchaseOrderChange change = pendingChange(27L, 10L, "{}", 1);
        change.setAuditStatus("2");
        when(changeMapper.selectByIdForUpdate(27L)).thenReturn(change);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> orderService.rejectOrderChange(27L, "想驳回", "boss"));
        assertTrue(ex.getMessage().contains("仅审批中的采购订单变更单允许驳回"), ex.getMessage());
        verify(changeMapper, never()).updateById(any(PurchaseOrderChange.class));
    }

    @Test
    void selectOrderChangesReturnsHistoryAndMissingDetailThrows()
    {
        PurchaseOrderChange change = pendingChange(28L, 10L, "{}", 1);
        when(changeMapper.selectList(any())).thenReturn(List.of(change));
        assertEquals(1, orderService.selectOrderChanges(10L).size());

        when(changeMapper.selectById(999L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> orderService.selectOrderChangeById(999L));
        assertTrue(ex.getMessage().contains("变更单不存在"), ex.getMessage());
    }
}
