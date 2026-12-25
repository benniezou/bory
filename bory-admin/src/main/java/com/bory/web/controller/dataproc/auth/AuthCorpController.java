package com.bory.web.controller.dataproc.auth;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.enums.LimitType;
import com.bory.dataproc.domain.AuthCorp;
import com.bory.dataproc.service.IAuthCorpService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.system.service.IUserService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import jakarta.validation.Valid;

/**
 * 公司信息Controller
 * <p>
 * 提供公司信息的 RESTful API 接口，包括：
 * - 分页列表查询（GET /auth/api/corp/list）
 * - 详情查询（GET /auth/api/corp/{id}）
 * - 新增（POST /auth/api/corp）
 * - 修改（PUT /auth/api/corp）
 * - 删除（DELETE /auth/api/corp/{ids}）
 * - 导出（POST /auth/api/corp/export）
 * - 选择器（GET /auth/api/corp/options）
 * </p>
 * 
 * @author bory
 * @date 2026-09-18
 */
@RestController
@RequestMapping("/auth/api/corp")
public class AuthCorpController extends BaseController
{
    /** 公司信息Service */
    @Autowired
    private IAuthCorpService apiCorpService;

    /** 用户服务，用于列表查询时按ID填充创建人/更新人名称 */
    @Autowired
    private IUserService userService;

    /**
     * 查询公司信息列表（分页）
     * 分页后只对本页记录填充创建人/更新人名称，避免为不展示的行查用户
     */
    @PreAuthorize("@ss.hasPermi('auth:corp:list')")
    @GetMapping("/list")
    public TableDataInfo list(AuthCorp corp)
    {
        IPage<AuthCorp> page = apiCorpService.selectApiCorpPage(startPage(), corp);
        fillUserNames(page.getRecords());
        return getDataTable(page);
    }

    /** 批量填充创建人/更新人名称（AuthCorp 无 BaseEntity 父类，不走 UserInfoHelper） */
    private void fillUserNames(List<AuthCorp> list)
    {
        Map<Long, String> nameCache = new HashMap<>();
        for (AuthCorp corp : list)
        {
            corp.setCreateByName(userName(corp.getCreateBy(), nameCache));
            corp.setUpdateByName(userName(corp.getUpdateBy(), nameCache));
        }
    }

    private String userName(Long userId, Map<Long, String> cache)
    {
        if (userId == null)
        {
            return null;
        }
        if (!cache.containsKey(userId))
        {
            User user = userService.selectUserById(userId);
            cache.put(userId, user != null ? user.getUserName() : null);
        }
        return cache.get(userId);
    }

    /**
     * 导出公司信息列表为 Excel 文件
     */
    @PreAuthorize("@ss.hasPermi('auth:corp:export')")
    @Log(title = "公司信息", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, AuthCorp corp)
    {
        List<AuthCorp> list = apiCorpService.selectApiCorpPage(startExport(), corp).getRecords();
        checkExportRows(list, "公司信息数据");
        ExcelUtil<AuthCorp> util = new ExcelUtil<AuthCorp>(AuthCorp.class);
        util.exportExcel(response, list, "公司信息数据");
    }

    /**
     * 获取公司信息详细信息
     */
    @PreAuthorize("@ss.hasPermi('auth:corp:query')")
    @GetMapping(value = "/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        return success(apiCorpService.selectApiCorpById(id));
    }

    /**
     * 新增公司信息
     */
    @PreAuthorize("@ss.hasPermi('auth:corp:add')")
    @Log(title = "公司信息", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody AuthCorp corp)
    {
        return toAjax(apiCorpService.insertApiCorp(corp));
    }

    /**
     * 修改公司信息
     */
    @PreAuthorize("@ss.hasPermi('auth:corp:edit')")
    @Log(title = "公司信息", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody AuthCorp corp)
    {
        return toAjax(apiCorpService.updateApiCorp(corp));
    }

    /**
     * 删除公司信息
     */
    @PreAuthorize("@ss.hasPermi('auth:corp:remove')")
    @Log(title = "公司信息", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(apiCorpService.deleteApiCorpByIds(ids));
    }

    /**
     * 获取公司信息选择器列表（用于前端下拉选择）
     */
    @PreAuthorize("@ss.hasPermi('auth:corp:list')")
    @GetMapping("/options")
    public AjaxResult options()
    {
        return success(apiCorpService.selectApiCorpOptions());
    }
}
