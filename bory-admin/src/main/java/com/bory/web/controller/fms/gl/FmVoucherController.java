package com.bory.web.controller.fms.gl;

import java.time.LocalDate;
import java.util.Map;
import jakarta.validation.Valid;

import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.fms.domain.FmGlVoucher;
import com.bory.fms.domain.dto.VoucherGenerateCommand;
import com.bory.fms.domain.dto.VoucherSaveRequest;
import com.bory.fms.service.IFmVoucherGenerateService;
import com.bory.fms.service.IFmVoucherService;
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

/** 会计凭证 */
@RestController
@RequestMapping("/fms/gl/voucher")
public class FmVoucherController extends BaseController
{
    private final IFmVoucherService voucherService;

    private final IFmVoucherGenerateService voucherGenerateService;

    public FmVoucherController(IFmVoucherService voucherService,
            IFmVoucherGenerateService voucherGenerateService)
    {
        this.voucherService = voucherService;
        this.voucherGenerateService = voucherGenerateService;
    }

    /** 按来源单据生成草稿凭证：幂等键 sourceSystem:sourceType:sourceNo，重复提交返回已关联凭证ID */
    @PreAuthorize("@ss.hasPermi('fms:voucher:generate')")
    @Log(title = "会计凭证自动生成", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "凭证生成正在处理，请勿重复提交")
    @PostMapping("/generate")
    public AjaxResult generate(@Valid @RequestBody VoucherGenerateCommand command)
    {
        return success(voucherGenerateService.generate(command));
    }

    @PreAuthorize("@ss.hasPermi('fms:voucher:list')")
    @GetMapping("/list")
    public TableDataInfo list(FmGlVoucher query,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate beginDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate)
    {
        return getDataTable(voucherService.selectPage(startPage(), query, beginDate, endDate));
    }

    @PreAuthorize("@ss.hasPermi('fms:voucher:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(voucherService.selectDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('fms:voucher:add')")
    @Log(title = "会计凭证", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "凭证正在保存，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Valid @RequestBody VoucherSaveRequest request)
    {
        return success(voucherService.save(request));
    }

    @PreAuthorize("@ss.hasPermi('fms:voucher:edit')")
    @Log(title = "会计凭证", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "凭证正在保存，请勿重复提交")
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody VoucherSaveRequest request)
    {
        return success(voucherService.save(request));
    }

    @PreAuthorize("@ss.hasPermi('fms:voucher:remove')")
    @Log(title = "会计凭证", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        voucherService.delete(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:voucher:review')")
    @Log(title = "会计凭证审核", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "凭证审核正在处理，请勿重复提交")
    @PutMapping("/{id}/review")
    public AjaxResult review(@PathVariable Long id)
    {
        voucherService.review(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:voucher:review')")
    @Log(title = "会计凭证弃审", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "凭证反审核正在处理，请勿重复提交")
    @PutMapping("/{id}/unreview")
    public AjaxResult unreview(@PathVariable Long id)
    {
        voucherService.unreview(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:voucher:post')")
    @Log(title = "会计凭证过账", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "凭证过账正在处理，请勿重复提交")
    @PutMapping("/{id}/post")
    public AjaxResult post(@PathVariable Long id)
    {
        voucherService.post(id);
        return success();
    }

    @PreAuthorize("@ss.hasPermi('fms:voucher:reverse')")
    @Log(title = "会计凭证冲销", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "凭证冲销正在处理，请勿重复提交")
    @PutMapping("/{id}/reverse")
    public AjaxResult reverse(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body)
    {
        String reason = body == null ? null : body.get("reason");
        return success(voucherService.reverse(id, reason));
    }
}
