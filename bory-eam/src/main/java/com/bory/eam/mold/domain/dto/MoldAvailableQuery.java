package com.bory.eam.mold.domain.dto;

/**
 * 可用模具查询条件（design §7.1：按物料/BOM/类型过滤）
 * <p>
 * 只返回 enabled=1 且 status=AVAILABLE 且无 USING 记录的模具；物料/BOM 给定时，
 * 复用上模同一口径：存在启用适用产品配置的模具必须命中且当天在有效期内，
 * 未配置适用产品的模具放行。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldAvailableQuery
{
    /** 产出物料ID（过滤适用产品） */
    private Long materialId;

    /** BOM ID（过滤适用产品，可空） */
    private Long bomId;

    /** 模具类型编码（精确） */
    private String typeCode;

    /** 关键字（编号 OR 名称模糊） */
    private String keyword;

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }

    public String getTypeCode() { return typeCode; }
    public void setTypeCode(String typeCode) { this.typeCode = typeCode; }

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
}
