package com.bory.web.controller.fms.ar;

import java.time.LocalDate;
import java.util.Map;
import jakarta.validation.Valid;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.fms.domain.FmArReceipt;
import com.bory.fms.domain.dto.ArReceiptSaveRequest;
import com.bory.fms.service.IFmArReceiptService;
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

/** 应收收款单 */
@RestController
@RequestMapping("/fms/ar/receipt")
public class FmArReceiptController extends BaseController
{
    private final IFmArReceiptService receiptService;

    public FmArReceiptController(IFmArReceiptService receiptService)
    {
        this.receiptService = receiptService;
    }

    @PreAuthorize("@ss.hasPermi('fms:arReceipt:list')")
    @GetMapping("/list")
    public TableDataInfo list(FmArReceipt query,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate beginDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate)
    {
        return getDataTable(receiptService.selectPage(startPage(), query, beginDate, endDate));
    }

    @PreAuthorize("@ss.hasPermi('fms:arReceipt:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(receiptService.selectDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('fms:arReceipt:add')")
    @Log(title = "应收收款单", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "收款单正在保存，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ArReceiptSaveRequest request)
    {
        return success(receiptService.save(request));
    }

    @PreAuthorize("@ss.hasPermi('fms:arReceipt:edit')")
    @Log(title = "应收收款单", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "收款单正在保存，请勿重复提交")
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody ArReceiptSaveRequest request)
    {
        return success(receiptService.save(request));
    }

    @PreAuthorize("@ss.hasPermi('fms:arReceipt:remove')")
    @Log(title = "应收收款单", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        receiptService.delete(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:arReceipt:review')")
    @Log(title = "应收收款单审核", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "收款单审核正在处理，请勿重复提交")
    @PutMapping("/{id}/review")
    public AjaxResult review(@PathVariable Long id)
    {
        receiptService.review(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:arReceipt:post')")
    @Log(title = "应收收款单过账", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "收款单过账正在处理，请勿重复提交")
    @PutMapping("/{id}/post")
    public AjaxResult post(@PathVariable Long id)
    {
        receiptService.post(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:arReceipt:reverse')")
    @Log(title = "应收收款单红冲", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "收款单冲销正在处理，请勿重复提交")
    @PutMapping("/{id}/reverse")
    public AjaxResult reverse(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body)
    {
        String reason = body == null ? null : body.get("reason");
        return success(receiptService.reverse(id, reason));
    }
}
