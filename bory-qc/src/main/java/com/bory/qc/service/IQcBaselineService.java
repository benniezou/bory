package com.bory.qc.service;

import java.util.Collection;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qc.domain.QcBaseline;
import com.bory.qc.domain.dto.QcBaselineSaveDTO;

/**
 * 检验标准服务：基线 CRUD 与来料检验匹配
 * <p>
 * 匹配规则（design 2.2）：命中启用且在生效期内的 IQC 基线才触发来料检验；
 * 优先级为「供应商指定 &gt; 物料指定 &gt; 分类指定 &gt; 通用」，同优先级取生效日期新、版本高。
 * 无命中返回 null，由调用方按免检处理。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public interface IQcBaselineService
{
    /**
     * 检验标准分页查询
     */
    IPage<QcBaseline> selectBaselinePage(Page<QcBaseline> page, QcBaseline query);

    /**
     * 检验标准详情（含检验项目明细）
     */
    QcBaseline selectBaselineDetail(Long id);

    /**
     * 保存检验标准：id 为空新建，非空修改；项目明细整单替换
     *
     * @return 基线ID
     */
    Long saveBaseline(QcBaselineSaveDTO dto, String operator);

    /**
     * 逻辑删除检验标准及其项目明细
     */
    void removeBaseline(Long id, String operator);

    /**
     * 单个物料匹配 IQC 基线
     *
     * @param categoryId 物料分类ID（物料主档上的分类，空则只匹配不限分类的基线）
     * @return 命中的基线；无命中返回 null
     */
    QcBaseline resolveIqcBaseline(Long materialId, Long categoryId, Long supplierId);

    /**
     * 批量匹配 IQC 基线：按物料主档补分类后逐物料匹配
     *
     * @return materialId → 命中基线；未命中的物料不出现在 map 中
     */
    Map<Long, QcBaseline> resolveIqcBaselines(Collection<Long> materialIds, Long supplierId);
}
