package com.bory.web.controller.gad.dorm;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.gad.dorm.residence.constants.DormResidentHistoryPermissions;
import com.bory.gad.dorm.residence.dto.DormResidentHistoryQuery;
import com.bory.gad.dorm.residence.service.IDormResidentHistoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 住宿人员关系历史接口（GAD-06 批次6B，只读）。
 */
@RestController
@RequestMapping("/gad/dorm/resident-history")
public class DormResidentHistoryController extends BaseController {

    private final IDormResidentHistoryService historyService;

    public DormResidentHistoryController(IDormResidentHistoryService historyService) {
        this.historyService = historyService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormResidentHistoryPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormResidentHistoryQuery query) {
        return getDataTable(historyService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormResidentHistoryPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(historyService.detail(companyId, id));
    }
}
