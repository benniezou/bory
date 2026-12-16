package com.bory.web.controller.tooling.mold;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.mes.mold.domain.MoldTypeConfig;
import com.bory.mes.mold.service.IMoldTypeConfigService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 模具基础配置Controller
 * <p>
 * 类型配置全量只有 5 行（INJECTION/STAMPING/DIE_CASTING/OTHER_MOLD/FIXTURE），
 * 列表不分页；type-options 供档案表单选择模具类型，allowedLifeMethods 以数组输出。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/tooling")
public class MoldTypeConfigController extends BaseController
{
    @Autowired
    private IMoldTypeConfigService moldTypeConfigService;

    /**
     * 模具类型配置列表（含停用行，按排序号升序）
     */
    @PreAuthorize("@ss.hasPermi('tooling:config:list')")
    @GetMapping("/config/type/list")
    public AjaxResult list()
    {
        return success(moldTypeConfigService.selectTypeList());
    }

    /**
     * 修改模具类型配置（仅寿命方式、三级阈值、启用状态、排序与备注）
     */
    @PreAuthorize("@ss.hasPermi('tooling:config:edit')")
    @Log(title = "模具类型配置", businessType = BusinessType.UPDATE)
    @PutMapping("/config/type")
    public AjaxResult edit(@RequestBody MoldTypeConfig config)
    {
        moldTypeConfigService.updateTypeConfig(config, getUsername());
        return success();
    }

    /**
     * 启用中的模具类型下拉选项（档案/上模表单共用）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:list')")
    @GetMapping("/mold/type-options")
    public AjaxResult typeOptions()
    {
        return success(moldTypeConfigService.selectTypeOptions());
    }
}
