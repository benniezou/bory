package com.bory.web.controller.eam.inspection;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.eam.inspection.constants.InspPermissions;
import com.bory.eam.inspection.domain.*;
import com.bory.eam.inspection.dto.InspActionRequest;
import com.bory.eam.inspection.service.InspPlanService;
import com.bory.eam.inspection.service.InspTaskGenerationService;
import com.bory.eam.inspection.support.InspIdempotency;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** 统一巡检引擎计划接口。 */
@RestController
@RequestMapping("/eam/insp/plans")
public class InspPlanController extends BaseController {

    private final InspPlanService planService;
    private final InspTaskGenerationService generationService;
    private final InspIdempotency idem;

    public InspPlanController(InspPlanService planService, InspTaskGenerationService generationService,
                              InspIdempotency idem) {
        this.planService = planService;
        this.generationService = generationService;
        this.idem = idem;
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.PLAN_LIST + "')")
    @GetMapping
    public TableDataInfo page(@RequestParam(required = false) Integer pageNum,
                              @RequestParam(required = false) Integer pageSize,
                              @RequestParam(required = false) String businessDomain,
                              @RequestParam(required = false) String itemUsage,
                              @RequestParam(required = false) String status,
                              @RequestParam(required = false) String keyword) {
        return getDataTable(planService.pagePlans(pageNum, pageSize, businessDomain, itemUsage, status, keyword));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.PLAN_LIST + "')")
    @GetMapping("/{id}")
    public AjaxResult detail(@PathVariable Long id) {
        return AjaxResult.success(planService.planDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.PLAN_EDIT + "')")
    @Log(title = "巡检计划新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody InspPlan body,
                             @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Long id = idem.execute("INSP_PLAN_CREATE", key, body, () -> planService.createPlan(body).getId());
        return AjaxResult.success(id);
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.PLAN_EDIT + "')")
    @Log(title = "巡检计划修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable Long id, @RequestBody InspPlan body,
                             @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_PLAN_UPDATE", key, body, () -> planService.updatePlan(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.PLAN_EDIT + "')")
    @Log(title = "巡检计划删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable Long id,
                             @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_PLAN_DELETE", key, "delete:" + id, () -> planService.softDeleteDraftPlan(id));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.PLAN_EDIT + "')")
    @Log(title = "巡检计划状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable Long id, @RequestBody InspActionRequest body,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_PLAN_STATUS", key, body, () -> planService.changeStatus(id, body.getTargetStatus(), body.getReason()));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.PLAN_EDIT + "')")
    @Log(title = "巡检计划对象维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/objects")
    public AjaxResult replaceObjects(@PathVariable Long id, @RequestBody List<InspPlanObject> body,
                                     @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_PLAN_OBJECTS", key, body, () -> planService.replacePlanObjects(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.PLAN_EDIT + "')")
    @Log(title = "巡检计划排程维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}/schedules")
    public AjaxResult replaceSchedules(@PathVariable Long id, @RequestBody List<InspPlanSchedule> body,
                                       @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_PLAN_SCHEDULES", key, body, () -> planService.replaceSchedules(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.PLAN_EDIT + "')")
    @Log(title = "巡检计划对象项目维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/object-items/{planObjectId}")
    public AjaxResult replaceObjectItems(@PathVariable Long planObjectId, @RequestBody List<InspPlanObjectItem> body,
                                         @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_PLAN_OBJ_ITEMS", key, body, () -> planService.replacePlanObjectItems(planObjectId, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.PLAN_GENERATE + "')")
    @Log(title = "巡检计划生成任务", businessType = BusinessType.OTHER)
    @RepeatSubmit
    @PostMapping("/{id}/generate")
    public AjaxResult generate(@PathVariable Long id,
                               @RequestParam(required = false) LocalDate startDate,
                               @RequestParam(required = false) LocalDate endDate,
                               @RequestParam(required = false) String slot,
                               @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        MapBody body = new MapBody(startDate, endDate, slot);
        Object[] holder = new Object[1];
        idem.execute("INSP_PLAN_GENERATE", key, body, () -> {
            holder[0] = generationService.generatePlanTasks(id, startDate, endDate, slot);
            return 0L;
        });
        Object result = holder[0] != null ? holder[0] : generationService.generatePlanTasks(id, startDate, endDate, slot);
        return AjaxResult.success(result);
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.PLAN_GENERATE + "')")
    @Log(title = "巡检到期计划批量生成", businessType = BusinessType.OTHER)
    @RepeatSubmit
    @PostMapping("/generate-due")
    public AjaxResult generateDue(@RequestParam(required = false) LocalDate date,
                                  @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Object[] holder = new Object[1];
        idem.execute("INSP_GENERATE_DUE", key, "date:" + date, () -> {
            holder[0] = generationService.generateDuePlans(date);
            return 0L;
        });
        Object result = holder[0] != null ? holder[0] : generationService.generateDuePlans(date);
        return AjaxResult.success(result);
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.PLAN_LIST + "')")
    @GetMapping("/generation-logs")
    public TableDataInfo logs(@RequestParam(required = false) Integer pageNum,
                              @RequestParam(required = false) Integer pageSize,
                              @RequestParam(required = false) Long planId,
                              @RequestParam(required = false) String status,
                              @RequestParam(required = false) LocalDate date) {
        return getDataTable(generationService.pageLogs(pageNum, pageSize, planId, status, date));
    }

    private static final class MapBody {
        private final LocalDate startDate;
        private final LocalDate endDate;
        private final String slot;

        private MapBody(LocalDate startDate, LocalDate endDate, String slot) {
            this.startDate = startDate;
            this.endDate = endDate;
            this.slot = slot;
        }

        public LocalDate getStartDate() { return startDate; }
        public LocalDate getEndDate() { return endDate; }
        public String getSlot() { return slot; }
    }
}
