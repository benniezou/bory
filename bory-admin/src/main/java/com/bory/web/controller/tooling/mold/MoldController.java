package com.bory.web.controller.tooling.mold;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.eam.mold.domain.dto.MoldAvailableQuery;
import com.bory.eam.mold.domain.dto.MoldEnableDTO;
import com.bory.eam.mold.domain.dto.MoldOwnershipDTO;
import com.bory.eam.mold.domain.dto.MoldQuery;
import com.bory.eam.mold.domain.dto.MoldSaveDTO;
import com.bory.eam.mold.domain.dto.MoldScrapDTO;
import com.bory.eam.mold.domain.dto.MoldSiteChangeDTO;
import com.bory.eam.mold.domain.dto.ReleaseLifeDTO;
import com.bory.eam.mold.service.IMoldLifeService;
import com.bory.eam.mold.service.IMoldService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 模具档案Controller（design §7.1）
 * <p>
 * 本层只做权限、分页与入参透传；编号唯一、寿命推算、INIT 台账、状态机
 * 全部在 IMoldService / IMoldStateService，Controller 不注入 Mapper。
 * submit/accept 是设计 §4.3 状态机在档案页的「提交验收/验收通过」补口。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@RestController
@RequestMapping("/tooling/mold")
public class MoldController extends BaseController
{
    @Autowired
    private IMoldService moldService;

    @Autowired
    private IMoldLifeService moldLifeService;

    /**
     * 模具档案分页列表（编码/名称模糊，类型/状态/所有权/预警等级精确）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:list')")
    @GetMapping("/list")
    public TableDataInfo list(MoldQuery query)
    {
        return getDataTable(moldService.selectMoldPage(startPage(), query));
    }

    /**
     * 可用模具（上模选择器）：按物料/BOM/类型过滤，
     * 排除停用、非 AVAILABLE 与已有 USING 记录的模具。
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:list')")
    @GetMapping("/available")
    public AjaxResult available(MoldAvailableQuery query)
    {
        return success(moldService.selectAvailableMolds(query));
    }

    /**
     * 模具档案详情（主档 + 适用产品/组件/附件 + 寿命台账/状态历史/位置历史）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(moldService.selectMoldDetail(id));
    }

    /**
     * 新增模具（状态 DRAFT，同事务写 INIT 寿命台账）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:add')")
    @Log(title = "模具档案", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody MoldSaveDTO dto)
    {
        return success(moldService.insertMold(dto, getUsername()));
    }

    /**
     * 编辑模具（编号不可变；所有权/位置走专用操作）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:edit')")
    @Log(title = "模具档案", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody MoldSaveDTO dto)
    {
        moldService.updateMold(dto, getUsername());
        return success();
    }

    /**
     * 删除模具（仅 DRAFT/SCRAPPED 且无 USING）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:remove')")
    @Log(title = "模具档案", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        moldService.deleteMold(id);
        return success();
    }

    /**
     * 启用/停用（只改 enabled，不动 status）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:enable')")
    @Log(title = "模具档案", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/enable")
    public AjaxResult enable(@PathVariable Long id, @Validated @RequestBody MoldEnableDTO dto)
    {
        moldService.changeEnabled(id, dto.getEnabled(), getUsername());
        return success();
    }

    /**
     * 提交验收：DRAFT → PENDING_ACCEPTANCE
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:submit')")
    @Log(title = "模具档案", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/submit")
    public AjaxResult submit(@PathVariable Long id)
    {
        moldService.submitAcceptance(id, getUsername());
        return success();
    }

    /**
     * 验收通过：PENDING_ACCEPTANCE → AVAILABLE
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:accept')")
    @Log(title = "模具档案", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/accept")
    public AjaxResult accept(@PathVariable Long id)
    {
        moldService.acceptMold(id, getUsername());
        return success();
    }

    /**
     * 超寿命放行：qty>0 累加 life_release_qty，LOCKED 且额度足够时恢复 AVAILABLE
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:release')")
    @Log(title = "模具超寿命放行", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/life-release")
    public AjaxResult lifeRelease(@PathVariable Long id, @Validated @RequestBody ReleaseLifeDTO dto)
    {
        return success(moldLifeService.releaseLife(id, dto, getUsername()));
    }

    /**
     * 所有权变更（受保护操作：写状态日志记录旧→新与原因；离开 COMPANY 清空固定资产）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:ownership')")
    @Log(title = "模具所有权变更", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/ownership")
    public AjaxResult ownership(@PathVariable Long id, @Validated @RequestBody MoldOwnershipDTO dto)
    {
        moldService.changeOwnership(id, dto, getUsername());
        return success();
    }

    /**
     * 位置移动（受保护操作：写 mold_location_log 前后值与原因）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:site')")
    @Log(title = "模具位置移动", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/site")
    public AjaxResult site(@PathVariable Long id, @Validated @RequestBody MoldSiteChangeDTO dto)
    {
        moldService.changeSite(id, dto, getUsername());
        return success();
    }

    /**
     * 报废（非 IN_USE 且无 USING：置 SCRAPPED + enabled=0，写状态日志）
     */
    @PreAuthorize("@ss.hasPermi('tooling:mold:scrap')")
    @Log(title = "模具报废", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/scrap")
    public AjaxResult scrap(@PathVariable Long id, @Validated @RequestBody MoldScrapDTO dto)
    {
        moldService.scrapMold(id, dto, getUsername());
        return success();
    }
}
