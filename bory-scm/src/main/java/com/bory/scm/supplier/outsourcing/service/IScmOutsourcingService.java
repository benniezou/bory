package com.bory.scm.supplier.outsourcing.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingOrder;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.MaterialFeedbackRequest;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.OrderQuery;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.OrderSyncRequest;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.ProgressCreateRequest;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.ProgressReviewRequest;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.TaskRelationRequest;
import com.bory.scm.supplier.outsourcing.vo.ScmOutsourcingVOs.MaterialFeedbackVO;
import com.bory.scm.supplier.outsourcing.vo.ScmOutsourcingVOs.OrderDetailVO;
import com.bory.scm.supplier.outsourcing.vo.ScmOutsourcingVOs.OrderVO;
import com.bory.scm.supplier.outsourcing.vo.ScmOutsourcingVOs.ProgressVO;
import com.bory.scm.supplier.outsourcing.vo.ScmOutsourcingVOs.TaskRelationVO;

public interface IScmOutsourcingService
{
    IPage<OrderVO> pageOrders(Page<ScmOutsourcingOrder> page, OrderQuery query);

    OrderDetailVO orderDetail(Long orderId);

    OrderVO syncOrder(OrderSyncRequest request);

    ProgressVO submitProgress(Long orderId, ProgressCreateRequest request);

    ProgressVO reviewProgress(Long progressId, ProgressReviewRequest request, Long reviewerId);

    MaterialFeedbackVO recordMaterialFeedback(MaterialFeedbackRequest request);

    List<MaterialFeedbackVO> listMaterialFeedbacks(Long orderId);

    TaskRelationVO relateMesTask(Long orderId, TaskRelationRequest request);

    List<TaskRelationVO> listTaskRelations(Long orderId);
}
