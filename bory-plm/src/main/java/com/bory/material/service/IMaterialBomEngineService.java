package com.bory.material.service;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import com.bory.material.domain.MaterialBomItem;
import com.bory.material.domain.vo.MaterialBomRequirementSummaryVO;
import com.bory.material.domain.vo.MaterialBomTreeNodeVO;
import com.bory.material.domain.vo.MaterialBomWhereUsedVO;

/**
 * BOM 引擎Service接口（循环校验、多级展开、毛需求汇总）
 * <p>
 * 展开只认「已发布 + 默认版本 + 未删除」的 BOM：草稿与历史归档版本不参与展开，
 * 这样工单/MRP 引用的永远是唯一生效版本。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface IMaterialBomEngineService
{
    /**
     * 保存/发布前的循环引用校验
     *
     * @param bomId       BOM主键ID
     * @param newItemList 待保存的子件明细
     */
    void validateNoCircularReference(Long bomId, List<MaterialBomItem> newItemList);

    /**
     * 多级 BOM 树形递归展开（批量预加载，避免 N+1 查询）
     *
     * @param rootMaterialId 根成品物料ID
     * @param bomType        BOM类型
     * @param targetQty      计划生产数量
     * @return 根节点（level = 0），无已发布 BOM 时返回仅含根物料信息的节点
     */
    MaterialBomTreeNodeVO expandBomTree(Long rootMaterialId, String bomType, BigDecimal targetQty);

    /**
     * 多级 BOM 树形递归展开（带业务日期口径，BORY-12-0131）
     * <p>
     * 在三参版本基础上附加替代组输出：替代料按 material_bom_substitute 关联，
     * 以 bizDate 为业务日期做有效期过滤。主料节点的层级与用量口径与三参版本完全一致。
     * </p>
     *
     * @param rootMaterialId 根成品物料ID
     * @param bomType        BOM类型
     * @param targetQty      计划生产数量
     * @param bizDate        替代料有效期过滤的业务日期，为空按当天
     * @return 根节点（level = 0）
     */
    MaterialBomTreeNodeVO expandBomTree(Long rootMaterialId, String bomType, BigDecimal targetQty, Date bizDate);

    /**
     * 毛需求汇总计算（按子件物料ID累加，支持虚拟件穿透）
     *
     * @param rootMaterialId 根成品物料ID
     * @param bomType        BOM类型
     * @param targetQty      计划生产数量
     * @return 汇总行集合（按首次出现顺序）
     */
    List<MaterialBomRequirementSummaryVO> calculateGrossRequirements(Long rootMaterialId, String bomType, BigDecimal targetQty);

    /**
     * 物料反查（where-used）：查询哪些 BOM 引用了该物料
     *
     * @param materialId 目标物料ID（作为子件被引用）
     * @param bomType    BOM类型过滤，为空不过滤
     * @return 引用行集合（含成品料号/品名/规格与 BOM 版本信息，按成品料号、单号、行号排序）
     */
    List<MaterialBomWhereUsedVO> findWhereUsed(Long materialId, String bomType);
}
