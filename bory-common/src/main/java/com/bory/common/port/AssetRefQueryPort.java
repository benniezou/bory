package com.bory.common.port;

/**
 * 资产主档只读端口（EAM-00-B EAM-07 U13：PMC 委外模具行须回填资产编码/名称快照，
 * 禁止 PMC 直读 FMS 资产 Mapper/实体）。
 * <p>
 * 消费方定义形状、提供方（bory-fms）适配实现；只回传快照字段，不提供写入口，
 * 避免 pmc 与 fms 形成源码环。
 * </p>
 *
 * @author bory
 * @date 2026-12-26
 */
public interface AssetRefQueryPort
{
    /** 按主键读取资产引用；不存在或已逻辑删除返回 null */
    AssetRef findById(Long assetId);

    /** 资产引用快照 */
    final class AssetRef
    {
        private final Long id;
        private final String assetCode;
        private final String assetName;

        public AssetRef(Long id, String assetCode, String assetName)
        {
            this.id = id;
            this.assetCode = assetCode;
            this.assetName = assetName;
        }

        public Long getId()
        {
            return id;
        }

        public String getAssetCode()
        {
            return assetCode;
        }

        public String getAssetName()
        {
            return assetName;
        }
    }
}
