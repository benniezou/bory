package com.bory.web.controller.dataproc.sqldev;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.dataproc.domain.DispatchSqlTemplate;
import com.bory.dataproc.service.IDispatchSqlTemplateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import jakarta.validation.Valid;

/**
 * SQL模板Controller
 *
 * @author bory
 */
@RestController
@RequestMapping("/dispatch/sqldev/template")
public class DispatchSqlTemplateController extends BaseController
{
    @Autowired
    private IDispatchSqlTemplateService sqlTemplateService;

    /**
     * 查询SQL模板列表
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:list')")
    @GetMapping("/list")
    public TableDataInfo list(DispatchSqlTemplate template)
    {
        List<DispatchSqlTemplate> list = sqlTemplateService.selectSqlTemplateList(template);
        return getPlainTable(list);
    }

    /**
     * 获取SQL模板详情
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(sqlTemplateService.selectSqlTemplateById(id));
    }

    /**
     * 新增SQL模板
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:add')")
    @Log(title = "数据开发-模板", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody DispatchSqlTemplate template)
    {
        return toAjax(sqlTemplateService.insertSqlTemplate(template));
    }

    /**
     * 修改SQL模板
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:edit')")
    @Log(title = "数据开发-模板", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody DispatchSqlTemplate template)
    {
        return toAjax(sqlTemplateService.updateSqlTemplate(template));
    }

    /**
     * 删除SQL模板
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:remove')")
    @Log(title = "数据开发-模板", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(sqlTemplateService.deleteSqlTemplateByIds(ids));
    }

    /**
     * 获取所有分类
     */
    @PreAuthorize("@ss.hasPermi('dispatch:sqldev:list')")
    @GetMapping("/categories")
    public AjaxResult categories()
    {
        return success(sqlTemplateService.selectCategories());
    }
}
