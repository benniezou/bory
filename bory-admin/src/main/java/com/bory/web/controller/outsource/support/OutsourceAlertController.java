package com.bory.web.controller.outsource.support;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.outsource.domain.OsAlertLog;
import com.bory.outsource.service.IOutsourceAlertService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 委外异常预警 Controller：本层只做权限、分页与操作人透传；巡检由 Quartz Task Bean 驱动，不暴露 REST。
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/outsource/alerts")
public class OutsourceAlertController extends BaseController
{
    @Autowired
    private IOutsourceAlertService alertService;

    /**
     * 预警分页（订单工作台抽屉）
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:query')")
    @GetMapping("/list")
    public TableDataInfo list(OsAlertLog query)
    {
        return getDataTable(alertService.selectAlertPage(startPage(), query));
    }

    /**
     * 人工处理
     */
    @PreAuthorize("@ss.hasPermi('outsource:order:edit')")
    @Log(title = "委外预警", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/handle")
    public AjaxResult handle(@PathVariable Long id)
    {
        alertService.handleAlert(id, getUsername());
        return success();
    }
}
