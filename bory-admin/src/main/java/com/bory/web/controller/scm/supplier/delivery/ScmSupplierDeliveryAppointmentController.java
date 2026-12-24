package com.bory.web.controller.scm.supplier.delivery;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.scm.supplier.delivery.dto.ScmSupplierDeliveryDtos;
import com.bory.scm.supplier.delivery.service.IScmSupplierDeliveryAppointmentService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/scm/supplier/delivery-appointment")
public class ScmSupplierDeliveryAppointmentController extends BaseController
{
    private final IScmSupplierDeliveryAppointmentService appointmentService;

    public ScmSupplierDeliveryAppointmentController(
            IScmSupplierDeliveryAppointmentService appointmentService)
    {
        this.appointmentService = appointmentService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:list')")
    @GetMapping("/list")
    public TableDataInfo list(ScmSupplierDeliveryDtos.AppointmentQuery query)
    {
        return getDataTable(appointmentService.pageAppointments(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:query')")
    @GetMapping("/{appointmentId}")
    public AjaxResult get(@PathVariable Long appointmentId)
    {
        return success(appointmentService.appointmentDetail(appointmentId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:resource:create')")
    @RepeatSubmit(interval = 5000, message = "收货资源正在创建，请勿重复提交")
    @Log(title = "SCM收货资源", businessType = BusinessType.INSERT)
    @PostMapping("/resource")
    public AjaxResult addResource(
            @Valid @RequestBody ScmSupplierDeliveryDtos.ResourceCreateRequest request)
    {
        return success(appointmentService.createResource(request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:resource:create')")
    @RepeatSubmit(interval = 5000, message = "收货资源容量正在创建，请勿重复提交")
    @Log(title = "SCM收货资源容量", businessType = BusinessType.INSERT)
    @PostMapping("/capacity")
    public AjaxResult addCapacity(
            @Valid @RequestBody ScmSupplierDeliveryDtos.CapacityCreateRequest request)
    {
        return success(appointmentService.createCapacityRule(request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:appointment:create')")
    @RepeatSubmit(interval = 5000, message = "送货预约正在提交，请勿重复提交")
    @Log(title = "SCM供货预约", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(
            @Valid @RequestBody ScmSupplierDeliveryDtos.AppointmentCreateRequest request)
    {
        return success(appointmentService.createAppointment(request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:appointment:create')")
    @RepeatSubmit(interval = 5000, message = "预约正在提交，请勿重复提交")
    @Log(title = "SCM供货预约", businessType = BusinessType.UPDATE)
    @PostMapping("/{appointmentId}/submit")
    public AjaxResult submit(@PathVariable Long appointmentId)
    {
        return success(appointmentService.submitAppointment(appointmentId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:appointment:review')")
    @RepeatSubmit(interval = 5000, message = "预约正在确认，请勿重复提交")
    @Log(title = "SCM供货预约", businessType = BusinessType.UPDATE)
    @PostMapping("/{appointmentId}/confirm")
    public AjaxResult confirm(@PathVariable Long appointmentId)
    {
        return success(appointmentService.confirmAppointment(appointmentId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:appointment:review')")
    @RepeatSubmit(interval = 5000, message = "预约正在驳回，请勿重复提交")
    @Log(title = "SCM供货预约", businessType = BusinessType.UPDATE)
    @PostMapping("/{appointmentId}/reject")
    public AjaxResult reject(@PathVariable Long appointmentId,
            @RequestBody(required = false) java.util.Map<String, String> body)
    {
        String reason = body == null ? null : body.get("reason");
        return success(appointmentService.rejectAppointment(appointmentId, getUserId(), reason));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:appointment:create')")
    @RepeatSubmit(interval = 5000, message = "预约正在取消，请勿重复提交")
    @Log(title = "SCM供货预约", businessType = BusinessType.UPDATE)
    @PostMapping("/{appointmentId}/cancel")
    public AjaxResult cancel(@PathVariable Long appointmentId)
    {
        return success(appointmentService.cancelAppointment(appointmentId, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:delivery:appointment:create')")
    @RepeatSubmit(interval = 5000, message = "ASN与预约正在关联，请勿重复提交")
    @Log(title = "SCM ASN预约关联", businessType = BusinessType.INSERT)
    @PostMapping("/{appointmentId}/asn/{asnId}")
    public AjaxResult relateAsn(@PathVariable Long appointmentId, @PathVariable Long asnId,
            @RequestBody(required = false) java.util.Map<String, String> body)
    {
        String relationType = body == null ? null : body.get("relationType");
        appointmentService.relateAsnToAppointment(asnId, appointmentId, relationType);
        return success();
    }
}
