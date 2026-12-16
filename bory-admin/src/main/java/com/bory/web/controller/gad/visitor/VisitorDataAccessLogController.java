package com.bory.web.controller.gad.visitor;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.page.TableDataInfo;
import com.bory.gad.visitor.constants.VisitorPermissions;
import com.bory.gad.visitor.dto.VisitorDataAccessQuery;
import com.bory.gad.visitor.service.VisitorProfileService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GAD-05.1 敏感数据访问审计日志查询接口（只读）。
 */
@RestController
@RequestMapping("/gad/visitor/data-access")
public class VisitorDataAccessLogController extends BaseController {

    private final VisitorProfileService profileService;

    public VisitorDataAccessLogController(VisitorProfileService profileService) {
        this.profileService = profileService;
    }

    @PreAuthorize("@ss.hasPermi('" + VisitorPermissions.DATA_ACCESS_LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(VisitorDataAccessQuery query) {
        return getDataTable(profileService.pageDataAccess(query));
    }
}
