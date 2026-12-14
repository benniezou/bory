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
import com.bory.fms.domain.FmApInvoice;
import com.bory.fms.domain.dto.ApInvoiceSaveRequest;
import com.bory.fms.service.IFmApInvoiceService;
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

/** 应付发票 */
@RestController
@RequestMapping("/fms/ap/invoice")
public class FmApInvoiceController extends BaseController
{
    private final IFmApInvoiceService invoiceService;

    public FmApInvoiceController(IFmApInvoiceService invoiceService)
    {
        this.invoiceService = invoiceService;
    }

    @PreAuthorize("@ss.hasPermi('fms:apInvoice:list')")
    @GetMapping("/list")
    public TableDataInfo list(FmApInvoice query,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate beginDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate)
    {
        return getDataTable(invoiceService.selectPage(startPage(), query, beginDate, endDate));
    }

    @PreAuthorize("@ss.hasPermi('fms:apInvoice:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(invoiceService.selectDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('fms:apInvoice:add')")
    @Log(title = "应付发票", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "应付发票正在保存，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ApInvoiceSaveRequest request)
    {
        return success(invoiceService.save(request));
    }

    @PreAuthorize("@ss.hasPermi('fms:apInvoice:edit')")
    @Log(title = "应付发票", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "应付发票正在保存，请勿重复提交")
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody ApInvoiceSaveRequest request)
    {
        return success(invoiceService.save(request));
    }

    @PreAuthorize("@ss.hasPermi('fms:apInvoice:remove')")
    @Log(title = "应付发票", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        invoiceService.delete(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:apInvoice:review')")
    @Log(title = "应付发票审核", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "应付发票审核正在处理，请勿重复提交")
    @PutMapping("/{id}/review")
    public AjaxResult review(@PathVariable Long id)
    {
        invoiceService.review(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:apInvoice:post')")
    @Log(title = "应付发票过账", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "应付发票过账正在处理，请勿重复提交")
    @PutMapping("/{id}/post")
    public AjaxResult post(@PathVariable Long id)
    {
        invoiceService.post(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:apInvoice:reverse')")
    @Log(title = "应付发票红冲", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "应付发票冲销正在处理，请勿重复提交")
    @PutMapping("/{id}/reverse")
    public AjaxResult reverse(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body)
    {
        String reason = body == null ? null : body.get("reason");
        return success(invoiceService.reverse(id, reason));
    }
}
