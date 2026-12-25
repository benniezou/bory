package com.bory.web.controller.dataproc.auth;

import com.bory.common.annotation.RateLimiter;
import com.bory.common.enums.LimitType;
import com.bory.dataproc.domain.AuthDefinition;
import com.bory.dataproc.service.IAuthDefinitionService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.poi.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import jakarta.validation.Valid;

/**
 * 接口定义Controller
 * <p>
 * 提供接口定义的 RESTful API 接口，包括：
 * - 分页列表查询（GET /auth/api/definition/list）
 * - 详情查询（GET /auth/api/definition/{id}）
 * - 新增（POST /auth/api/definition）
 * - 修改（PUT /auth/api/definition）
 * - 删除（DELETE /auth/api/definition/{ids}）
 * - 导出（POST /auth/api/definition/export）
 * - 选择器（GET /auth/api/definition/options）
 * </p>
 * 
 * @author bory
 * @date 2026-09-18
 */
@RestController
@RequestMapping("/auth/api/definition")
public class AuthDefinitionController extends BaseController
{
    /** 接口定义Service */
    @Autowired
    private IAuthDefinitionService definitionService;

    /**
     * 查询接口定义列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('auth:definition:list')")
    @GetMapping("/list")
    public TableDataInfo list(AuthDefinition definition)
    {
        return getDataTable(definitionService.selectDefinitionPage(startPage(), definition));
    }

    /**
     * 导出接口定义列表为 Excel 文件
     */
    @PreAuthorize("@ss.hasPermi('auth:definition:export')")
    @Log(title = "接口定义", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, AuthDefinition definition)
    {
        List<AuthDefinition> list = definitionService.selectDefinitionPage(startExport(), definition).getRecords();
        checkExportRows(list, "接口定义数据");
        ExcelUtil<AuthDefinition> util = new ExcelUtil<AuthDefinition>(AuthDefinition.class);
        util.exportExcel(response, list, "接口定义数据");
    }

    /**
     * 获取接口定义详细信息（含关联的参数列表和应用信息）
     */
    @PreAuthorize("@ss.hasPermi('auth:definition:query')")
    @GetMapping(value = "/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        return success(definitionService.selectDefinitionById(id));
    }

    /**
     * 新增接口定义（同步保存关联的参数列表）
     */
    @PreAuthorize("@ss.hasPermi('auth:definition:add')")
    @Log(title = "接口定义", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody AuthDefinition definition)
    {
        return toAjax(definitionService.insertDefinition(definition));
    }

    /**
     * 修改接口定义（先删旧参数再插新参数）
     */
    @PreAuthorize("@ss.hasPermi('auth:definition:edit')")
    @Log(title = "接口定义", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody AuthDefinition definition)
    {
        return toAjax(definitionService.updateDefinition(definition));
    }

    /**
     * 删除接口定义（级联删除关联的参数）
     */
    @PreAuthorize("@ss.hasPermi('auth:definition:remove')")
    @Log(title = "接口定义", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(definitionService.deleteDefinitionByIds(ids));
    }

    /**
     * 获取接口定义选择器列表（用于前端下拉选择）
     */
    @PreAuthorize("@ss.hasPermi('auth:definition:list')")
    @GetMapping("/options")
    public AjaxResult options(AuthDefinition definition)
    {
        return success(definitionService.selectDefinitionOptions(definition));
    }
}