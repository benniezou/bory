package com.bory.web.controller.md.bom;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.material.domain.dto.MaterialBomCycleCheckDTO;
import com.bory.material.domain.dto.MaterialBomUpgradeDTO;
import com.bory.material.service.IMaterialBomLifecycleService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * BOM 生命周期Controller（明细保存、复制升版、发布生效、ECN 记录）
 * <p>
 * 与主表 CRUD 分离的原因是这三步各自带强约束：明细保存只允许草稿且强制防循环；
 * 升版会复制整份明细并开 ECN；发布在成品物料行锁内切换默认版本。
 * 操作人取当前登录账号，ECN 变更记录随操作自动生成。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@RestController
@RequestMapping("/material/bom/lifecycle")
public class MaterialBomLifecycleController extends BaseController
{
    @Autowired
    private IMaterialBomLifecycleService bomLifecycleService;

    /**
     * 受控保存草稿 BOM 子件明细（整表替换，提交空列表表示清空明细）
     */
    @PreAuthorize("@ss.hasPermi('material:bom:edit')")
    @Log(title = "BOM管理", businessType = BusinessType.UPDATE)
    @PostMapping("/save-items")
    public AjaxResult saveItems(@Valid @RequestBody MaterialBomCycleCheckDTO dto)
    {
        bomLifecycleService.saveBomItemsControlled(dto.getBomId(), dto.getItemList(), getUsername());
        return success();
    }

    /**
     * 复制升版：生成新草稿、复制子件与替代料，并创建待审 ECN
     */
    @PreAuthorize("@ss.hasPermi('material:bom:add')")
    @Log(title = "BOM管理", businessType = BusinessType.INSERT)
    @PostMapping("/upgrade")
    public AjaxResult upgrade(@Valid @RequestBody MaterialBomUpgradeDTO dto)
    {
        Long newBomId = bomLifecycleService.upgradeBomVersion(dto.getSourceBomId(),
                dto.getNewBomNo(), dto.getNewVersion(), dto.getChangeReason(), getUsername());
        return success(newBomId);
    }

    /**
     * 发布生效：加成品物料行锁、归档旧默认版本并激活当前版本
     */
    @PreAuthorize("@ss.hasPermi('material:bom:edit')")
    @Log(title = "BOM管理", businessType = BusinessType.UPDATE)
    @PostMapping("/publish/{bomId}")
    public AjaxResult publish(@PathVariable Long bomId)
    {
        bomLifecycleService.publishBom(bomId, getUsername());
        return success();
    }

    /**
     * 归档：仅已发布状态可归档（bom_status -> 3），同时取消默认版本标志
     */
    @PreAuthorize("@ss.hasPermi('material:bom:edit')")
    @Log(title = "BOM管理", businessType = BusinessType.UPDATE)
    @PostMapping("/archive/{bomId}")
    public AjaxResult archive(@PathVariable Long bomId)
    {
        bomLifecycleService.archiveBom(bomId, getUsername());
        return success();
    }

    /**
     * 取消归档：仅已归档状态且同成品同类型无其它已发布版本时可恢复
     */
    @PreAuthorize("@ss.hasPermi('material:bom:edit')")
    @Log(title = "BOM管理", businessType = BusinessType.UPDATE)
    @PostMapping("/unarchive/{bomId}")
    public AjaxResult unarchive(@PathVariable Long bomId)
    {
        bomLifecycleService.unarchiveBom(bomId, getUsername());
        return success();
    }

    /**
     * 查询成品物料的 ECN 工程变更历史
     */
    @PreAuthorize("@ss.hasPermi('material:bom:query')")
    @GetMapping("/ecn/{parentMaterialId}")
    public AjaxResult ecnLogs(@PathVariable Long parentMaterialId)
    {
        return success(bomLifecycleService.listEcnLogsByParentMaterial(parentMaterialId));
    }
}
