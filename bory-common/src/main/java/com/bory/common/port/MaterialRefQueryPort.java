package com.bory.common.port;

import java.util.Collection;
import java.util.Map;

/**
 * 物料主档只读端口。
 * <p>
 * 消费方定义形状、提供方（bory-plm）适配实现；只读，不提供写入口，
 * 避免消费模块直读物料主档/Mapper。
 * </p>
 *
 * @author bory
 * @date 2026-12-26
 */
public interface MaterialRefQueryPort
{
    /** 批量按主键读取物料引用；不存在的 id 不出现在结果中 */
    Map<Long, MaterialRef> findByIds(Collection<Long> ids);

    /** 按主键读取物料引用；null 或不存返回 null */
    MaterialRef findById(Long id);

    /** 按主键读取 BOM 引用；null 或不存返回 null */
    BomRef findBomById(Long bomId);

    /** 批量读取物料单位名称（字典 erp_material_unit，键为 dict_code）；空集合返回空 Map */
    Map<Long, String> findUnitNames(Collection<Long> unitIds);

    /**
     * 物料引用快照。
     *
     * @param id           物料主键
     * @param materialCode 物料编码
     * @param materialName 物料名称
     * @param status       物料状态（0 正常）
     * @param specModel    规格型号
     * @param baseUnitId   基本单位字典编码
     */
    final class MaterialRef
    {
        private final Long id;
        private final String materialCode;
        private final String materialName;
        private final String status;
        private final String specModel;
        private final Long baseUnitId;

        public MaterialRef(Long id, String materialCode, String materialName,
                String status, String specModel, Long baseUnitId)
        {
            this.id = id;
            this.materialCode = materialCode;
            this.materialName = materialName;
            this.status = status;
            this.specModel = specModel;
            this.baseUnitId = baseUnitId;
        }

        public Long getId()
        {
            return id;
        }

        public String getMaterialCode()
        {
            return materialCode;
        }

        public String getMaterialName()
        {
            return materialName;
        }

        public String getStatus()
        {
            return status;
        }

        public String getSpecModel()
        {
            return specModel;
        }

        public Long getBaseUnitId()
        {
            return baseUnitId;
        }
    }

    /**
     * BOM 引用快照。
     *
     * @param id                BOM 主键
     * @param parentMaterialId  成品物料主键
     * @param bomNo             BOM 单号
     */
    final class BomRef
    {
        private final Long id;
        private final Long parentMaterialId;
        private final String bomNo;

        public BomRef(Long id, Long parentMaterialId, String bomNo)
        {
            this.id = id;
            this.parentMaterialId = parentMaterialId;
            this.bomNo = bomNo;
        }

        public Long getId()
        {
            return id;
        }

        public Long getParentMaterialId()
        {
            return parentMaterialId;
        }

        public String getBomNo()
        {
            return bomNo;
        }
    }
}
