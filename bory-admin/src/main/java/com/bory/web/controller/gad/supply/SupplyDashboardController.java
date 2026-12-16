package com.bory.web.controller.gad.supply;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.gad.purchase.constants.SupplyPermissions;
import com.bory.gad.purchase.service.SupplyDashboardService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 采购看板接口（GAD-02 采购看板，只读）。
 *
 * <p>看板不提供任何写入口，也不提供通用汇总接口绕开各单据自己的列表权限：
 * 计数按当前用户权限逐类计算，无权限的类别以 null + deniedCodes 出参表达。
 */
@RestController
@RequestMapping("/gad/supply/dashboard")
public class SupplyDashboardController extends BaseController {

    private final SupplyDashboardService dashboardService;

    public SupplyDashboardController(SupplyDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.DASHBOARD_QUERY + "')")
    @GetMapping("/todos")
    public AjaxResult todos(@RequestParam("companyId") Long companyId) {
        return AjaxResult.success(dashboardService.todos(companyId));
    }

    @PreAuthorize("@ss.hasPermi('" + SupplyPermissions.DASHBOARD_QUERY + "')")
    @GetMapping("/amounts")
    public AjaxResult amounts(@RequestParam("companyId") Long companyId,
                              @RequestParam(value = "periodKey", required = false) String periodKey) {
        return AjaxResult.success(dashboardService.periodAmounts(companyId, periodKey));
    }
}
