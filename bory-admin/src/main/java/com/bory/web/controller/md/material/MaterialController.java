package com.bory.web.controller.md.material;

import java.util.List;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RateLimiter;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.LimitType;
import com.bory.common.utils.poi.ExcelUtil;
import com.bory.material.domain.Material;
import com.bory.material.domain.vo.MaterialExcelVO;
import com.bory.material.service.IMaterialService;
import jakarta.servlet.http.HttpServletResponse;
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
import org.springframework.web.multipart.MultipartFile;

/**
 * 物料主档Controller
 * <p>
 * 提供物料主档的 RESTful API 接口，包括：
 * - 分页列表查询（GET /material/info/list）
 * - 详情查询（GET /material/info/{id}）
 * - 新增（POST /material/info，物料编码由服务端发号）
 * - 修改（PUT /material/info，编码不可变更）
 * - 状态修改（PUT /material/info/changeStatus）
 * - 删除（DELETE /material/info/{ids}，被 BOM 引用的物料拒绝删除）
 * - 导出（POST /material/info/export）
 * - Excel 导入与模板（POST /material/info/importData、POST /material/info/importTemplate，
 *   以物料编码为业务键：留空新增（编码由系统发号），已存在编码在 updateSupport 下覆盖更新）
 * - 选择器（GET /material/info/options，供 BOM 成品/子件下拉使用）
 * - 分类选择器（GET /material/info/categoryOptions，value=dict_code）
 * - 重复物料检测报告（GET /material/info/duplicates，只读分页，perms material:info:duplicate）
 * - 物料审核生效（PUT /material/info/approve/{id}，perms material:info:approve，Q056）
 * </p>
 * <p>
 * 写侧纠重（Q053）：新增与三要素（名称+规格+基本单位）变更在服务层拦截疑似重复，
 * 导入行同规则计入失败明细；存量重复以检测报告输出，由主数据逐组裁定后走停用/删除收敛。
 * 受控状态机（Q056）：审核开关启用后新增落草稿、审核通过生效、关键要素变更回落复审；
 * 开关默认关闭，存量与关闭态行为不变。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@RestController
@RequestMapping("/material/info")
public class MaterialController extends BaseController
{
    @Autowired
    private IMaterialService materialService;

    /**
     * 查询物料列表（分页）
     */
    @PreAuthorize("@ss.hasPermi('material:info:list')")
    @GetMapping("/list")
    public TableDataInfo list(Material material)
    {
        return getDataTable(materialService.selectMaterialPage(startPage(), material));
    }

    /**
     * 导出物料列表为 Excel 文件
     */
    @PreAuthorize("@ss.hasPermi('material:info:export')")
    @Log(title = "物料信息", businessType = BusinessType.EXPORT)
    @RateLimiter(time = 60, count = 10, limitType = LimitType.IP)
    @PostMapping("/export")
    public void export(HttpServletResponse response, Material material)
    {
        List<Material> list = materialService.selectMaterialPage(startExport(), material).getRecords();
        checkExportRows(list, "物料信息数据");
        ExcelUtil<Material> util = new ExcelUtil<>(Material.class);
        util.exportExcel(response, list, "物料信息数据");
    }

    /**
     * 导入物料主档（物料编码留空新增、已存在编码覆盖更新，逐行事务；返回新增/更新/失败汇总）
     */
    @PreAuthorize("@ss.hasPermi('material:info:import')")
    @Log(title = "物料信息", businessType = BusinessType.IMPORT)
    @PostMapping("/importData")
    public AjaxResult importData(MultipartFile file, boolean updateSupport) throws Exception
    {
        ExcelUtil<MaterialExcelVO> util = new ExcelUtil<>(MaterialExcelVO.class);
        List<MaterialExcelVO> list = util.importExcel(file.getInputStream());
        return success(materialService.importMaterial(list, updateSupport));
    }

    /**
     * 下载物料主档导入模板
     */
    @PreAuthorize("@ss.hasPermi('material:info:import')")
    @PostMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response)
    {
        ExcelUtil<MaterialExcelVO> util = new ExcelUtil<>(MaterialExcelVO.class);
        util.importTemplateExcel(response, "物料主档");
    }

    /**
     * 获取物料详情
     */
    @PreAuthorize("@ss.hasPermi('material:info:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(materialService.selectMaterialById(id));
    }

    /**
     * 新增物料（物料编码由编码中心发号）
     */
    @PreAuthorize("@ss.hasPermi('material:info:add')")
    @Log(title = "物料信息", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@Valid @RequestBody Material material)
    {
        return toAjax(materialService.insertMaterial(material));
    }

    /**
     * 修改物料（支持部分字段更新，未提交字段保持原值）
     */
    @PreAuthorize("@ss.hasPermi('material:info:edit')")
    @Log(title = "物料信息", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody Material material)
    {
        return toAjax(materialService.updateMaterial(material));
    }

    /**
     * 修改物料状态（0正常 1停用 2淘汰）
     */
    @PreAuthorize("@ss.hasPermi('material:info:edit')")
    @Log(title = "物料信息", businessType = BusinessType.UPDATE)
    @PutMapping("/changeStatus")
    public AjaxResult changeStatus(@RequestBody Material material)
    {
        return toAjax(materialService.changeStatus(material));
    }

    /**
     * 物料审核生效（Q056 / BORY-12-0129）：草稿 → 已生效（PUT /material/info/approve/{id}）。
     * 审核开关（bory.material.audit.enabled）启用后新增物料落草稿，需本端点置位生效；
     * 生效物料关键要素变更会自动回落草稿申请复审。每次流转写 material_audit_flow 留痕，
     * 操作人取当前登录用户，audit 请求体可选字段 remark 作为审核意见。
     */
    @PreAuthorize("@ss.hasPermi('material:info:approve')")
    @Log(title = "物料信息", businessType = BusinessType.UPDATE)
    @PutMapping("/approve/{id}")
    public AjaxResult approve(@PathVariable Long id, @RequestBody(required = false) Material audit)
    {
        return toAjax(materialService.approveMaterial(id, audit == null ? null : audit.getRemark()));
    }

    /**
     * 删除物料（被 BOM 作为成品料号/子件/替代料引用时拒绝删除）
     */
    @PreAuthorize("@ss.hasPermi('material:info:remove')")
    @Log(title = "物料信息", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(materialService.deleteMaterialByIds(ids));
    }

    /**
     * 获取物料选择器列表（仅正常状态，供 BOM 成品/子件下拉使用）；
     * mes:esop:match:query / mes:esop:rule:list 为 ESOP 匹配页（FE-03）与规则表单（FE-02）只读选择器别名
     */
    @PreAuthorize("@ss.hasPermi('material:info:list') or @ss.hasPermi('mes:esop:match:query') or @ss.hasPermi('mes:esop:rule:list')")
    @GetMapping("/options")
    public AjaxResult options(Material material)
    {
        return success(materialService.selectMaterialOptions(material));
    }

    /**
     * 获取物料分类选择器（字典 erp_material_category，value=dict_code，label=dict_label）
     */
    @PreAuthorize("@ss.hasPermi('material:info:list')")
    @GetMapping("/categoryOptions")
    public AjaxResult categoryOptions()
    {
        return success(materialService.selectCategoryOptions());
    }

    /**
     * 重复物料检测报告（Q053 / BORY-12-0126，只读分页）：
     * 按 名称+规格+基本单位 聚合有效物料，仅列组内条数大于 1 的疑似重复组及成员明细；
     * keyword 为物料名称模糊过滤。存量重复的合并由主数据治理逐组裁定，系统不提供自动合并。
     */
    @PreAuthorize("@ss.hasPermi('material:info:duplicate')")
    @GetMapping("/duplicates")
    public TableDataInfo duplicates(@RequestParam(required = false) String keyword)
    {
        return getDataTable(materialService.selectDuplicateGroups(startPage(), keyword));
    }
}
