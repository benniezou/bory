package com.bory.web.controller.asset.base;

import java.util.List;

import com.bory.fms.asset.domain.dto.AssetInfoQuery;
import com.bory.fms.asset.domain.dto.AssetInfoSaveDTO;
import com.bory.fms.asset.domain.vo.AssetInfoExcelVO;
import com.bory.fms.asset.service.IAssetInfoService;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.poi.ExcelUtil;
import jakarta.servlet.http.HttpServletResponse;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 资产主档Controller
 * <p>
 * 建档/编辑/删除的业务规则（发号、财务锁、归属锁、删除守卫）全部在 IAssetInfoService，
 * 本层只做权限、分页与入参透传。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/asset/info")
public class AssetInfoController extends BaseController
{
    @Autowired
    private IAssetInfoService assetInfoService;

    /**
     * 资产分页列表
     */
    @PreAuthorize("@ss.hasPermi('asset:info:list')")
    @GetMapping("/list")
    public TableDataInfo list(AssetInfoQuery query)
    {
        return getDataTable(assetInfoService.selectAssetPage(startPage(), query));
    }

    /**
     * 资产统计（总数/在用/维修中/净值合计）
     */
    @PreAuthorize("@ss.hasPermi('asset:info:list')")
    @GetMapping("/stats")
    public AjaxResult stats()
    {
        return success(assetInfoService.selectStats());
    }

    /**
     * 资产下拉选项（排除已报废）
     */
    @PreAuthorize("@ss.hasPermi('asset:info:list')")
    @GetMapping("/options")
    public AjaxResult options(@RequestParam(required = false) String keyword)
    {
        return success(assetInfoService.selectOptions(keyword));
    }

    /**
     * 资产详情（主档 + 扩展 + 采购关联 + 可生产产品）
     */
    @PreAuthorize("@ss.hasPermi('asset:info:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(assetInfoService.selectAssetDetail(id));
    }

    /**
     * 资产时间线（变更/点检/维修/折旧/报废）
     */
    @PreAuthorize("@ss.hasPermi('asset:info:query')")
    @GetMapping("/{id}/timeline")
    public AjaxResult timeline(@PathVariable Long id)
    {
        return success(assetInfoService.selectTimeline(id));
    }

    /**
     * 资产建档
     */
    @PreAuthorize("@ss.hasPermi('asset:info:add')")
    @Log(title = "资产主档", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Validated @RequestBody AssetInfoSaveDTO dto)
    {
        return success(assetInfoService.insertAsset(dto));
    }

    /**
     * 资产编辑（财务锁、归属锁、已报废仅改备注）
     */
    @PreAuthorize("@ss.hasPermi('asset:info:edit')")
    @Log(title = "资产主档", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Validated @RequestBody AssetInfoSaveDTO dto)
    {
        assetInfoService.updateAsset(dto);
        return success();
    }

    /**
     * 资产台账导入（按编号匹配、留空自动发号；逐行事务，返回新增/更新/失败汇总）
     */
    @PreAuthorize("@ss.hasPermi('asset:info:import')")
    @Log(title = "资产主档", businessType = BusinessType.IMPORT)
    @PostMapping("/importData")
    public AjaxResult importData(MultipartFile file, boolean updateSupport) throws Exception
    {
        ExcelUtil<AssetInfoExcelVO> util = new ExcelUtil<>(AssetInfoExcelVO.class);
        List<AssetInfoExcelVO> list = util.importExcel(file.getInputStream());
        return success(assetInfoService.importAsset(list, updateSupport));
    }

    /**
     * 下载资产台账导入模板
     */
    @PreAuthorize("@ss.hasPermi('asset:info:import')")
    @PostMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response)
    {
        ExcelUtil<AssetInfoExcelVO> util = new ExcelUtil<>(AssetInfoExcelVO.class);
        util.importTemplateExcel(response, "资产台账");
    }

    /**
     * 资产逻辑删除（仅闲置、无折旧、无业务记录）
     */
    @PreAuthorize("@ss.hasPermi('asset:info:remove')")
    @Log(title = "资产主档", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id)
    {
        assetInfoService.deleteAsset(id);
        return success();
    }
}
