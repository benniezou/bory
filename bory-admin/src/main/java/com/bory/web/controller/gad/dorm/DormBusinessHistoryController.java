package com.bory.web.controller.gad.dorm;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.gad.dorm.base.constants.DormBusinessHistoryPermissions;
import com.bory.gad.dorm.base.dto.DormBusinessHistoryQuery;
import com.bory.gad.dorm.base.service.IDormBusinessHistoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 宿舍业务历史查询接口（GAD-06 批次6A）。
 *
 * <p>业务历史只追加，不提供修改/删除接口；列表与详情按公司隔离。
 */
@RestController
@RequestMapping("/gad/dorm/business-history")
public class DormBusinessHistoryController extends BaseController {

    private final IDormBusinessHistoryService businessHistoryService;

    public DormBusinessHistoryController(IDormBusinessHistoryService businessHistoryService) {
        this.businessHistoryService = businessHistoryService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormBusinessHistoryPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormBusinessHistoryQuery query) {
        return getDataTable(businessHistoryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormBusinessHistoryPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(businessHistoryService.detail(companyId, id));
    }
}
