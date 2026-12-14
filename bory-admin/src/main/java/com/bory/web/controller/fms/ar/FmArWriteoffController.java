package com.bory.web.controller.fms.ar;

import java.util.Map;
import jakarta.validation.Valid;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.fms.domain.dto.ArWriteoffRequest;
import com.bory.fms.service.IFmArWriteoffService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 应收核销 / 反核销（不生成 GL 凭证） */
@RestController
@RequestMapping("/fms/ar/writeoff")
public class FmArWriteoffController extends BaseController
{
    private final IFmArWriteoffService writeoffService;

    public FmArWriteoffController(IFmArWriteoffService writeoffService)
    {
        this.writeoffService = writeoffService;
    }

    @PreAuthorize("@ss.hasPermi('fms:arInvoice:writeoff')")
    @Log(title = "应收核销", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "应收核销正在处理，请勿重复提交")
    @PostMapping
    public AjaxResult writeOff(@Valid @RequestBody ArWriteoffRequest request)
    {
        return success(writeoffService.writeOff(request));
    }

    @PreAuthorize("@ss.hasPermi('fms:arInvoice:unwriteoff')")
    @Log(title = "应收核销反冲", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "应收反核销正在处理，请勿重复提交")
    @PostMapping("/{id}/reverse")
    public AjaxResult reverse(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body)
    {
        String reason = body == null ? null : body.get("reason");
        writeoffService.reverse(id, reason);
        return success();
    }
}
