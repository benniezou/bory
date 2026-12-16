package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.VisitorVerificationMatchRequest;
import com.bory.gad.visitor.dto.VisitorVerificationQuery;
import com.bory.gad.visitor.dto.VisitorVerificationRequest;
import com.bory.gad.visitor.service.VisitorVerificationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GAD-05.5 身份核验接口。
 *
 * <p>待核验列表来自已确认的来访预约；证件匹配只返回脱敏结果；
 * 现场核验建档要求 Idempotency-Key 请求头，companyId 一律必传。
 */
@RestController
@RequestMapping("/gad/visitor/verification")
public class VisitorVerificationController extends BaseController {

    private final VisitorVerificationService verificationService;

    public VisitorVerificationController(VisitorVerificationService verificationService) {
        this.verificationService = verificationService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VERIFICATION_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VisitorVerificationQuery query) {
        return getDataTable(verificationService.page(query));
    }

    /** 证件匹配（只读）：返回脱敏后的访客档案与限制名单命中标记。 */
    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VERIFICATION_MATCH + "')")
    @PostMapping("/match")
    public AjaxResult match(@RequestBody VisitorVerificationMatchRequest request) {
        return AjaxResult.success(verificationService.match(request));
    }

    /** 现场核验：命中已有档案则更新核验状态，未命中则建档，并回填来访预约/明细。 */
    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.VERIFICATION_VERIFY + "')")
    @Log(title = "访客身份核验", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/verify")
    public AjaxResult verify(@RequestBody VisitorVerificationRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(verificationService.verify(request, idempotencyKey));
    }
}
