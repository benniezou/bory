package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderItem;
import com.bory.purchase.mapper.PurchaseApprovalRecordMapper;
import com.bory.purchase.mapper.PurchaseOrderItemMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.scm.supplier.control.ScmSupplierControlDecision;
import com.bory.scm.supplier.control.ScmSupplierControlResult;
import com.bory.scm.supplier.control.service.IScmSupplierControlGuard;
import com.bory.scm.supplier.control.support.ScmSupplierControlModeSupport;
import com.bory.system.service.IConfigService;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.service.ISupplierService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 采购订单审批的供应商复核（BORY-12-0085）：草稿期间供应商可能被停用，
 * 审批生效前必须重新校验供应商存在且启用，阻断停用供应商继续进入执行。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseOrderApproveSupplierGuardTest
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
    private ISupplierService supplierService;

    @Mock
    private IScmSupplierControlGuard supplierControlGuard;

    @Mock
    private PurchaseApprovalRecordMapper approvalRecordMapper;

    @InjectMocks
    private PurchaseOrderServiceImpl orderService;

    private IConfigService configService;

    @BeforeEach
    void injectControlModeSupport() throws Exception
    {
        // 真实 support + 空配置 mock：缺省 OBSERVE，既有四个旧闸门用例行为不变
        configService = mock(IConfigService.class);
        java.lang.reflect.Field f = PurchaseOrderServiceImpl.class.getDeclaredField("controlModeSupport");
        f.setAccessible(true);
        f.set(orderService, new ScmSupplierControlModeSupport(configService));
    }

    private PurchaseOrder draft(Long supplierId)
    {
        PurchaseOrder order = new PurchaseOrder();
        order.setId(9L);
        order.setSupplierId(supplierId);
        order.setAuditStatus("0");
        order.setPoStatus("0");
        return order;
    }

    private void approveRejected(PurchaseOrder order, String expectedMessage)
    {
        when(purchaseOrderMapper.selectByIdForUpdate(9L)).thenReturn(order);
        when(purchaseOrderItemMapper.selectList(any())).thenReturn(List.of(new PurchaseOrderItem()));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> orderService.approveOrder(9L, null, "tester"));
        assertTrue(ex.getMessage().contains(expectedMessage), ex.getMessage());
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
    }

    @Test
    void approveRejectedWhenSupplierDeleted()
    {
        when(supplierService.selectSupplierById(3L)).thenReturn(null);
        approveRejected(draft(3L), "供应商不存在或已删除");
    }

    @Test
    void approveRejectedWhenSupplierDisabled()
    {
        Supplier supplier = new Supplier();
        supplier.setId(3L);
        supplier.setSupplierName("停用供应商");
        supplier.setStatus("1");
        when(supplierService.selectSupplierById(3L)).thenReturn(supplier);
        approveRejected(draft(3L), "已停用");
    }

    @Test
    void approveRejectedWhenSupplierMissing()
    {
        approveRejected(draft(null), "供应商不能为空");
    }

    @Test
    void approvePassesWhenSupplierEnabled()
    {
        PurchaseOrder order = draft(3L);
        when(purchaseOrderMapper.selectByIdForUpdate(9L)).thenReturn(order);
        when(purchaseOrderItemMapper.selectList(any())).thenReturn(List.of(new PurchaseOrderItem()));
        Supplier supplier = new Supplier();
        supplier.setId(3L);
        supplier.setStatus("0");
        when(supplierService.selectSupplierById(3L)).thenReturn(supplier);
        when(purchaseOrderMapper.updateById(any(PurchaseOrder.class))).thenReturn(1);

        assertEquals(1, orderService.approveOrder(9L, null, "tester"));
        verify(supplierService).selectSupplierById(3L);
    }

    @Test
    void approveRejectedWhenScmBlockedInEnforceMode()
    {
        when(configService.selectConfigByKey(ScmSupplierControlModeSupport.CONFIG_KEY)).thenReturn("ENFORCE");
        when(supplierControlGuard.decide(anyLong(), any()))
                .thenReturn(ScmSupplierControlResult.of(ScmSupplierControlDecision.BLOCKED, "暂停合作"));
        Supplier supplier = new Supplier();
        supplier.setId(3L);
        supplier.setSupplierName("正常供应商");
        supplier.setStatus("0");
        when(supplierService.selectSupplierById(3L)).thenReturn(supplier);
        approveRejected(draft(3L), "SCM 管控拦截");
    }
}
