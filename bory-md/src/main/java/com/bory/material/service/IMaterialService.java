package com.bory.material.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.material.domain.Material;
import com.bory.material.domain.vo.MaterialCategoryOptionVO;
import com.bory.material.domain.vo.MaterialDuplicateGroupVO;
import com.bory.material.domain.vo.MaterialExcelVO;

/**
 * 物料主档Service接口
 * <p>
 * 物料编码由编码中心按 MATERIAL 规则发号，不接受前端传入；
 * 被 BOM 引用的物料禁止删除（成品、子件、替代料任一引用即拦截）；
 * 删除为逻辑删除（del_flag）。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface IMaterialService
{
    /**
     * 根据ID查询物料
     *
     * @param id 物料主键ID
     * @return 物料信息，不存在或已删除时返回 null
     */
    Material selectMaterialById(Long id);

    /**
     * 查询物料列表
     *
     * @param material 查询条件（编码/名称/规格模糊，属性/状态精确）
     * @return 物料集合
     */
    List<Material> selectMaterialList(Material material);

    /**
     * 分页查询物料列表，条件与 {@link #selectMaterialList(Material)} 同源
     *
     * @param page     分页参数
     * @param material 查询条件
     * @return 分页结果
     */
    IPage<Material> selectMaterialPage(Page<Material> page, Material material);

    /**
     * 物料选择器：仅正常状态的物料，最多 200 条，供 BOM 成品/子件下拉使用
     *
     * @param material 查询条件（编码/名称/规格模糊）
     * @return 只含 id / materialCode / materialName / specModel / baseUnitId 的物料集合
     */
    List<Material> selectMaterialOptions(Material material);

    /**
     * 物料分类选择器：字典 erp_material_category 中启用中的分类
     *
     * @return value=dict_code、label=dict_label 的选项集合，按 dict_sort 升序
     */
    List<MaterialCategoryOptionVO> selectCategoryOptions();

    /**
     * 新增物料：生成物料编码并写入创建人信息
     *
     * @param material 物料信息
     * @return 受影响的行数
     */
    int insertMaterial(Material material);

    /**
     * 修改物料：编码与创建审计字段不可变更
     *
     * @param material 物料信息
     * @return 受影响的行数
     */
    int updateMaterial(Material material);

    /**
     * 批量删除物料（逻辑删除，被 BOM 引用的物料拒绝删除）
     *
     * @param ids 需要删除的物料主键ID数组
     * @return 受影响的行数
     */
    int deleteMaterialByIds(Long[] ids);

    /**
     * 修改物料状态（0正常 1停用 2淘汰）
     *
     * @param material 包含 id 和 status 的物料信息
     * @return 受影响的行数
     */
    int changeStatus(Material material);

    /**
     * 物料审核生效（Q056 / BORY-12-0129）：草稿 → 已生效，附审核留痕。
     * 仅草稿状态可置位；已生效重复审核报错（并发下按条件更新兜底）。
     *
     * @param id      物料主键ID
     * @param opinion 审核意见，可空
     * @return 受影响的行数
     */
    int approveMaterial(Long id, String opinion);

    /**
     * Excel 导入物料主档（复用地点档案的 Excel 组件惯例，以物料编码为业务键，逐行事务）
     * <p>
     * 编码留空视为新增，物料编码仍由编码中心发号；编码已存在且 updateSupport 为 true 时
     * 覆盖更新（空列保持原值），编码不存在或重复行计入失败明细。
     * </p>
     *
     * @param list          Excel 解析出的导入行
     * @param updateSupport 是否允许覆盖更新已存在的物料
     * @return 新增/更新/失败条数与失败明细的汇总文案
     */
    String importMaterial(List<MaterialExcelVO> list, boolean updateSupport);

    /**
     * 重复物料检测报告（Q053 / BORY-12-0126，只读）：
     * 按 名称+规格+基本单位 聚合有效物料，返回组内条数大于 1 的重复组及成员明细。
     * 存量重复仅出清单供主数据治理逐组裁定，系统不提供自动合并。
     *
     * @param page    分页参数（按重复组分页）
     * @param keyword 物料名称模糊过滤，可空
     * @return 重复分组分页结果
     */
    IPage<MaterialDuplicateGroupVO> selectDuplicateGroups(Page<MaterialDuplicateGroupVO> page, String keyword);
}
