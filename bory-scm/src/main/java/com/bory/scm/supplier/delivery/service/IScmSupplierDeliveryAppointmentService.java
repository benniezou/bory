package com.bory.scm.supplier.delivery.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.delivery.domain.ScmSupplierDeliveryAppointment;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AppointmentCreateRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.AppointmentQuery;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.CapacityCreateRequest;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos.ResourceCreateRequest;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.AppointmentDetailVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.AppointmentVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.CapacityRuleVO;
import com.bory.scm.supplier.delivery.vo.ScmSupplierDeliveryVOs.DeliveryResourceVO;

public interface IScmSupplierDeliveryAppointmentService
{
    IPage<AppointmentVO> pageAppointments(Page<ScmSupplierDeliveryAppointment> page,
            AppointmentQuery query);

    AppointmentDetailVO appointmentDetail(Long appointmentId);

    DeliveryResourceVO createResource(ResourceCreateRequest request);

    CapacityRuleVO createCapacityRule(CapacityCreateRequest request);

    AppointmentVO createAppointment(AppointmentCreateRequest request);

    AppointmentVO submitAppointment(Long appointmentId);

    AppointmentVO confirmAppointment(Long appointmentId, Long reviewerId);

    AppointmentVO rejectAppointment(Long appointmentId, Long reviewerId, String reason);

    AppointmentVO cancelAppointment(Long appointmentId, Long operatorId);

    void relateAsnToAppointment(Long asnId, Long appointmentId, String relationType);
}
