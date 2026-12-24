package com.bory.web.controller.purchase.sourcing;

import java.util.List;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.purchase.domain.Agreement;
import com.bory.purchase.domain.AgreementChange;
import com.bory.purchase.service.IPurchaseAgreementService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 厂商合约Controller
 * <p>
 * 合约号、状态、版本由服务端维护：新增只认业务字段，状态必须走 /changeStatus 流转，
 * 每次流转写一条变更记录，页面上的「变更记录」读 /{id}/changes。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@RestController
@RequestMapping("/purchase/agreement")
public class PurchaseAgreementController extends BaseController
{
    @Autowired
    private IPurchaseAgreementService purchaseAgreementService;

    /**
     * 查询厂商合约列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('purchase:agreement:list')")
    @GetMapping("/list")
    public TableDataInfo list(Agreement agreement)
    {
        return getDataTable(purchaseAgreementService.selectAgreementPage(startPage(), agreement));
    }

    /**
     * 获取厂商合约详情（含物料范围与变更记录）
     */
    @PreAuthorize("@ss.hasPermi('purchase:agreement:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(purchaseAgreementService.selectAgreementById(id));
    }

    /**
     * 新增厂商合约（草稿态，单号由编码中心发号）
     */
    @PreAuthorize("@ss.hasPermi('purchase:agreement:add')")
    @Log(title = "厂商合约", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody Agreement agreement)
    {
        return success(purchaseAgreementService.createAgreement(agreement));
    }

    /**
     * 修改厂商合约（草稿/待审核可改）
     */
    @PreAuthorize("@ss.hasPermi('purchase:agreement:edit')")
    @Log(title = "厂商合约", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody Agreement agreement)
    {
        purchaseAgreementService.updateAgreement(agreement);
        return success();
    }

    /**
     * 删除厂商合约（仅草稿，级联逻辑删物料范围）
     */
    @PreAuthorize("@ss.hasPermi('purchase:agreement:remove')")
    @Log(title = "厂商合约", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        purchaseAgreementService.deleteAgreements(ids);
        return success();
    }

    /**
     * 合约状态流转：submit/approve/reject/activate/pause/resume/terminate
     */
    @PreAuthorize("@ss.hasPermi('purchase:agreement:audit')")
    @Log(title = "厂商合约", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/status")
    public AjaxResult changeStatus(@PathVariable Long id,
                                   @RequestParam String action,
                                   @RequestParam(required = false) String reason)
    {
        purchaseAgreementService.changeAgreementStatus(id, action, reason);
        return success();
    }

    /**
     * 查询合约变更记录
     */
    @PreAuthorize("@ss.hasPermi('purchase:agreement:query')")
    @GetMapping("/{id}/changes")
    public AjaxResult changes(@PathVariable Long id)
    {
        List<AgreementChange> changes = purchaseAgreementService.selectChanges(id);
        return success(changes);
    }
}
