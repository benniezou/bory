package com.bory.web.controller.gad.vendor;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.gad.vendor.constants.VendorCategoryPermissions;
import com.bory.gad.vendor.dto.VendorCategoryCreateRequest;
import com.bory.gad.vendor.dto.VendorCategoryMoveRequest;
import com.bory.gad.vendor.dto.VendorCategoryStatusRequest;
import com.bory.gad.vendor.dto.VendorCategoryUpdateRequest;
import com.bory.gad.vendor.service.IVendorCategoryCommandService;
import com.bory.gad.vendor.service.IVendorCategoryQueryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 服务商分类接口（.8.8 只读 → .8.9 补齐写操作）。
 *
 * <p>独立基路径 `/gad/base/provider-category`，不挂在 `/gad/base/provider/{id}` 下面：
 * 后者已有 `/{id}` 与 `/{id}/locations`，再加 `/category/tree` 会和 `{id}` 抢匹配，
 * 表现为「偶发 400 无法把 category 转成 Long」。
 *
 * <p>授权分两层：`@PreAuthorize` 只挡「有没有这个权限码」；归属与数据范围
 * （集团级要 `:group` 位、公司级要在数据权限内）由 Service 的
 * `VendorCategoryPermissionChecker` 判断——Controller 里拿不到分类归属，
 * 在注解里写数据范围判断只会写成「所有人可写」。
 */
@RestController
@RequestMapping("/gad/base/provider-category")
public class VendorCategoryController extends BaseController {

    private final IVendorCategoryQueryService queryService;

    private final IVendorCategoryCommandService commandService;

    public VendorCategoryController(IVendorCategoryQueryService queryService,
                                                IVendorCategoryCommandService commandService) {
        this.queryService = queryService;
        this.commandService = commandService;
    }

    // ------------------------------------------------------------ 查询

    /** 分类树。onlyEnabled=true 用于「选分类」，false 用于管理视图。 */
    @PreAuthorize("@ss.hasPermi('" + VendorCategoryPermissions.QUERY + "')")
    @GetMapping("/tree")
    public AjaxResult tree(@RequestParam("companyId") Long companyId,
                           @RequestParam(value = "onlyEnabled", defaultValue = "false") boolean onlyEnabled) {
        return AjaxResult.success(queryService.listTree(companyId, onlyEnabled));
    }

    /** 扁平列表（表格视图，带层级与路径）。 */
    @PreAuthorize("@ss.hasPermi('" + VendorCategoryPermissions.QUERY + "')")
    @GetMapping("/list")
    public AjaxResult list(@RequestParam("companyId") Long companyId,
                           @RequestParam(value = "onlyEnabled", defaultValue = "false") boolean onlyEnabled) {
        return AjaxResult.success(queryService.listFlat(companyId, onlyEnabled));
    }

    @PreAuthorize("@ss.hasPermi('" + VendorCategoryPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult get(@PathVariable("id") Long id,
                          @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.getVisible(companyId, id));
    }

    /** 停用/删除前的检查结果：只看不锁，真正停用时必须重新检查。 */
    @PreAuthorize("@ss.hasPermi('" + VendorCategoryPermissions.QUERY + "')")
    @GetMapping("/{id}/references")
    public AjaxResult references(@PathVariable("id") Long id,
                                 @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.getReferences(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VendorCategoryPermissions.QUERY + "')")
    @GetMapping("/{id}/history")
    public AjaxResult history(@PathVariable("id") Long id,
                              @RequestParam("companyId") Long companyId,
                              @RequestParam(value = "limit", defaultValue = "20") Integer limit) {
        return AjaxResult.success(queryService.listHistory(companyId, id, limit));
    }

    // ------------------------------------------------------------ 写操作

    @PreAuthorize("@ss.hasPermi('" + VendorCategoryPermissions.ADD + "')")
    @Log(title = "行政服务商分类", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping
    public AjaxResult create(@RequestBody VendorCategoryCreateRequest request) {
        return AjaxResult.success(commandService.create(request));
    }

    @PreAuthorize("@ss.hasPermi('" + VendorCategoryPermissions.EDIT + "')")
    @Log(title = "行政服务商分类", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PutMapping("/{id}")
    public AjaxResult update(@PathVariable("id") Long id,
                             @RequestBody VendorCategoryUpdateRequest request) {
        commandService.update(id, request);
        return AjaxResult.success();
    }

    /** 移动是独立动作：它会重写整棵子树的路径，不能和改名字混在一个接口里。 */
    @PreAuthorize("@ss.hasPermi('" + VendorCategoryPermissions.EDIT + "')")
    @Log(title = "行政服务商分类", businessType = BusinessType.UPDATE)
    @RepeatSubmit
    @PostMapping("/{id}/move")
    public AjaxResult move(@PathVariable("id") Long id,
                           @RequestBody VendorCategoryMoveRequest request) {
        commandService.move(id, request);
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VendorCategoryPermissions.ENABLE + "')")
    @Log(title = "行政服务商分类", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/enable")
    public AjaxResult enable(@PathVariable("id") Long id,
                             @RequestBody VendorCategoryStatusRequest request) {
        commandService.enable(id, request == null ? null : request.getVersion(),
                request == null ? null : request.getReason());
        return AjaxResult.success();
    }

    @PreAuthorize("@ss.hasPermi('" + VendorCategoryPermissions.DISABLE + "')")
    @Log(title = "行政服务商分类", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/disable")
    public AjaxResult disable(@PathVariable("id") Long id,
                              @RequestBody VendorCategoryStatusRequest request) {
        commandService.disable(id, request == null ? null : request.getVersion(),
                request == null ? null : request.getReason());
        return AjaxResult.success();
    }

    /**
     * 逻辑删除。
     *
     * <p>版本号放 query 参数而不是 body：DELETE 带 body 在部分网关/客户端会被丢弃，
     * 丢掉版本号就直接退化成「无版本删除」。
     */
    @PreAuthorize("@ss.hasPermi('" + VendorCategoryPermissions.DELETE + "')")
    @Log(title = "行政服务商分类", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable("id") Long id,
                             @RequestParam("version") Integer version,
                             @RequestParam(value = "reason", required = false) String reason) {
        commandService.delete(id, version, reason);
        return AjaxResult.success();
    }
}
