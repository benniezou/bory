package com.bory.web.controller.asset.it;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.asset.domain.vo.ItArchiveComputerVO;
import com.bory.gad.asset.domain.vo.ItArchivePortableVO;
import com.bory.gad.asset.domain.vo.ItArchiveServerVO;
import com.bory.gad.asset.service.IAssetItArchiveService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * IT 档案（电脑/服务器/便携设备）引入式维护控制器。
 * <p>
 * 与 EAM 设备档案引入模式对齐：引入候选只列对应资产分类（未被引入、未报废；
 * 便携设备取 COMPUTER 大类下「便携式计算机」）；
 * 编辑保存复用 {@link AssetItExtensionController} 的扩展档案接口
 * （权限已放开 asset:it:edit 备选，独立菜单角色无需资产台账编辑权限）。
 * </p>
 *
 * @author bory
 * @date 2026-12-07
 */
@RestController
@RequestMapping("/asset/it/archive")
public class AssetItArchiveController extends BaseController
{
    @Autowired
    private IAssetItArchiveService archiveService;

    /** 可引入候选资产（按档案类型过滤资产大类） */
    @PreAuthorize("@ss.hasPermi('asset:it:list')")
    @GetMapping("/candidates")
    public AjaxResult candidates(@RequestParam String itType,
            @RequestParam(required = false) String keyword)
    {
        return success(archiveService.listImportCandidates(itType, keyword));
    }

    /** 批量引入（部分成功语义：重复/报废/分类不符逐条跳过） */
    @PreAuthorize("@ss.hasPermi('asset:it:import')")
    @Log(title = "IT档案引入", businessType = BusinessType.INSERT)
    @PostMapping("/import/{itType}")
    public AjaxResult importAssets(@PathVariable String itType, @RequestBody List<Long> assetIds)
    {
        return success(archiveService.importAssets(itType, assetIds));
    }

    /** 电脑档案分页 */
    @PreAuthorize("@ss.hasPermi('asset:it:list')")
    @GetMapping("/computer/list")
    public TableDataInfo computerList(String keyword)
    {
        Page<ItArchiveComputerVO> page = startPage();
        return getDataTable(archiveService.pageComputers(page, keyword));
    }

    /** 服务器档案分页 */
    @PreAuthorize("@ss.hasPermi('asset:it:list')")
    @GetMapping("/server/list")
    public TableDataInfo serverList(String keyword)
    {
        Page<ItArchiveServerVO> page = startPage();
        return getDataTable(archiveService.pageServers(page, keyword));
    }

    /** 便携设备档案分页 */
    @PreAuthorize("@ss.hasPermi('asset:it:list')")
    @GetMapping("/portable/list")
    public TableDataInfo portableList(String keyword)
    {
        Page<ItArchivePortableVO> page = startPage();
        return getDataTable(archiveService.pagePortables(page, keyword));
    }
}
