package com.bory.web.controller.tooling.lifecycle;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.mes.mold.domain.dto.AdjustLifeDTO;
import com.bory.mes.mold.domain.dto.ChangeDesignLifeDTO;
import com.bory.mes.mold.domain.dto.MoldLifeRecordQuery;
import com.bory.mes.mold.domain.dto.MoldWarningQuery;
import com.bory.mes.mold.service.IMoldLifeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 模具寿命Controller（design §7.3）
 * <p>
 * 本层只做权限、分页与入参透传；调整/设计寿命修改/放行/预警刷新的
 * 锁序、台账、状态机全部在 IMoldLifeService。超寿命放行端点位于
 * MoldController（设计 §7.1 的 /tooling/mold/{id}/life-release）。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/tooling/life")
public class MoldLifeController extends BaseController
{
    @Autowired
    private IMoldLifeService moldLifeService;

    /**
     * 寿命台账分页（模具/变动类型/时间，按 create_time 倒序）
     */
    @PreAuthorize("@ss.hasPermi('tooling:life:list')")
    @GetMapping("/records")
    public TableDataInfo records(MoldLifeRecordQuery query)
    {
        return getDataTable(moldLifeService.selectRecordPage(startPage(), query));
    }

    /**
     * 人工调整累计寿命（change_qty 可正可负，原因必填，不自动解锁）
     */
    @PreAuthorize("@ss.hasPermi('tooling:life:adjust')")
    @Log(title = "模具寿命调整", businessType = BusinessType.UPDATE)
    @PostMapping("/adjust")
    public AjaxResult adjust(@Validated @RequestBody AdjustLifeDTO dto)
    {
        return success(moldLifeService.adjustLife(dto, getUsername()));
    }

    /**
     * 修改设计寿命（重算剩余/比例/提醒值/等级，写状态日志留痕，不改变状态）
     */
    @PreAuthorize("@ss.hasPermi('tooling:life:adjust')")
    @Log(title = "模具设计寿命修改", businessType = BusinessType.UPDATE)
    @PostMapping("/design-life")
    public AjaxResult designLife(@Validated @RequestBody ChangeDesignLifeDTO dto)
    {
        return success(moldLifeService.changeDesignLife(dto, getUsername()));
    }

    /**
     * 寿命预警列表（默认 CRITICAL → ALARM → WARNING，等级内按比例降序）
     */
    @PreAuthorize("@ss.hasPermi('tooling:life:warning')")
    @GetMapping("/warnings")
    public TableDataInfo warnings(MoldWarningQuery query)
    {
        return getDataTable(moldLifeService.selectWarningPage(startPage(), query));
    }
}
