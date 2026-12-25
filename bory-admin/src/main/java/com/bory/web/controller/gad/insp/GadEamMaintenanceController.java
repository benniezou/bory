package com.bory.web.controller.gad.insp;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.eam.inspection.constants.InspPermissions;
import com.bory.eam.inspection.domain.*;
import com.bory.eam.maintenance.domain.*;
import com.bory.eam.maintenance.dto.EamTaskCompleteRequest;
import com.bory.eam.maintenance.dto.EamTaskManualRequest;
import com.bory.eam.inspection.dto.InspActionRequest;
import com.bory.eam.maintenance.service.EamMaintenanceService;
import com.bory.eam.inspection.support.InspIdempotency;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** EAM 设备保养统一引擎接口：标准、计划、工单执行、物料人工、完工验收。 */
@RestController
@RequestMapping("/gad/eam/maint")
public class GadEamMaintenanceController extends BaseController {

    private final EamMaintenanceService service;
    private final InspIdempotency idem;

    public GadEamMaintenanceController(EamMaintenanceService service, InspIdempotency idem) {
        this.service = service;
        this.idem = idem;
    }

    // ---------- 标准 ----------
    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_LIST + "')")
    @GetMapping("/standards")
    public TableDataInfo pageStandards(@RequestParam(required = false) Integer pageNum,
                                       @RequestParam(required = false) Integer pageSize,
                                       @RequestParam(required = false) String status,
                                       @RequestParam(required = false) String maintenanceType,
                                       @RequestParam(required = false) String keyword) {
        return getDataTable(service.pageStandards(pageNum, pageSize, status, maintenanceType, keyword));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_QUERY + "')")
    @GetMapping("/standards/{id}")
    public AjaxResult standardDetail(@PathVariable Long id) {
        return AjaxResult.success(service.standardDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EDIT + "')")
    @Log(title = "保养标准新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/standards")
    public AjaxResult createStandard(@RequestBody EamMaintenanceStandard body,
                                     @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Long id = idem.execute("EAM_STD_CREATE", key, body, () -> service.createStandard(body).getId());
        return AjaxResult.success(id);
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EDIT + "')")
    @Log(title = "保养标准修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/standards/{id}")
    public AjaxResult updateStandard(@PathVariable Long id, @RequestBody EamMaintenanceStandard body,
                                     @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("EAM_STD_UPDATE", key, body, () -> service.updateStandard(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EDIT + "')")
    @Log(title = "保养标准项目维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/standards/{id}/items")
    public AjaxResult replaceStandardItems(@PathVariable Long id, @RequestBody List<EamMaintenanceStandardItem> body,
                                           @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("EAM_STD_ITEMS", key, body, () -> service.replaceStandardItems(id, body));
        return AjaxResult.success();
    }

    // ---------- 计划 ----------
    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_LIST + "')")
    @GetMapping("/plans")
    public TableDataInfo pagePlans(@RequestParam(required = false) Integer pageNum,
                                   @RequestParam(required = false) Integer pageSize,
                                   @RequestParam(required = false) String status,
                                   @RequestParam(required = false) String keyword) {
        return getDataTable(service.pagePlans(pageNum, pageSize, status, keyword));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_QUERY + "')")
    @GetMapping("/plans/{id}")
    public AjaxResult planDetail(@PathVariable Long id) {
        return AjaxResult.success(service.planDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EDIT + "')")
    @Log(title = "保养计划新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/plans")
    public AjaxResult createPlan(@RequestBody EamMaintenancePlan body,
                                 @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Long id = idem.execute("EAM_PLAN_CREATE", key, body, () -> service.createPlan(body).getId());
        return AjaxResult.success(id);
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EDIT + "')")
    @Log(title = "保养计划修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/plans/{id}")
    public AjaxResult updatePlan(@PathVariable Long id, @RequestBody EamMaintenancePlan body,
                                 @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("EAM_PLAN_UPDATE", key, body, () -> service.updatePlan(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EDIT + "')")
    @Log(title = "保养计划状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/plans/{id}/status")
    public AjaxResult changePlanStatus(@PathVariable Long id, @RequestBody InspActionRequest body,
                                       @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("EAM_PLAN_STATUS", key, body, () -> service.changePlanStatus(id, body.getTargetStatus(), body.getReason()));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EDIT + "')")
    @Log(title = "保养计划设备维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/plans/{id}/equipments")
    public AjaxResult replacePlanEquipments(@PathVariable Long id,
                                            @RequestBody List<EamMaintenancePlanEquipment> body,
                                            @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("EAM_PLAN_EQUIPMENTS", key, body, () -> service.replacePlanEquipments(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_GENERATE + "')")
    @Log(title = "保养计划生成工单", businessType = BusinessType.OTHER)
    @RepeatSubmit
    @PostMapping("/plans/{id}/generate")
    public AjaxResult generatePlanTasks(@PathVariable Long id,
                                        @RequestParam(required = false) LocalDate date,
                                        @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Object[] holder = new Object[1];
        idem.execute("EAM_PLAN_GENERATE", key, "plan:" + id + ":" + date, () -> {
            holder[0] = service.generatePlanTasks(id, date);
            return 0L;
        });
        Object result = holder[0] != null ? holder[0] : service.generatePlanTasks(id, date);
        return AjaxResult.success(result);
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_GENERATE + "')")
    @Log(title = "保养到期计划批量生成", businessType = BusinessType.OTHER)
    @RepeatSubmit
    @PostMapping("/plans/generate-due")
    public AjaxResult generateDue(@RequestParam(required = false) LocalDate date,
                                  @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Object[] holder = new Object[1];
        idem.execute("EAM_GENERATE_DUE", key, "date:" + date, () -> {
            holder[0] = service.generateDuePlans(date);
            return 0L;
        });
        Object result = holder[0] != null ? holder[0] : service.generateDuePlans(date);
        return AjaxResult.success(result);
    }

    // ---------- 工单 ----------
    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_LIST + "')")
    @GetMapping("/tasks")
    public TableDataInfo pageTasks(@RequestParam(required = false) Integer pageNum,
                                   @RequestParam(required = false) Integer pageSize,
                                   @RequestParam(required = false) String taskStatus,
                                   @RequestParam(required = false) Long equipmentId,
                                   @RequestParam(required = false) Long planId,
                                   @RequestParam(required = false) Long assignedUserId,
                                   @RequestParam(required = false) Integer isOverdue,
                                   @RequestParam(required = false) String keyword) {
        return getDataTable(service.pageTasks(pageNum, pageSize, taskStatus, equipmentId, planId,
                assignedUserId, isOverdue, keyword));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_QUERY + "')")
    @GetMapping("/tasks/{id}")
    public AjaxResult taskDetail(@PathVariable Long id) {
        return AjaxResult.success(service.taskDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EXECUTE + "')")
    @Log(title = "保养工单手动创建", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/tasks/manual")
    public AjaxResult createManualTask(@RequestBody EamTaskManualRequest body,
                                       @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Long id = idem.execute("EAM_TASK_MANUAL", key, body, () -> service.createManualTask(body));
        return AjaxResult.success(id);
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EXECUTE + "')")
    @Log(title = "保养工单开始", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/tasks/{id}/start")
    public AjaxResult startTask(@PathVariable Long id,
                                @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("EAM_TASK_START", key, "start:" + id, () -> service.startTask(id));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EXECUTE + "')")
    @Log(title = "保养项目结果录入", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/tasks/{taskId}/items/{itemId}")
    public AjaxResult saveTaskItem(@PathVariable Long taskId, @PathVariable Long itemId,
                                   @RequestBody InspActionRequest body,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("EAM_TASK_ITEM", key, body, () -> service.saveTaskItem(taskId, itemId, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EXECUTE + "')")
    @Log(title = "保养物料登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/tasks/{taskId}/materials")
    public AjaxResult addMaterial(@PathVariable Long taskId, @RequestBody InspActionRequest body,
                                  @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Long id = idem.execute("EAM_TASK_MATERIAL_ADD", key, body, () -> service.addMaterial(taskId, body));
        return AjaxResult.success(id);
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EXECUTE + "')")
    @Log(title = "保养物料删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/tasks/{taskId}/materials/{materialId}")
    public AjaxResult deleteMaterial(@PathVariable Long taskId, @PathVariable Long materialId,
                                     @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("EAM_TASK_MATERIAL_DEL", key, taskId + ":" + materialId, () -> service.deleteMaterial(taskId, materialId));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EXECUTE + "')")
    @Log(title = "保养人工登记", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/tasks/{taskId}/labors")
    public AjaxResult addLabor(@PathVariable Long taskId, @RequestBody InspActionRequest body,
                               @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Long id = idem.execute("EAM_TASK_LABOR_ADD", key, body, () -> service.addLabor(taskId, body));
        return AjaxResult.success(id);
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EXECUTE + "')")
    @Log(title = "保养人工删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/tasks/{taskId}/labors/{laborId}")
    public AjaxResult deleteLabor(@PathVariable Long taskId, @PathVariable Long laborId,
                                  @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("EAM_TASK_LABOR_DEL", key, taskId + ":" + laborId, () -> service.deleteLabor(taskId, laborId));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EXECUTE + "')")
    @Log(title = "保养关联验收检查", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/tasks/{id}/acceptance-inspection")
    public AjaxResult linkAcceptanceInspection(@PathVariable Long id, @RequestParam Long inspTaskId,
                                               @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("EAM_TASK_LINK_INSP", key, id + ":" + inspTaskId, () -> service.linkAcceptanceInspectionTask(id, inspTaskId));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EXECUTE + "')")
    @Log(title = "保养工单完工提交", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/tasks/{id}/complete")
    public AjaxResult completeTask(@PathVariable Long id, @RequestBody EamTaskCompleteRequest body,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Long recordId = idem.execute("EAM_TASK_COMPLETE", key, body, () -> service.completeTask(id, body).getId());
        return AjaxResult.success(recordId);
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_ACCEPT + "')")
    @Log(title = "保养工单验收", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/tasks/{id}/accept")
    public AjaxResult acceptTask(@PathVariable Long id,
                                 @RequestBody(required = false) InspActionRequest body,
                                 @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("EAM_TASK_ACCEPT", key, "accept:" + id, () -> service.acceptTask(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_EXECUTE + "')")
    @Log(title = "保养工单取消", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/tasks/{id}/cancel")
    public AjaxResult cancelTask(@PathVariable Long id, @RequestBody InspActionRequest body,
                                 @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("EAM_TASK_CANCEL", key, body, () -> service.cancelTask(id, body == null ? null : body.getReason()));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.MAINT_LIST + "')")
    @Log(title = "保养工单逾期刷新", businessType = BusinessType.OTHER)
    @RepeatSubmit
    @PostMapping("/tasks/refresh-overdue")
    public AjaxResult refreshOverdue(@RequestHeader(value = "Idempotency-Key", required = false) String key) {
        int[] count = new int[1];
        idem.execute("EAM_TASK_OVERDUE", key, "overdue", () -> {
            count[0] = service.refreshOverdue();
            return (long) count[0];
        });
        return AjaxResult.success(count[0]);
    }
}
