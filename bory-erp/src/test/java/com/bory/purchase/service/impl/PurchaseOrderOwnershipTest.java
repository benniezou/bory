package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/**
 * SM-5.12-015：采购订单记录级归属校验。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PurchaseOrderOwnershipTest
{
    @Mock
    private PurchaseOrderMapper purchaseOrderMapper;

    @InjectMocks
    private PurchaseOrderServiceImpl purchaseOrderService;

    private MockedStatic<SecurityUtils> security;

    @BeforeEach
    void setUp()
    {
        security = org.mockito.Mockito.mockStatic(SecurityUtils.class);
    }

    @AfterEach
    void tearDown()
    {
        security.close();
    }

    @Test
    void nonOwnerCannotUpdateOthersOrder()
    {
        loginAs(9L, "svc_common");
        PurchaseOrder existing = order(100L, 2L, "admin");
        when(purchaseOrderMapper.selectByIdForUpdate(100L)).thenReturn(existing);

        PurchaseOrder request = new PurchaseOrder();
        request.setId(100L);
        request.setVersion(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> purchaseOrderService.updateOrder(request));
        assertEquals(HttpStatus.FORBIDDEN, ex.getCode());
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
    }

    @Test
    void nonOwnerCannotDeleteOthersOrder()
    {
        loginAs(9L, "svc_common");
        PurchaseOrder existing = order(100L, 2L, "admin");
        when(purchaseOrderMapper.selectByIdForUpdate(100L)).thenReturn(existing);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> purchaseOrderService.deleteOrderByIds(new Long[] {100L}));
        assertEquals(HttpStatus.FORBIDDEN, ex.getCode());
        verify(purchaseOrderMapper, never()).deleteById(any(java.io.Serializable.class));
    }

    @Test
    void buyerOrCreatorOrAdminPassesOwnership()
    {
        loginAs(9L, "svc_common");

        assertDoesNotThrow(() -> invokeOwnership(order(1L, 9L, "someone")));
        assertDoesNotThrow(() -> invokeOwnership(order(2L, 2L, "svc_common")));

        security.when(() -> SecurityUtils.isAdmin(9L)).thenReturn(true);
        assertDoesNotThrow(() -> invokeOwnership(order(3L, 2L, "admin")));
    }

    private void loginAs(Long userId, String username)
    {
        security.when(SecurityUtils::getUserId).thenReturn(userId);
        security.when(SecurityUtils::getUsername).thenReturn(username);
        security.when(() -> SecurityUtils.isAdmin(userId)).thenReturn(false);
    }

    private PurchaseOrder order(Long id, Long buyerUserId, String createBy)
    {
        PurchaseOrder order = new PurchaseOrder();
        order.setId(id);
        order.setBuyerUserId(buyerUserId);
        order.setCreateBy(createBy);
        return order;
    }

    private void invokeOwnership(PurchaseOrder order) throws Exception
    {
        Method method = PurchaseOrderServiceImpl.class.getDeclaredMethod(
                "requireOrderOwnership", PurchaseOrder.class);
        method.setAccessible(true);
        try
        {
            method.invoke(purchaseOrderService, order);
        }
        catch (InvocationTargetException e)
        {
            if (e.getCause() instanceof Exception cause)
            {
                throw cause;
            }
            throw e;
        }
    }
}
