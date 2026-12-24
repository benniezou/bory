package com.bory.scm.supplier.order.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.order.domain.ScmSupplierOrder;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.ConfirmationCreateRequest;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.ConfirmationReviewRequest;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.OrderQuery;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.OrderSyncRequest;
import com.bory.scm.supplier.order.vo.ScmSupplierOrderVOs.ConfirmationVO;
import com.bory.scm.supplier.order.vo.ScmSupplierOrderVOs.OrderDetailVO;
import com.bory.scm.supplier.order.vo.ScmSupplierOrderVOs.OrderVO;

public interface IScmSupplierOrderService
{
    IPage<OrderVO> pageOrders(Page<ScmSupplierOrder> page, OrderQuery query);

    OrderDetailVO orderDetail(Long orderId);

    OrderDetailVO syncOrder(OrderSyncRequest request, Long operatorId);

    ConfirmationVO createConfirmation(Long orderId, ConfirmationCreateRequest request);

    ConfirmationVO reviewConfirmation(Long confirmationId, ConfirmationReviewRequest request,
            Long reviewerId);
}
