package com.bory.web.controller.tooling.lifecycle;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.eam.mold.domain.dto.FinishUsageDTO;
import com.bory.eam.mold.domain.dto.MoldUsageQuery;
import com.bory.eam.mold.domain.dto.StartUsageDTO;
import com.bory.eam.mold.service.IMoldUsageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 模具生产使用Controller（design §5.1 / §5.2 / §7.2）
 * <p>
 * 上模/下模唯一入口：本层只做权限、入参校验与透传，不注入任何 Mapper；
 * 行锁、双口径结算、台账、寿命/状态机全部在 IMoldUsageService。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/tooling/usage")
public class MoldUsageController extends BaseController
{
    @Autowired
    private IMoldUsageService moldUsageService;

    /**
     * 使用记录分页（单号模糊，模具/类型/状态/工单精确）
     */
    @PreAuthorize("@ss.hasPermi('tooling:usage:list')")
    @GetMapping("/list")
    public TableDataInfo list(MoldUsageQuery query)
    {
        return getDataTable(moldUsageService.selectUsagePage(startPage(), query));
    }

    /**
     * 上模登记（唯一入口，并发安全）
     */
    @PreAuthorize("@ss.hasPermi('tooling:usage:start')")
    @Log(title = "模具上模", businessType = BusinessType.INSERT)
    @PostMapping("/start")
    public AjaxResult start(@Validated @RequestBody StartUsageDTO dto)
    {
        return success(moldUsageService.startUsage(dto, getUsername()));
    }

    /**
     * 使用记录详情（USING 且产量计量时 autoOutputQty 为实时预览，供下模弹窗展示）
     */
    @PreAuthorize("@ss.hasPermi('tooling:usage:list')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(moldUsageService.selectUsageById(id));
    }

    /**
     * 下模结算（唯一入口，重复下模幂等返回同一结算结果）
     */
    @PreAuthorize("@ss.hasPermi('tooling:usage:finish')")
    @Log(title = "模具下模", businessType = BusinessType.UPDATE)
    @PostMapping("/finish")
    public AjaxResult finish(@Validated @RequestBody FinishUsageDTO dto)
    {
        return success(moldUsageService.finishUsage(dto, getUsername()));
    }
}
