package com.bory.web.controller.gad.affair;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.affair.mail.constants.MailPermissions;
import com.bory.gad.affair.mail.dto.MailActionRequest;
import com.bory.gad.affair.mail.dto.MailHandoverRequest;
import com.bory.gad.affair.mail.dto.MailQuery;
import com.bory.gad.affair.mail.dto.MailUpsertRequest;
import com.bory.gad.affair.mail.service.IMailService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 邮件快递收发登记接口（GAD-09 批次2B）。
 *
 * <p>邮件登记：REGISTERED → RECEIVED → NOTIFIED → PICKED_UP → DELIVERED；
 * REGISTERED/RECEIVED/NOTIFIED/PICKED_UP → RETURNED；REGISTERED/RECEIVED/NOTIFIED → CANCELLED。
 * 交接记录：RECEIVE/DELIVER/RETURN 会联动邮件状态，TRANSFER 仅登记交接。
 */
@RestController
@RequestMapping("/gad/affair/mail")
public class AffairMailController extends BaseController {

    private final IMailService mailService;

    public AffairMailController(IMailService mailService) {
        this.mailService = mailService;
    }

    @PreAuthorize("@ss.hasPermi('" + MailPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(MailQuery query) {
        return getDataTable(mailService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + MailPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id, @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(mailService.detail(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + MailPermissions.ADD + "')")
    @Log(title = "邮件快递登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody MailUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        return AjaxResult.success(mailService.create(request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MailPermissions.EDIT + "')")
    @Log(title = "邮件快递修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody MailUpsertRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        request.setId(id);
        mailService.update(request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MailPermissions.ACTION + "')")
    @Log(title = "邮件快递登记接收", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/receive")
    public AjaxResult receive(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        mailService.receive(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MailPermissions.ACTION + "')")
    @Log(title = "邮件快递通知取件", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/notify")
    public AjaxResult markNotified(@PathVariable("id") Long id,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestHeader(value = "Idempotency-Key", required = false)
                                   String idempotencyKey) {
        mailService.markNotified(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MailPermissions.ACTION + "')")
    @Log(title = "邮件快递登记领取", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/pickup")
    public AjaxResult pickup(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        mailService.pickup(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MailPermissions.ACTION + "')")
    @Log(title = "邮件快递登记交付", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/deliver")
    public AjaxResult deliver(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestHeader(value = "Idempotency-Key", required = false)
                              String idempotencyKey) {
        mailService.deliver(companyId, id, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MailPermissions.ACTION + "')")
    @Log(title = "邮件快递退回", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/return")
    public AjaxResult returnMail(@PathVariable("id") Long id,
                                 @RequestParam("companyId") Long companyId,
                                 @RequestBody(required = false) MailActionRequest request,
                                 @RequestHeader(value = "Idempotency-Key", required = false)
                                 String idempotencyKey) {
        mailService.returnMail(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MailPermissions.ACTION + "')")
    @Log(title = "邮件快递取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId,
                             @RequestBody(required = false) MailActionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false)
                             String idempotencyKey) {
        mailService.cancel(companyId, id, request, idempotencyKey);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + MailPermissions.HANDOVER + "')")
    @Log(title = "邮件快递交接登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/{id}/handovers")
    public AjaxResult addHandover(@PathVariable("id") Long id,
                                  @RequestParam("companyId") Long companyId,
                                  @RequestBody MailHandoverRequest request,
                                  @RequestHeader(value = "Idempotency-Key", required = false)
                                  String idempotencyKey) {
        return AjaxResult.success(mailService.addHandover(companyId, id, request, idempotencyKey));
    }

    @PreAuthorize("@ss.hasPermi('" + MailPermissions.QUERY + "')")
    @GetMapping("/{id}/handovers")
    public AjaxResult handovers(@PathVariable("id") Long id,
                                @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(mailService.handovers(companyId, id));
    }
}
