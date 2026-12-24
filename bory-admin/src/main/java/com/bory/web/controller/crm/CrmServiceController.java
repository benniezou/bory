package com.bory.web.controller.crm;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.crm.service.dto.CrmServiceDtos;
import com.bory.crm.service.service.ICrmServiceTicketService;
import jakarta.validation.Valid;

/**
 * CRM-07 客户服务管理（服务单 / 受理 / 分派 / 处理 / 解决 / 关闭 / 重新打开 / 客户反馈）。
 */
@RestController
@RequestMapping("/crm/service")
public class CrmServiceController extends BaseController
{
    private final ICrmServiceTicketService serviceTicketService;

    public CrmServiceController(ICrmServiceTicketService serviceTicketService)
    {
        this.serviceTicketService = serviceTicketService;
    }

    @PreAuthorize("@ss.hasPermi('crm:service:list')")
    @GetMapping("/ticket/list")
    public TableDataInfo list(CrmServiceDtos.Query query)
    {
        return getDataTable(serviceTicketService.pageTickets(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('crm:service:list')")
    @GetMapping("/ticket/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(serviceTicketService.getTicket(id));
    }

    @PreAuthorize("@ss.hasPermi('crm:service:process')")
    @RepeatSubmit
    @Log(title = "客户服务单", businessType = BusinessType.INSERT)
    @PostMapping("/ticket")
    public AjaxResult add(@Valid @RequestBody CrmServiceDtos.SaveRequest request)
    {
        return success(serviceTicketService.createTicket(request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:service:process')")
    @RepeatSubmit
    @Log(title = "客户服务单", businessType = BusinessType.UPDATE)
    @PutMapping("/ticket/{id}")
    public AjaxResult edit(@PathVariable Long id, @Valid @RequestBody CrmServiceDtos.SaveRequest request)
    {
        return success(serviceTicketService.updateTicket(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:service:process')")
    @RepeatSubmit
    @Log(title = "客户服务单-受理", businessType = BusinessType.UPDATE)
    @PostMapping("/ticket/{id}/accept")
    public AjaxResult accept(@PathVariable Long id,
            @RequestBody(required = false) @Valid CrmServiceDtos.AcceptRequest request)
    {
        return success(serviceTicketService.acceptTicket(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:service:assign')")
    @RepeatSubmit
    @Log(title = "客户服务单-分派", businessType = BusinessType.UPDATE)
    @PostMapping("/ticket/{id}/assign")
    public AjaxResult assign(@PathVariable Long id, @Valid @RequestBody CrmServiceDtos.AssignRequest request)
    {
        return success(serviceTicketService.assignTicket(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:service:process')")
    @RepeatSubmit
    @Log(title = "客户服务单-处理记录", businessType = BusinessType.INSERT)
    @PostMapping("/ticket/{id}/process")
    public AjaxResult process(@PathVariable Long id, @Valid @RequestBody CrmServiceDtos.ProcessRequest request)
    {
        return success(serviceTicketService.addProcess(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:service:process')")
    @RepeatSubmit
    @Log(title = "客户服务单-解决", businessType = BusinessType.UPDATE)
    @PostMapping("/ticket/{id}/resolve")
    public AjaxResult resolve(@PathVariable Long id, @Valid @RequestBody CrmServiceDtos.ResolveRequest request)
    {
        return success(serviceTicketService.resolveTicket(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:service:process')")
    @RepeatSubmit
    @Log(title = "客户服务单-关闭", businessType = BusinessType.UPDATE)
    @PostMapping("/ticket/{id}/close")
    public AjaxResult close(@PathVariable Long id, @Valid @RequestBody CrmServiceDtos.CloseRequest request)
    {
        return success(serviceTicketService.closeTicket(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:service:process')")
    @RepeatSubmit
    @Log(title = "客户服务单-重新打开", businessType = BusinessType.UPDATE)
    @PostMapping("/ticket/{id}/reopen")
    public AjaxResult reopen(@PathVariable Long id, @Valid @RequestBody CrmServiceDtos.ReopenRequest request)
    {
        return success(serviceTicketService.reopenTicket(id, request, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('crm:service:process')")
    @RepeatSubmit
    @Log(title = "客户服务单-客户反馈", businessType = BusinessType.INSERT)
    @PostMapping("/ticket/{id}/feedback")
    public AjaxResult feedback(@PathVariable Long id, @Valid @RequestBody CrmServiceDtos.FeedbackRequest request)
    {
        return success(serviceTicketService.addFeedback(id, request, getUserId()));
    }
}
