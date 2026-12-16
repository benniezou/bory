package com.bory.web.controller.gad.vendor;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.gad.vendor.constants.VendorPermissions;
import com.bory.gad.vendor.dto.VendorHistoryPageQuery;
import com.bory.gad.vendor.dto.VendorPageQuery;
import com.bory.gad.vendor.service.IVendorQueryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 服务商只读接口。
 *
 * <p><b>只读</b>：新建/修改（.8.5）与状态动作（.8.6）的执行入口尚未开放，
 * 因为权限码口径还在裁决（见落地说明 S-D3）。先开放查询，前端详情页与历史页
 * 才有数据可渲染，而不会因为「有个按钮不能点」被整页卡住。
 *
 * <p>路径口径 `gad/base/provider` 与前端 .1～.7 已实现的基路径一致，
 * 不采用规格稿的 `/api/gad/v1/service-providers`——两套前缀会让前端每次联调都要改一层代理。
 *
 * <p>每个接口都必须自己带 `@PreAuthorize`：`@RequestMapping` 上的类级注解不会
 * 覆盖子路径，漏一个就是匿名可读。
 */
@RestController
@RequestMapping("/gad/base/provider")
public class VendorQueryController extends BaseController {

    private final IVendorQueryService queryService;

    public VendorQueryController(IVendorQueryService queryService) {
        this.queryService = queryService;
    }

    /** 列表。companyId 必填：数据权限网关未接入时它是唯一可用的范围来源。 */
    @PreAuthorize("@ss.hasPermi('" + VendorPermissions.LIST + "')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam("companyId") Long companyId,
                              @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                              @RequestParam(value = "pageSize", defaultValue = "20") long pageSize,
                              @RequestParam(value = "providerNo", required = false) String providerNo,
                              @RequestParam(value = "providerName", required = false) String providerName,
                              @RequestParam(value = "supplierId", required = false) Long supplierId,
                              @RequestParam(value = "categoryId", required = false) Long categoryId,
                              @RequestParam(value = "status", required = false) String status) {
        VendorPageQuery query = new VendorPageQuery();
        query.setCompanyId(companyId);
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        query.setProviderNo(providerNo);
        query.setProviderName(providerName);
        query.setSupplierId(supplierId);
        query.setCategoryId(categoryId);
        query.setStatus(status);
        return getDataTable(queryService.pageInCompany(query));
    }

    @PreAuthorize("@ss.hasPermi('" + VendorPermissions.QUERY + "')")
    @GetMapping("/{id}")
    public AjaxResult get(@PathVariable("id") Long id,
                          @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.getDetailInCompany(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VendorPermissions.QUERY + "')")
    @GetMapping("/{id}/locations")
    public AjaxResult locations(@PathVariable("id") Long id,
                                @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.listLocationsInCompany(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VendorPermissions.QUERY + "')")
    @GetMapping("/{id}/attachments")
    public AjaxResult attachments(@PathVariable("id") Long id,
                                  @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.listAttachmentsInCompany(companyId, id));
    }

    @PreAuthorize("@ss.hasPermi('" + VendorPermissions.QUERY + "')")
    @GetMapping("/{id}/contracts")
    public AjaxResult contracts(@PathVariable("id") Long id,
                                @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.listContractsInCompany(companyId, id));
    }

    /** 详情页按钮的唯一来源：状态 + 权限 + 前置检查共同决定。 */
    @PreAuthorize("@ss.hasPermi('" + VendorPermissions.QUERY + "')")
    @GetMapping("/{id}/available-actions")
    public AjaxResult availableActions(@PathVariable("id") Long id,
                                       @RequestParam("companyId") Long companyId) {
        return AjaxResult.success(queryService.listAvailableActionsInCompany(companyId, id));
    }

    /** 按动作查阻止原因：ACTIVATE / SUSPEND / CLOSE 的前置条件并不相同。 */
    @PreAuthorize("@ss.hasPermi('" + VendorPermissions.QUERY + "')")
    @GetMapping("/{id}/blockers")
    public AjaxResult blockers(@PathVariable("id") Long id,
                               @RequestParam("companyId") Long companyId,
                               @RequestParam("actionCode") String actionCode) {
        return AjaxResult.success(queryService.getBlockersInCompany(companyId, id, actionCode));
    }

    @PreAuthorize("@ss.hasPermi('" + VendorPermissions.QUERY + "')")
    @GetMapping("/{id}/operation-history")
    public AjaxResult operationHistory(@PathVariable("id") Long id,
                                       @RequestParam("companyId") Long companyId,
                                       @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                                       @RequestParam(value = "pageSize", defaultValue = "20") long pageSize) {
        return AjaxResult.success(queryService.pageOperationHistory(companyId, id,
                new VendorHistoryPageQuery(pageNum, pageSize)));
    }

    @PreAuthorize("@ss.hasPermi('" + VendorPermissions.QUERY + "')")
    @GetMapping("/{id}/status-history")
    public AjaxResult statusHistory(@PathVariable("id") Long id,
                                    @RequestParam("companyId") Long companyId,
                                    @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
                                    @RequestParam(value = "pageSize", defaultValue = "20") long pageSize) {
        return AjaxResult.success(queryService.pageStatusHistory(companyId, id,
                new VendorHistoryPageQuery(pageNum, pageSize)));
    }
}
