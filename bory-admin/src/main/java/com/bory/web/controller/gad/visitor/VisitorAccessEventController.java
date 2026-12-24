package com.bory.web.controller.gad.visitor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.VisitorAccessEventQuery;
import com.bory.gad.visitor.dto.VisitorAccessEventReportRequest;
import com.bory.gad.visitor.service.VisitorAccessEventService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GAD-05.7 访客通行事件接口。
 *
 * <p>上报按 deviceEventId / Idempotency-Key 幂等；放行时入厂联动到访登记、出口联动自动离厂。
 */
@RestController
@RequestMapping("/gad/visitor/access-event")
public class VisitorAccessEventController extends BaseController {

    private final VisitorAccessEventService accessEventService;

    public VisitorAccessEventController(VisitorAccessEventService accessEventService) {
        this.accessEventService = accessEventService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.ACCESS_QUERY + "')")
    @GetMapping("/list")
    public TableDataInfo list(VisitorAccessEventQuery query) {
        return getDataTable(accessEventService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.ACCESS_REPORT + "')")
    @Log(title = "访客通行事件上报", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult report(@RequestBody VisitorAccessEventReportRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return AjaxResult.success(accessEventService.report(request, idempotencyKey));
    }
}
