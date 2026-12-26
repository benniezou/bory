package com.bory.web.controller.eam.inspection;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.eam.inspection.constants.InspPermissions;
import com.bory.eam.inspection.dto.InspTaskSaveRequest;
import com.bory.eam.inspection.service.InspTaskService;
import com.bory.eam.inspection.support.InspIdempotency;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** 统一巡检/点检任务执行接口（首期仅执行人暂存与提交即完成）。 */
@RestController
@RequestMapping("/eam/insp/tasks")
public class InspTaskController extends BaseController {

    private final InspTaskService taskService;
    private final InspIdempotency idem;

    public InspTaskController(InspTaskService taskService, InspIdempotency idem) {
        this.taskService = taskService;
        this.idem = idem;
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.TASK_LIST + "')")
    @GetMapping
    public TableDataInfo page(@RequestParam(required = false) Integer pageNum,
                              @RequestParam(required = false) Integer pageSize,
                              @RequestParam(required = false) String businessDomain,
                              @RequestParam(required = false) String itemUsage,
                              @RequestParam(required = false) String taskStatus,
                              @RequestParam(required = false) String objectType,
                              @RequestParam(required = false) Long objectId,
                              @RequestParam(required = false) Long assigneeId,
                              @RequestParam(required = false) Integer isOverdue,
                              @RequestParam(required = false) String keyword,
                              @RequestParam(required = false) String startDate,
                              @RequestParam(required = false) String endDate) {
        return getDataTable(taskService.pageTasks(pageNum, pageSize, businessDomain, itemUsage, taskStatus,
                objectType, objectId, assigneeId, isOverdue, keyword, startDate, endDate));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.TASK_QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable Long id) {
        return AjaxResult.success(taskService.taskDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.TASK_EXECUTE + "')")
    @Log(title = "巡检任务开始", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/start")
    public AjaxResult start(@PathVariable Long id,
                            @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_TASK_START", key, "start:" + id, () -> taskService.startTask(id));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.TASK_EXECUTE + "')")
    @Log(title = "巡检任务暂存", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/draft")
    public AjaxResult saveDraft(@PathVariable Long id, @RequestBody InspTaskSaveRequest body,
                                @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_TASK_DRAFT", key, body, () -> taskService.saveDraft(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.TASK_EXECUTE + "')")
    @Log(title = "巡检任务提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable Long id, @RequestBody InspTaskSaveRequest body,
                             @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_TASK_SUBMIT", key, body, () -> taskService.submitTask(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.TASK_LIST + "')")
    @Log(title = "巡检任务逾期刷新", businessType = BusinessType.OTHER)
    @RepeatSubmit
    @PostMapping("/refresh-overdue")
    public AjaxResult refreshOverdue(@RequestHeader(value = "Idempotency-Key", required = false) String key) {
        int[] count = new int[1];
        idem.execute("INSP_TASK_OVERDUE", key, "overdue", () -> {
            count[0] = taskService.refreshOverdue();
            return (long) count[0];
        });
        return AjaxResult.success(count[0]);
    }
}
