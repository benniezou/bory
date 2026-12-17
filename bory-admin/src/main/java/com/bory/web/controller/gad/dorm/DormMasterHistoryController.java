package com.bory.web.controller.gad.dorm;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.gad.dorm.base.constants.DormMasterHistoryPermissions;
import com.bory.gad.dorm.base.dto.DormMasterHistoryQuery;
import com.bory.gad.dorm.base.service.IDormMasterHistoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 宿舍档案变更历史查询接口（GAD-06 批次6A）。
 *
 * <p>档案变更历史只追加，不提供修改/删除接口；列表与详情按公司隔离。
 */
@RestController
@RequestMapping("/gad/dorm/master-history")
public class DormMasterHistoryController extends BaseController {

    private final IDormMasterHistoryService masterHistoryService;

    public DormMasterHistoryController(IDormMasterHistoryService masterHistoryService) {
        this.masterHistoryService = masterHistoryService;
    }

    @PreAuthorize("@ss.hasPermi('" + DormMasterHistoryPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(DormMasterHistoryQuery query) {
        return getDataTable(masterHistoryService.page(query));
    }

    @PreAuthorize("@ss.hasPermi('" + DormMasterHistoryPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable("id") Long id,
                             @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(masterHistoryService.detail(companyId, id));
    }
}
