package com.bory.material.domain.vo;

import java.util.ArrayList;
import java.util.List;

import com.bory.material.domain.Material;

/**
 * 重复物料检测报告的分组视图（Q053 / BORY-12-0126）
 * <p>
 * 一个分组即一组疑似重复物料：物料名称 + 规格型号（空规格归一为空串）+ 基本计量单位
 * 三要素完全相同的有效（del_flag=0）物料聚合而成，duplicate_count 大于 1 才入报告。
 * materials 为该组全部成员明细，供主数据治理逐组裁定保留哪条；系统不做自动合并。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
public class MaterialDuplicateGroupVO
{
    /** 物料名称（组键） */
    private String materialName;

    /** 规格型号（组键，空规格归一为空串） */
    private String specModel;

    /** 基本计量单位ID（组键，字典 erp_material_unit 的 dict_code） */
    private Long baseUnitId;

    /** 基本计量单位名称，服务层填充 */
    private String baseUnitName;

    /** 组内物料条数 */
    private Long duplicateCount;

    /** 组内物料明细（按编码升序） */
    private List<Material> materials = new ArrayList<>();

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }

    public String getBaseUnitName() { return baseUnitName; }
    public void setBaseUnitName(String baseUnitName) { this.baseUnitName = baseUnitName; }

    public Long getDuplicateCount() { return duplicateCount; }
    public void setDuplicateCount(Long duplicateCount) { this.duplicateCount = duplicateCount; }

    public List<Material> getMaterials() { return materials; }
    public void setMaterials(List<Material> materials) { this.materials = materials; }
}
