package com.bory.web.controller.eam.inspection;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.eam.inspection.constants.InspPermissions;
import com.bory.eam.inspection.service.InspTaskService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** 巡检记录只读查询接口（仅已完成任务，记录编号沿用任务编号）。 */
@RestController
@RequestMapping("/eam/insp/records")
public class InspRecordController extends BaseController {

    private final InspTaskService taskService;

    public InspRecordController(InspTaskService taskService) {
        this.taskService = taskService;
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.RECORD_LIST + "')")
    @GetMapping
    public TableDataInfo page(@RequestParam(required = false) Integer pageNum,
                              @RequestParam(required = false) Integer pageSize,
                              @RequestParam(required = false) String taskCode,
                              @RequestParam(required = false) String keyword,
                              @RequestParam(required = false) String objectType,
                              @RequestParam(required = false) Long objectId,
                              @RequestParam(required = false) Long planId,
                              @RequestParam(required = false) Long templateId,
                              @RequestParam(required = false) Long assigneeId,
                              @RequestParam(required = false) String result,
                              @RequestParam(required = false) String startDate,
                              @RequestParam(required = false) String endDate) {
        return getDataTable(taskService.pageRecords(pageNum, pageSize, taskCode, keyword, objectType, objectId,
                planId, templateId, assigneeId, result, startDate, endDate));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.RECORD_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable Long id) {
        return AjaxResult.success(taskService.recordDetail(id));
    }
}
