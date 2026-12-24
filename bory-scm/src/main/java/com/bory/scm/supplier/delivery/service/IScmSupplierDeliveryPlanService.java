package com.bory.scm.supplier.delivery.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryPlan;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.PlanCreateRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.PlanQuery;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.PlanVersionRequest;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.DeliveryPlanDetailVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.DeliveryPlanVO;

public interface IScmSupplierDeliveryPlanService
{
    IPage<DeliveryPlanVO> pagePlans(Page<ScmSupplierDeliveryPlan> page, PlanQuery query);

    DeliveryPlanDetailVO planDetail(Long planId);

    DeliveryPlanVO createPlan(PlanCreateRequest request);

    DeliveryPlanVO publishPlanVersion(Long planId, PlanVersionRequest request);
}
