package com.bory.web.controller.site;

import java.util.List;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.gad.site.domain.dto.SiteFormDTO;
import com.bory.gad.site.domain.dto.SiteMoveDTO;
import com.bory.gad.site.domain.dto.SiteStatusDTO;
import com.bory.gad.site.domain.dto.SiteUsageDTO;
import com.bory.gad.site.domain.vo.SiteExcelVO;
import com.bory.gad.site.service.ISiteService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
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
import org.springframework.web.multipart.MultipartFile;

/**
 * 地点库Controller
 * <p>
 * 提供地点树维护的 RESTful API，包括：
 * - 地点树查询（GET /site/tree，keyword/usageCode/status 过滤）
 * - 地点详情（GET /site/{id}，含用途配置）
 * - 新增（POST /site，物化路径由服务端回填）
 * - 修改（PUT /site/{id}，编码不可变更）
 * - 树节点移动（POST /site/move，整棵子树路径重算）
 * - 启停（POST /site/{id}/status，父子守卫）
 * - 删除（DELETE /site/{id}，存在下级时拒绝）
 * - 用途配置（GET/PUT /site/{siteId}/usages，一地一主用途）
 * - 变更审计日志（GET /site/{siteId}/logs，只追加不可变）
 * - 统一选择器（GET /site/selectable，供仓库/设备/生产/消防/办公模块复用）
 * - Excel 导出（POST /site/export，带上树过滤条件）
 * - Excel 导入与模板（POST /site/importData、GET /site/importTemplate，以地点编码为业务键）
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@RestController
@RequestMapping("/site")
public class SiteController extends BaseController
{
    @Autowired
    private ISiteService siteService;

    /**
     * 查询地点树（命中过滤条件的节点保留全部祖先，保证树路径完整）
     */
    @PreAuthorize("@ss.hasPermi('site:info:list')")
    @GetMapping("/tree")
    public AjaxResult tree(@RequestParam(required = false) String keyword,
                           @RequestParam(required = false) String usageCode,
                           @RequestParam(required = false) String status,
                           @RequestParam(required = false) String domainCode,
                           @RequestParam(required = false) String locationType)
    {
        return success(siteService.selectSiteTree(keyword, usageCode, status, domainCode, locationType));
    }

    /**
     * 地点 V2 元数据（领域、用途、物理类型及约束，前后端单一事实源）
     */
    @PreAuthorize("@ss.hasPermi('site:info:list')")
    @GetMapping("/meta")
    public AjaxResult meta()
    {
        return success(siteService.selectSiteMeta());
    }

    /**
     * 五大领域顶级根汇总（节点数与启停统计）
     */
    @PreAuthorize("@ss.hasPermi('site:info:list')")
    @GetMapping("/domains")
    public AjaxResult domains()
    {
        return success(siteService.selectDomainSummaries());
    }

    /**
     * 统一地点选择器：按用途、领域、物理类型、启用状态、关键字与父节点过滤；
     * mes:esop:match:query / mes:esop:rule:list 为 ESOP 匹配页（FE-03）与规则表单（FE-02）只读选择器别名
     */
    @PreAuthorize("@ss.hasPermi('site:info:list') or @ss.hasPermi('mes:esop:match:query') or @ss.hasPermi('mes:esop:rule:list')")
    @GetMapping("/selectable")
    public AjaxResult selectable(@RequestParam(required = false) String usageCode,
                                 @RequestParam(defaultValue = "true") Boolean onlyEnabled,
                                 @RequestParam(required = false) String keyword,
                                 @RequestParam(required = false) Long parentId,
                                 @RequestParam(required = false) String domainCode,
                                 @RequestParam(required = false) List<String> locationTypes,
                                 @RequestParam(defaultValue = "true") Boolean excludeRoots)
    {
        return success(siteService.selectSelectableSites(
                usageCode, onlyEnabled, keyword, parentId, domainCode, locationTypes, excludeRoots));
    }

    /**
     * 按 ID 回显单个地点（选择器回显用，不要求 is_selectable=1）
     */
    @PreAuthorize("@ss.hasPermi('site:info:list')")
    @GetMapping("/selectable/{id:\\d+}")
    public AjaxResult selectableById(@PathVariable Long id)
    {
        return success(siteService.selectSelectableSite(id));
    }

    /**
     * 查询地点结构化业务引用（删除/停用拦截依据）
     */
    @PreAuthorize("@ss.hasPermi('site:info:query')")
    @GetMapping("/{id:\\d+}/references")
    public AjaxResult references(@PathVariable Long id)
    {
        return success(siteService.selectSiteReferences(id));
    }

    /**
     * 导出地点档案（与树接口同口径过滤，导出为树先序扁平表；上级关系用上级编码表达）
     */
    @PreAuthorize("@ss.hasPermi('site:info:export')")
    @Log(title = "地点档案", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response,
                       @RequestParam(required = false) String keyword,
                       @RequestParam(required = false) String usageCode,
                       @RequestParam(required = false) String status,
                       @RequestParam(required = false) String domainCode,
                       @RequestParam(required = false) String locationType)
    {
        List<SiteExcelVO> list = siteService.selectSiteExportList(
                keyword, usageCode, status, domainCode, locationType);
        checkExportRows(list, "地点档案");
        ExcelUtil<SiteExcelVO> util = new ExcelUtil<>(SiteExcelVO.class);
        util.exportExcel(response, list, "地点档案");
    }

    /**
     * 导入地点档案（按地点编码新增或覆盖更新，逐行事务；返回新增/更新/失败汇总）
     */
    @PreAuthorize("@ss.hasPermi('site:info:import')")
    @Log(title = "地点档案", businessType = BusinessType.IMPORT)
    @PostMapping("/importData")
    public AjaxResult importData(MultipartFile file, boolean updateSupport) throws Exception
    {
        ExcelUtil<SiteExcelVO> util = new ExcelUtil<>(SiteExcelVO.class);
        List<SiteExcelVO> list = util.importExcel(file.getInputStream());
        return success(siteService.importSite(list, updateSupport));
    }

    /**
     * 下载地点档案导入模板
     */
    @PreAuthorize("@ss.hasPermi('site:info:import')")
    @PostMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response)
    {
        ExcelUtil<SiteExcelVO> util = new ExcelUtil<>(SiteExcelVO.class);
        util.importTemplateExcel(response, "地点档案");
    }

    /**
     * 获取地点详情（含用途配置）
     *
     * 路径变量限定为纯数字：否则 GET /site/list 这类「集合路径」会被 /{id} 捕获，
     * 变成「参数 id 要求 java.lang.Long」的 500，而不是「接口不存在」的 404（DEF-009）。
     */
    @PreAuthorize("@ss.hasPermi('site:info:query')")
    @GetMapping("/{id:\\d+}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(siteService.selectSiteDetail(id));
    }

    /**
     * 新增地点
     */
    @PreAuthorize("@ss.hasPermi('site:info:add')")
    @Log(title = "地点档案", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody SiteFormDTO dto)
    {
        return success(siteService.insertSite(dto));
    }

    /**
     * 修改地点（编码不可变更；状态变更走与启停接口一致的父子守卫）
     *
     * 与 getInfo 同样限定纯数字：若这里仍是裸 /{id}，GET /site/list 会因「路径能匹配、方法不支持」
     * 被判成 405，而不是「接口不存在」的 404。
     */
    @PreAuthorize("@ss.hasPermi('site:info:edit')")
    @Log(title = "地点档案", businessType = BusinessType.UPDATE)
    @PutMapping("/{id:\\d+}")
    public AjaxResult edit(@PathVariable Long id, @Valid @RequestBody SiteFormDTO dto)
    {
        siteService.updateSite(id, dto);
        return success();
    }

    /**
     * 移动地点树节点（重算当前节点及全部子孙的物化路径与层级）
     */
    @PreAuthorize("@ss.hasPermi('site:info:edit')")
    @Log(title = "地点档案", businessType = BusinessType.UPDATE)
    @PostMapping("/move")
    public AjaxResult move(@Valid @RequestBody SiteMoveDTO dto)
    {
        siteService.moveSiteNode(dto);
        return success();
    }

    /**
     * 启用/停用地点
     */
    @PreAuthorize("@ss.hasPermi('site:info:edit')")
    @Log(title = "地点档案", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable Long id, @Valid @RequestBody SiteStatusDTO dto)
    {
        siteService.changeSiteStatus(id, dto.getStatus(), dto.getReason());
        return success();
    }

    /**
     * 删除地点（存在下级节点时拒绝；用途配置一并逻辑删除）
     */
    @PreAuthorize("@ss.hasPermi('site:info:remove')")
    @Log(title = "地点档案", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id:\\d+}")
    public AjaxResult remove(@PathVariable Long id,
                             @RequestParam(required = false) String reason)
    {
        siteService.deleteSite(id, reason);
        return success();
    }

    /**
     * 查询地点用途配置
     */
    @PreAuthorize("@ss.hasPermi('site:info:query')")
    @GetMapping("/{siteId}/usages")
    public AjaxResult listUsages(@PathVariable Long siteId)
    {
        return success(siteService.selectSiteUsages(siteId));
    }

    /**
     * 保存地点用途配置（整体重建，必须且只能有一个主要用途）
     */
    @PreAuthorize("@ss.hasPermi('site:info:edit')")
    @Log(title = "地点用途", businessType = BusinessType.UPDATE)
    @PutMapping("/{siteId}/usages")
    public AjaxResult saveUsages(@PathVariable Long siteId,
                                 @Valid @RequestBody List<SiteUsageDTO> usages)
    {
        siteService.saveSiteUsages(siteId, usages);
        return success();
    }

    /**
     * 分页查询地点变更审计日志（只追加、不可修改、不可删除）
     */
    @PreAuthorize("@ss.hasPermi('site:info:query')")
    @GetMapping("/{siteId}/logs")
    public TableDataInfo listLogs(@PathVariable Long siteId)
    {
        return getDataTable(siteService.selectSiteChangeLogs(siteId, startPage()));
    }
}
