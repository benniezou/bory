package com.bory.mes.mold.service;

import com.bory.mes.mold.domain.dto.MoldProductDTO;

/**
 * 模具适用产品服务（design §4.2.2）
 * <p>
 * 物料/BOM 存在性与归属、重复组合、默认项唯一、日期区间在本层校验；
 * 唯一键 uk_mold_material_bom 由库端兜底（bom_key 生成列把 NULL 归一为 0，
 * 使「不绑定 BOM」的组合同样受唯一约束）。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IMoldProductService
{
    /**
     * 新增适用产品：同模具已有默认项时不允许再建默认项。
     *
     * @return 新记录ID
     */
    Long insertProduct(Long moldId, MoldProductDTO dto, String operator);

    /**
     * 编辑适用产品：置默认时先清同模具其他行的默认标记（同事务），
     * 保证生效后仅一条 is_default=1。
     */
    void updateProduct(Long moldId, Long id, MoldProductDTO dto, String operator);

    /**
     * 删除适用产品（物理删除，design §4.1）。
     */
    void deleteProduct(Long moldId, Long id);
}
