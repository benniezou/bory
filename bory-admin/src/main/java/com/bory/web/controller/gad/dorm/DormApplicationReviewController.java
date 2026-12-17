package com.bory.web.controller.gad.dorm;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.gad.dorm.residence.constants.DormApplicationReviewPermissions;
import com.bory.gad.dorm.residence.dto.DormApplicationReviewQuery;
import com.bory.gad.dorm.residence.service.IDormApplicationReviewService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 住宿申请审核记录接口（GAD-06 批次6B，只读）。
 */
@RestController
@RequestMapping("/gad/dorm/application-review")
public class DormApplicationReviewController extends BaseController {

    private final IDormApplicationReviewService reviewService;

    public DormApplicationReviewController(IDormApplicationReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormApplicationReviewPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormApplicationReviewQuery query) {
        return getDataTable(reviewService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormApplicationReviewPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(reviewService.detail(companyId, id));
    }
}
