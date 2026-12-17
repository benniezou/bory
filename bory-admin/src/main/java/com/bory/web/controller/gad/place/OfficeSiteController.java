package com.bory.web.controller.gad.place;

import com.bory.gad.site.office.dto.OfficeSiteActionRequest;
import com.bory.gad.site.office.dto.OfficeSiteCreateRequest;
import com.bory.gad.site.office.dto.OfficeSiteUpdateRequest;
import com.bory.gad.site.office.service.IOfficeSiteService;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 办公场所档案接口。
 *
 * <p>路径与权限按真实工程口径：
 * <ul>
 *   <li>路径：/gad/base/place，与权限段 gad:base:place 对齐；</li>
 *   <li>权限：list / query / add / edit / disable / close，启用复用 edit；</li>
 *   <li>分页：直接返回 RuoYi TableDataInfo，与车辆模块一致。</li>
 * </ul>
 *
 * <p>companyId 一律显式传参：平台 LoginUser 是否带 companyId 尚未核实，不从 token 猜公司。
 */
@RestController
@RequestMapping("/gad/base/place")
public class OfficeSiteController extends BaseController {

    private final IOfficeSiteService officeSiteService;

    public OfficeSiteController(IOfficeSiteService officeSiteService) {
        this.officeSiteService = officeSiteService;
    }

    @PreAuthorize("@ss.hasPermi('gad:base:place:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam("companyId") Long companyId,
                              @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                              @RequestParam(value = "pageSize", defaultValue = "20") long pageSize,
                              @RequestParam(value = "keyword", required = false) String keyword,
                              @RequestParam(value = "purposeCode", required = false) String purposeCode,
                              @RequestParam(value = "status", required = false) String status,
                              @RequestParam(value = "locationId", required = false) Long locationId) {
        return getDataTable(officeSiteService.pageInCompany(companyId, pageNum, pageSize,
                keyword, purposeCode, status, locationId));
    }

    @PreAuthorize("@ss.hasPermi('gad:base:place:query')")
    @GetMapping("/{id}")
    public AjaxResult get(@PathVariable("id") Long id,
                          @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(officeSiteService.getDetailInCompany(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('gad:base:place:add')")
    @Log(title = "办公场所-新增", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult add(@RequestBody OfficeSiteCreateRequest request) {
        String id = officeSiteService.createInCompany(request);
        // RuoYi AjaxResult 同时有 success(String msg) 与 success(Object data)，
        // 直接传 String 会命中 msg 重载，data 为空；必须强转 Object。
        return AjaxResult.success((Object) id);
    }

    @PreAuthorize("@ss.hasPermi('gad:base:place:edit')")
    @Log(title = "办公场所-修改", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public AjaxResult edit(@PathVariable("id") Long id,
                           @RequestBody OfficeSiteUpdateRequest request) {
        officeSiteService.updateInCompany(id, request);
        return AjaxResult.success();
    }

    /**
     * 启用复用 edit 权限：设计文档 §8 的冻结权限清单没有单独的 activate。
     */
    @PreAuthorize("@ss.hasPermi('gad:base:place:edit')")
    @Log(title = "办公场所-启用", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/activate")
    public AjaxResult activate(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestBody(required = false) OfficeSiteActionRequest request) {
        return AjaxResult.success(officeSiteService.activateInCompany(companyId, id, request));
    }

    @PreAuthorize("@ss.hasPermi('gad:base:place:disable')")
    @Log(title = "办公场所-暂停", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/suspend")
    public AjaxResult suspend(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestBody(required = false) OfficeSiteActionRequest request) {
        return AjaxResult.success(officeSiteService.suspendInCompany(companyId, id, request));
    }

    @PreAuthorize("@ss.hasPermi('gad:base:place:close')")
    @Log(title = "办公场所-关闭", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/close")
    public AjaxResult close(@PathVariable("id") Long id,
                            @RequestParam("companyId") Long companyId,
                            @RequestBody(required = false) OfficeSiteActionRequest request) {
        return AjaxResult.success(officeSiteService.closeInCompany(companyId, id, request));
    }

    @PreAuthorize("@ss.hasPermi('gad:base:place:query')")
    @GetMapping("/{id}/histories")
    public TableDataInfo histories(@PathVariable("id") Long id,
                                   @RequestParam("companyId") Long companyId,
                                   @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                                   @RequestParam(value = "pageSize", defaultValue = "20") long pageSize) {
        return getDataTable(officeSiteService.historyInCompany(companyId, id, pageNum, pageSize));
    }

    @PreAuthorize("@ss.hasPermi('gad:base:place:query')")
    @GetMapping("/{id}/available-actions")
    public AjaxResult availableActions(@PathVariable("id") Long id,
                                       @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(officeSiteService.availableActions(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('gad:base:place:list')")
    @GetMapping("/purpose-options")
    public AjaxResult purposeOptions() {
        return AjaxResult.success(officeSiteService.purposeOptions());
    }
}
