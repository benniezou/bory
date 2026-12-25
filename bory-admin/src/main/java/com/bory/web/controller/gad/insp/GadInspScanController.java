package com.bory.web.controller.gad.insp;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.eam.inspection.constants.InspPermissions;
import com.bory.eam.inspection.service.InspScanService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 扫码点检页面接口：复用任务执行权限，返回对象基本信息与当前可执行任务。 */
@RestController
@RequestMapping("/gad/insp/scan")
public class GadInspScanController extends BaseController {

    private final InspScanService scanService;

    public GadInspScanController(InspScanService scanService) {
        this.scanService = scanService;
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.TASK_EXECUTE + "')")
    @GetMapping("/detail")
    public AjaxResult detail(@RequestParam String objectType,
                             @RequestParam String code,
                             @RequestParam(required = false) Long taskId) {
        return AjaxResult.success(scanService.scanDetail(objectType, code, taskId));
    }
}
