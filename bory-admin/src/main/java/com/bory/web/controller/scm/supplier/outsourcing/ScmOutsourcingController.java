package com.bory.web.controller.scm.supplier.outsourcing;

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
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos;
import com.bory.scm.supplier.outsourcing.service.IScmOutsourcingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/scm/supplier/outsourcing")
public class ScmOutsourcingController extends BaseController
{
    private final IScmOutsourcingService outsourcingService;

    public ScmOutsourcingController(IScmOutsourcingService outsourcingService)
    {
        this.outsourcingService = outsourcingService;
    }

    @PreAuthorize("@ss.hasPermi('supplier:outsourcing:list')")
    @GetMapping("/list")
    public TableDataInfo list(ScmOutsourcingDtos.OrderQuery query)
    {
        return getDataTable(outsourcingService.pageOrders(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('supplier:outsourcing:query')")
    @GetMapping("/{orderId}")
    public AjaxResult get(@PathVariable Long orderId)
    {
        return success(outsourcingService.orderDetail(orderId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:outsourcing:sync')")
    @RepeatSubmit(interval = 5000, message = "委外订单正在同步，请勿重复提交")
    @Log(title = "SCM委外协同订单", businessType = BusinessType.INSERT)
    @PostMapping("/sync")
    public AjaxResult sync(@Valid @RequestBody ScmOutsourcingDtos.OrderSyncRequest request)
    {
        return success(outsourcingService.syncOrder(request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:outsourcing:progress')")
    @RepeatSubmit(interval = 5000, message = "委外进度正在提交，请勿重复提交")
    @Log(title = "SCM委外进度反馈", businessType = BusinessType.INSERT)
    @PostMapping("/{orderId}/progress")
    public AjaxResult addProgress(@PathVariable Long orderId,
            @Valid @RequestBody ScmOutsourcingDtos.ProgressCreateRequest request)
    {
        return success(outsourcingService.submitProgress(orderId, request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:outsourcing:progress:review')")
    @RepeatSubmit(interval = 5000, message = "委外进度正在审核，请勿重复提交")
    @Log(title = "SCM委外进度反馈", businessType = BusinessType.UPDATE)
    @PostMapping("/progress/{progressId}/review")
    public AjaxResult reviewProgress(@PathVariable Long progressId,
            @Valid @RequestBody ScmOutsourcingDtos.ProgressReviewRequest request)
    {
        return success(outsourcingService.reviewProgress(progressId, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('supplier:outsourcing:material')")
    @RepeatSubmit(interval = 5000, message = "委外物料反馈正在提交，请勿重复提交")
    @Log(title = "SCM委外物料交接反馈", businessType = BusinessType.INSERT)
    @PostMapping("/{orderId}/material-feedback")
    public AjaxResult addMaterialFeedback(@PathVariable Long orderId,
            @Valid @RequestBody ScmOutsourcingDtos.MaterialFeedbackRequest request)
    {
        if (request.outsourcingOrderId() != null && !orderId.equals(request.outsourcingOrderId()))
        {
            return error("请求路径订单与物料反馈订单不一致");
        }
        ScmOutsourcingDtos.MaterialFeedbackRequest aligned = new ScmOutsourcingDtos.MaterialFeedbackRequest(
                orderId, request.supplierId(), request.materialId(),
                request.materialCodeSnapshot(), request.feedbackType(), request.sourceSystem(),
                request.sourceEventId(), request.sourceDocumentId(),
                request.wmsTransactionId(), request.batchNo(), request.feedbackQuantity(),
                request.unitCode(), request.occurredAt(), request.submittedByType(),
                request.submittedById());
        return success(outsourcingService.recordMaterialFeedback(aligned));
    }

    @PreAuthorize("@ss.hasPermi('supplier:outsourcing:query')")
    @GetMapping("/{orderId}/material-feedback")
    public AjaxResult listMaterialFeedbacks(@PathVariable Long orderId)
    {
        return success(outsourcingService.listMaterialFeedbacks(orderId));
    }

    @PreAuthorize("@ss.hasPermi('supplier:outsourcing:task')")
    @RepeatSubmit(interval = 5000, message = "MES任务关联正在提交，请勿重复提交")
    @Log(title = "SCM委外与MES任务关系", businessType = BusinessType.INSERT)
    @PostMapping("/{orderId}/task-rel")
    public AjaxResult addTaskRelation(@PathVariable Long orderId,
            @Valid @RequestBody ScmOutsourcingDtos.TaskRelationRequest request)
    {
        return success(outsourcingService.relateMesTask(orderId, request));
    }

    @PreAuthorize("@ss.hasPermi('supplier:outsourcing:query')")
    @GetMapping("/{orderId}/task-rel")
    public AjaxResult listTaskRelations(@PathVariable Long orderId)
    {
        return success(outsourcingService.listTaskRelations(orderId));
    }
}
