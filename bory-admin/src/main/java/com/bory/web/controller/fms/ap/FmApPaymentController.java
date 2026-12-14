package com.bory.web.controller.fms.ap;

import java.time.LocalDate;
import java.util.Map;
import jakarta.validation.Valid;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.fms.domain.FmApPayment;
import com.bory.fms.domain.dto.ApPaymentSaveRequest;
import com.bory.fms.service.IFmApPaymentService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 应付付款单 */
@RestController
@RequestMapping("/fms/ap/payment")
public class FmApPaymentController extends BaseController
{
    private final IFmApPaymentService paymentService;

    public FmApPaymentController(IFmApPaymentService paymentService)
    {
        this.paymentService = paymentService;
    }

    @PreAuthorize("@ss.hasPermi('fms:apPayment:list')")
    @GetMapping("/list")
    public TableDataInfo list(FmApPayment query,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate beginDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate)
    {
        return getDataTable(paymentService.selectPage(startPage(), query, beginDate, endDate));
    }

    @PreAuthorize("@ss.hasPermi('fms:apPayment:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(paymentService.selectDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('fms:apPayment:add')")
    @Log(title = "应付付款单", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "付款单正在保存，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ApPaymentSaveRequest request)
    {
        return success(paymentService.save(request));
    }

    @PreAuthorize("@ss.hasPermi('fms:apPayment:edit')")
    @Log(title = "应付付款单", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "付款单正在保存，请勿重复提交")
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody ApPaymentSaveRequest request)
    {
        return success(paymentService.save(request));
    }

    @PreAuthorize("@ss.hasPermi('fms:apPayment:remove')")
    @Log(title = "应付付款单", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        paymentService.delete(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:apPayment:review')")
    @Log(title = "应付付款单审核", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "付款单审核正在处理，请勿重复提交")
    @PutMapping("/{id}/review")
    public AjaxResult review(@PathVariable Long id)
    {
        paymentService.review(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:apPayment:post')")
    @Log(title = "应付付款单过账", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "付款单过账正在处理，请勿重复提交")
    @PutMapping("/{id}/post")
    public AjaxResult post(@PathVariable Long id)
    {
        paymentService.post(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:apPayment:reverse')")
    @Log(title = "应付付款单红冲", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "付款单冲销正在处理，请勿重复提交")
    @PutMapping("/{id}/reverse")
    public AjaxResult reverse(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body)
    {
        String reason = body == null ? null : body.get("reason");
        return success(paymentService.reverse(id, reason));
    }
}
