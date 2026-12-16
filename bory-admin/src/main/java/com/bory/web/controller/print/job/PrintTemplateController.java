package com.bory.web.controller.print.job;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.print.domain.PrintTemplate;
import com.bory.print.service.IPrintTemplateService;

/**
 * 打印模板 控制器
 *
 * <p>受控文件流转：新增/修改/删除只作用于草稿，批准后冻结，改版走「复制新版本」。</p>
 *
 * @author bory
 */
@RestController
@RequestMapping("/print/template")
public class PrintTemplateController extends BaseController
{
    @Autowired
    private IPrintTemplateService printTemplateService;

    /**
     * 查询打印模板列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('print:template:list')")
    @GetMapping("/list")
    public TableDataInfo list(PrintTemplate query)
    {
        return getDataTable(printTemplateService.selectTemplatePage(startPage(), query));
    }

    /**
     * 获取模板详情
     */
    @PreAuthorize("@ss.hasPermi('print:template:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(printTemplateService.selectTemplateById(id));
    }

    /**
     * 获取当前生效（已批准）的模板
     */
    @PreAuthorize("@ss.hasPermi('print:template:query')")
    @GetMapping("/active/{templateCode}")
    public AjaxResult getActive(@PathVariable String templateCode)
    {
        return success(printTemplateService.selectActiveTemplate(templateCode));
    }

    /**
     * 新增草稿
     */
    @PreAuthorize("@ss.hasPermi('print:template:add')")
    @Log(title = "打印模板", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "打印模板正在保存，请勿重复提交")
    @PostMapping
    public AjaxResult add(@RequestBody PrintTemplate template)
    {
        return toAjax(printTemplateService.createDraft(template));
    }

    /**
     * 修改草稿
     */
    @PreAuthorize("@ss.hasPermi('print:template:edit')")
    @Log(title = "打印模板", businessType = BusinessType.UPDATE)
    @RepeatSubmit(interval = 5000, message = "打印模板正在保存，请勿重复提交")
    @PutMapping
    public AjaxResult edit(@RequestBody PrintTemplate template)
    {
        return toAjax(printTemplateService.updateDraft(template));
    }

    /**
     * 删除草稿
     */
    @PreAuthorize("@ss.hasPermi('print:template:remove')")
    @Log(title = "打印模板", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(printTemplateService.deleteDraft(ids));
    }

    /**
     * 批准草稿（同编码旧批准版自动作废）
     */
    @PreAuthorize("@ss.hasPermi('print:template:approve')")
    @Log(title = "打印模板批准", businessType = BusinessType.UPDATE)
    @PutMapping("/approve/{id}")
    public AjaxResult approve(@PathVariable Long id)
    {
        return toAjax(printTemplateService.approve(id));
    }

    /**
     * 以指定版本为底稿复制新草稿
     */
    @PreAuthorize("@ss.hasPermi('print:template:add')")
    @Log(title = "打印模板升版", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "正在复制版本，请勿重复提交")
    @PostMapping("/copy/{id}")
    public AjaxResult copy(@PathVariable Long id)
    {
        return success(printTemplateService.copyVersion(id));
    }
}
