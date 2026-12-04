package com.bory.material.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.material.domain.MaterialBom;
import com.bory.material.domain.MaterialBomEcnLog;

/**
 * BOM 主表Service接口（台账查询与草稿维护）
 * <p>
 * 新增只建草稿；版本升版、子件保存、发布生效、ECN 查询分别由
 * {@link IMaterialBomLifecycleService} 与 {@link IMaterialBomEngineService} 承担。
 * 只有草稿状态允许改主表字段与删除，已发布/已归档版本一律冻结。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface IMaterialBomService
{
    /**
     * 根据ID查询BOM详情（含子件明细与替代料）
     *
     * @param id BOM主键ID
     * @return BOM详情，不存在或已删除时返回 null
     */
    MaterialBom selectBomById(Long id);

    /**
     * 查询成品物料当前生效的「制造 BOM + 已发布 + 默认版本」详情（含子件与物料快照）。
     * <p>
     * 生产工单建单展开用料走这个方法，调用方不必自己翻 material_bom / material_bom_item；
     * 同物料命中多个默认版本时按生效时间倒序取最新一条。
     * </p>
     *
     * @param parentMaterialId 成品物料ID
     * @return BOM 详情，未维护已发布默认版本时返回 null
     */
    MaterialBom selectDefaultPublishedBom(Long parentMaterialId);

    /**
     * 分页查询BOM版本台账
     *
     * @param page 分页参数
     * @param bom  查询条件（单号模糊，成品物料/类型/状态精确）
     * @return 分页结果
     */
    IPage<MaterialBom> selectBomPage(Page<MaterialBom> page, MaterialBom bom);

    /**
     * 新增BOM草稿：单号由编码中心按 BOM 规则发号
     *
     * @param bom BOM信息
     * @return 受影响的行数
     */
    int insertBom(MaterialBom bom);

    /**
     * 修改BOM草稿（编码、成品料号、状态不可变更）
     *
     * @param bom BOM信息
     * @return 受影响的行数
     */
    int updateBom(MaterialBom bom);

    /**
     * 批量删除BOM草稿（仅草稿允许删除，子件与替代料物理清理）
     *
     * @param ids 需要删除的BOM主键ID数组
     * @return 受影响的行数
     */
    int deleteBomByIds(Long[] ids);

    /**
     * 查询成品物料对应的 ECN 工程变更记录
     *
     * @param parentMaterialId 成品物料ID
     * @return 变更记录集合（按创建时间倒序）
     */
    List<MaterialBomEcnLog> selectEcnLogsByParentMaterial(Long parentMaterialId);
}
