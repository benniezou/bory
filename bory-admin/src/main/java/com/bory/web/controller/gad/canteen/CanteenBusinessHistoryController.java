package com.bory.web.controller.gad.canteen;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.gad.canteen.base.constants.CanteenBusinessHistoryPermissions;
import com.bory.gad.canteen.base.dto.CanteenBusinessHistoryQuery;
import com.bory.gad.canteen.base.service.ICanteenBusinessHistoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 员工餐厅业务历史查询接口（GAD-07 批次7A）。
 *
 * <p>业务历史只追加，不提供修改/删除接口；列表与详情按公司隔离。
 */
@RestController
@RequestMapping("/gad/canteen/business-history")
public class CanteenBusinessHistoryController extends BaseController {

    private final ICanteenBusinessHistoryService businessHistoryService;

    public CanteenBusinessHistoryController(ICanteenBusinessHistoryService businessHistoryService) {
        this.businessHistoryService = businessHistoryService;
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenBusinessHistoryPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(CanteenBusinessHistoryQuery query) {
        return getDataTable(businessHistoryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + CanteenBusinessHistoryPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(businessHistoryService.detail(companyId, id));
    }
}
