package com.bory.common.port;

import java.util.Collection;
import java.util.Map;

/**
 * 物料主档只读端口（EAM-00-B B5：fms 资产侧校验可生产产品需物料编码/名称快照）。
 * <p>
 * 消费方定义形状、提供方（bory-plm）适配实现；只读，不提供写入口，
 * 避免 fms↔plm 与 plm→fms 形成源码环。
 * </p>
 *
 * @author bory
 * @date 2026-12-26
 */
public interface MaterialRefQueryPort
{
    /** 批量按主键读取物料引用；不存在的 id 不出现在结果中 */
    Map<Long, MaterialRef> findByIds(Collection<Long> ids);

    /**
     * 物料引用快照。
     *
     * @param id           物料主键
     * @param materialCode 物料编码
     * @param materialName 物料名称
     */
    final class MaterialRef
    {
        private final Long id;
        private final String materialCode;
        private final String materialName;

        public MaterialRef(Long id, String materialCode, String materialName)
        {
            this.id = id;
            this.materialCode = materialCode;
            this.materialName = materialName;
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
    }
}
