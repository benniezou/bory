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
import com.bory.eam.inspection.dto.InspStandardSaveRequest;
import com.bory.eam.inspection.service.InspLibraryService;
import com.bory.eam.inspection.support.InspIdempotency;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 统一巡检引擎基础库接口：项目、API配置、模板、对象配置。 */
@RestController
@RequestMapping("/eam/insp")
public class InspLibraryController extends BaseController {

    private final InspLibraryService libraryService;
    private final InspIdempotency idem;

    public InspLibraryController(InspLibraryService libraryService, InspIdempotency idem) {
        this.libraryService = libraryService;
        this.idem = idem;
    }

    // ---------- 项目 ----------
    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_LIST + "')")
    @GetMapping("/items")
    public TableDataInfo pageItems(@RequestParam(required = false) Integer pageNum,
                                   @RequestParam(required = false) Integer pageSize,
                                   @RequestParam(required = false) String businessDomain,
                                   @RequestParam(required = false) String itemUsage,
                                   @RequestParam(required = false) String status,
                                   @RequestParam(required = false) String keyword) {
        return getDataTable(libraryService.pageItems(pageNum, pageSize, businessDomain, itemUsage, status, keyword));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_LIST + "')")
    @GetMapping("/items/{id}")
    public AjaxResult itemDetail(@PathVariable Long id) {
        return AjaxResult.success(libraryService.itemDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检项目新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/items")
    public AjaxResult createItem(@RequestBody InspItem body,
                                 @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Long id = idem.execute("INSP_ITEM_CREATE", key, body, () -> libraryService.createItem(body).getId());
        return AjaxResult.success(id);
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检项目修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/items/{id}")
    public AjaxResult updateItem(@PathVariable Long id, @RequestBody InspItem body,
                                 @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_ITEM_UPDATE", key, body, () -> libraryService.updateItem(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检项目删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/items/{id}")
    public AjaxResult deleteItem(@PathVariable Long id,
                                 @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_ITEM_DELETE", key, "delete:" + id, () -> libraryService.deleteItem(id));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检项目选项维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/items/{id}/options")
    public AjaxResult replaceOptions(@PathVariable Long id, @RequestBody List<InspItemOption> body,
                                     @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_ITEM_OPTIONS", key, body, () -> libraryService.replaceOptions(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检项目规则维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/items/{id}/rules")
    public AjaxResult replaceRules(@PathVariable Long id, @RequestBody List<InspItemRule> body,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_ITEM_RULES", key, body, () -> libraryService.replaceRules(id, body));
        return AjaxResult.success();
    }

    // ---------- API 配置（仅配置维护，外呼暂不启用） ----------
    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_LIST + "')")
    @GetMapping("/api-configs")
    public TableDataInfo pageApiConfigs(@RequestParam(required = false) Integer pageNum,
                                        @RequestParam(required = false) Integer pageSize,
                                        @RequestParam(required = false) String businessDomain,
                                        @RequestParam(required = false) String keyword) {
        return getDataTable(libraryService.pageApiConfigs(pageNum, pageSize, businessDomain, keyword));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_LIST + "')")
    @GetMapping("/api-configs/{id}")
    public AjaxResult apiConfigDetail(@PathVariable Long id) {
        return AjaxResult.success(libraryService.apiConfigDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检API配置新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/api-configs")
    public AjaxResult createApiConfig(@RequestBody InspApiConfig body,
                                      @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Long id = idem.execute("INSP_API_CREATE", key, body, () -> libraryService.createApiConfig(body).getId());
        return AjaxResult.success(id);
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检API配置修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/api-configs/{id}")
    public AjaxResult updateApiConfig(@PathVariable Long id, @RequestBody InspApiConfig body,
                                      @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_API_UPDATE", key, body, () -> libraryService.updateApiConfig(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检API配置删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/api-configs/{id}")
    public AjaxResult deleteApiConfig(@PathVariable Long id,
                                      @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_API_DELETE", key, "delete:" + id, () -> libraryService.deleteApiConfig(id));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检API字段映射维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/api-configs/{id}/mappings")
    public AjaxResult replaceMappings(@PathVariable Long id, @RequestBody List<InspApiMapping> body,
                                      @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_API_MAPPINGS", key, body, () -> libraryService.replaceMappings(id, body));
        return AjaxResult.success();
    }

    // ---------- 巡检标准（模板） ----------
    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_LIST + "')")
    @GetMapping("/templates")
    public TableDataInfo pageTemplates(@RequestParam(required = false) Integer pageNum,
                                       @RequestParam(required = false) Integer pageSize,
                                       @RequestParam(required = false) String businessDomain,
                                       @RequestParam(required = false) String itemUsage,
                                       @RequestParam(required = false) String status,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) String objectType,
                                       @RequestParam(required = false) String categoryCode,
                                       @RequestParam(required = false) String formStyle) {
        return getDataTable(libraryService.pageTemplates(pageNum, pageSize, businessDomain, itemUsage, status,
                keyword, objectType, categoryCode, formStyle));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_LIST + "')")
    @GetMapping("/templates/{id}")
    public AjaxResult templateDetail(@PathVariable Long id) {
        return AjaxResult.success(libraryService.templateDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检标准新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/templates")
    public AjaxResult createTemplate(@RequestBody InspStandardSaveRequest body,
                                     @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Long id = idem.execute("INSP_TEMPLATE_CREATE", key, body, () -> libraryService.createStandard(body).getId());
        return AjaxResult.success(id);
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检标准修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/templates/{id}")
    public AjaxResult updateTemplate(@PathVariable Long id, @RequestBody InspStandardSaveRequest body,
                                     @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_TEMPLATE_UPDATE", key, body, () -> libraryService.updateStandard(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检标准状态变更", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/templates/{id}/status")
    public AjaxResult changeTemplateStatus(@PathVariable Long id, @RequestBody InspActionRequest body,
                                           @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        String targetStatus = body == null ? null : body.getTargetStatus();
        idem.run("INSP_TEMPLATE_STATUS", key, "status:" + id + ":" + targetStatus,
                () -> libraryService.changeTemplateStatus(id, targetStatus));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检标准删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/templates/{id}")
    public AjaxResult deleteTemplate(@PathVariable Long id,
                                     @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_TEMPLATE_DELETE", key, "delete:" + id, () -> libraryService.deleteTemplate(id));
        return AjaxResult.success();
    }

    // ---------- 对象配置 ----------
    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_LIST + "')")
    @GetMapping("/object-configs")
    public TableDataInfo pageObjectConfigs(@RequestParam(required = false) Integer pageNum,
                                           @RequestParam(required = false) Integer pageSize,
                                           @RequestParam(required = false) String businessDomain,
                                           @RequestParam(required = false) String itemUsage,
                                           @RequestParam(required = false) String objectType,
                                           @RequestParam(required = false) String keyword) {
        return getDataTable(libraryService.pageObjectConfigs(pageNum, pageSize, businessDomain, itemUsage, objectType, keyword));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_LIST + "')")
    @GetMapping("/object-configs/{id}")
    public AjaxResult objectConfigDetail(@PathVariable Long id) {
        return AjaxResult.success(libraryService.objectConfigDetail(id));
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检对象配置新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/object-configs")
    public AjaxResult createObjectConfig(@RequestBody InspObjectConfig body,
                                         @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        Long id = idem.execute("INSP_OBJ_CFG_CREATE", key, body, () -> libraryService.createObjectConfig(body).getId());
        return AjaxResult.success(id);
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检对象配置修改", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/object-configs/{id}")
    public AjaxResult updateObjectConfig(@PathVariable Long id, @RequestBody InspObjectConfig body,
                                         @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_OBJ_CFG_UPDATE", key, body, () -> libraryService.updateObjectConfig(id, body));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检对象配置删除", businessType = BusinessType.DELETE)
    @RepeatSubmit
    @DeleteMapping("/object-configs/{id}")
    public AjaxResult deleteObjectConfig(@PathVariable Long id,
                                         @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_OBJ_CFG_DELETE", key, "delete:" + id, () -> libraryService.deleteObjectConfig(id));
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + InspPermissions.LIBRARY_EDIT + "')")
    @Log(title = "巡检对象配置项目维护", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/object-configs/{id}/items")
    public AjaxResult replaceObjectItems(@PathVariable Long id, @RequestBody List<InspObjectItem> body,
                                         @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        idem.run("INSP_OBJ_CFG_ITEMS", key, body, () -> libraryService.replaceObjectItems(id, body));
        return AjaxResult.success();
    }
}
