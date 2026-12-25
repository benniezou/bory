package com.bory.web.controller.dataproc.auth;

import com.bory.common.annotation.RateLimiter;
import com.bory.common.enums.LimitType;
import com.bory.dataproc.domain.AuthParam;
import com.bory.dataproc.service.IAuthParamService;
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
 * 接口参数Controller
 * <p>
 * 提供接口参数的 RESTful API 接口，包括：
 * - 分页列表查询（GET /auth/api/param/list）
 * - 详情查询（GET /auth/api/param/{id}）
 * - 新增（POST /auth/api/param）
 * - 修改（PUT /auth/api/param）
 * - 删除（DELETE /auth/api/param/{ids}）
 * - 导出（POST /auth/api/param/export）
 * </p>
 * 
 * @author bory
 * @date 2026-09-18
 */
@RestController
@RequestMapping("/auth/api/param")
public class AuthParamController extends BaseController
{
    /** 接口参数Service */
    @Autowired
    private IAuthParamService apiParamService;

    /**
     * 查询接口参数列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('auth:param:list')")
    @GetMapping("/list")
    public TableDataInfo list(AuthParam apiParam)
    {
        return getDataTable(apiParamService.selectApiParamPage(startPage(), apiParam));
    }

    /**
     * 导出接口参数列表为 Excel 文件
     */
    @PreAuthorize("@ss.hasPermi('auth:param:export')")
    @Log(title = "接口参数", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, AuthParam apiParam)
    {
        List<AuthParam> list = apiParamService.selectApiParamPage(startExport(), apiParam).getRecords();
        checkExportRows(list, "接口参数数据");
        ExcelUtil<AuthParam> util = new ExcelUtil<AuthParam>(AuthParam.class);
        util.exportExcel(response, list, "接口参数数据");
    }

    /**
     * 获取接口参数详细信息
     */
    @PreAuthorize("@ss.hasPermi('auth:param:query')")
    @GetMapping(value = "/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        return success(apiParamService.selectApiParamById(id));
    }

    /**
     * 新增接口参数
     */
    @PreAuthorize("@ss.hasPermi('auth:param:add')")
    @Log(title = "接口参数", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody AuthParam apiParam)
    {
        return toAjax(apiParamService.insertApiParam(apiParam));
    }

    /**
     * 修改接口参数
     */
    @PreAuthorize("@ss.hasPermi('auth:param:edit')")
    @Log(title = "接口参数", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody AuthParam apiParam)
    {
        return toAjax(apiParamService.updateApiParam(apiParam));
    }

    /**
     * 删除接口参数
     */
    @PreAuthorize("@ss.hasPermi('auth:param:remove')")
    @Log(title = "接口参数", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(apiParamService.deleteApiParamByIds(ids));
    }
}
