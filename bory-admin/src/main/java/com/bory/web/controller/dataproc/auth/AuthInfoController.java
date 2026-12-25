package com.bory.web.controller.dataproc.auth;

import com.bory.common.annotation.RateLimiter;
import com.bory.common.enums.LimitType;
import com.bory.dataproc.domain.AuthInfo;
import com.bory.dataproc.service.IAuthInfoService;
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
 * 应用信息Controller
 * <p>
 * 提供应用信息的 RESTful API 接口，包括：
 * - 分页列表查询（GET /auth/api/info/list）
 * - 详情查询（GET /auth/api/info/{id}）
 * - 新增（POST /auth/api/info）
 * - 修改（PUT /auth/api/info）
 * - 删除（DELETE /auth/api/info/{ids}）
 * - 导出（POST /auth/api/info/export）
 * - 选择器（GET /auth/api/info/options）
 * </p>
 * 
 * @author bory
 * @date 2026-09-18
 */
@RestController
@RequestMapping("/auth/api/info")
public class AuthInfoController extends BaseController
{
    /** 应用信息Service */
    @Autowired
    private IAuthInfoService apiAppService;

    /**
     * 查询应用信息列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('auth:info:list')")
    @GetMapping("/list")
    public TableDataInfo list(AuthInfo apps)
    {
        return getDataTable(apiAppService.selectApiAppPage(startPage(), apps));
    }

    /**
     * 导出应用信息列表为 Excel 文件
     */
    @PreAuthorize("@ss.hasPermi('auth:info:export')")
    @Log(title = "应用信息", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, AuthInfo apps)
    {
        List<AuthInfo> list = apiAppService.selectApiAppPage(startExport(), apps).getRecords();
        checkExportRows(list, "应用信息数据");
        ExcelUtil<AuthInfo> util = new ExcelUtil<AuthInfo>(AuthInfo.class);
        util.exportExcel(response, list, "应用信息数据");
    }

    /**
     * 获取应用信息详细信息
     */
    @PreAuthorize("@ss.hasPermi('auth:info:query')")
    @GetMapping(value = "/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        return success(apiAppService.selectApiAppById(id));
    }

    /**
     * 新增应用信息
     */
    @PreAuthorize("@ss.hasPermi('auth:info:add')")
    @Log(title = "应用信息", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody AuthInfo apps)
    {
        return toAjax(apiAppService.insertApiApp(apps));
    }

    /**
     * 修改应用信息
     */
    @PreAuthorize("@ss.hasPermi('auth:info:edit')")
    @Log(title = "应用信息", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody AuthInfo apps)
    {
        return toAjax(apiAppService.updateApiApp(apps));
    }

    /**
     * 删除应用信息（级联删除关联的接口定义和参数）
     */
    @PreAuthorize("@ss.hasPermi('auth:info:remove')")
    @Log(title = "应用信息", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(apiAppService.deleteApiAppByIds(ids));
    }

    /**
     * 获取应用信息选择器列表（用于前端下拉选择）
     */
    @PreAuthorize("@ss.hasPermi('auth:info:list')")
    @GetMapping("/options")
    public AjaxResult options(AuthInfo apps)
    {
        return success(apiAppService.selectApiAppOptions(apps));
    }
}
