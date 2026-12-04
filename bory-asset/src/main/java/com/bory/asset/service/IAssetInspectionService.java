package com.bory.asset.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.asset.domain.AssetInspectionRecord;
import com.bory.asset.domain.AssetInspectionTemplate;
import com.bory.asset.domain.dto.AssetInspectionExecuteDTO;
import com.bory.asset.domain.dto.AssetInspectionTemplateSaveDTO;
import com.bory.asset.domain.vo.AssetInspectionDetailVO;

/**
 * 资产点检服务（模板 + 执行）
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IAssetInspectionService
{
    /**
     * 保存点检模板（design §4.5）：编码唯一 → 主表落库 → 明细整体替换。
     *
     * @return 模板ID
     */
    Long saveTemplate(AssetInspectionTemplateSaveDTO dto);

    /**
     * 删除点检模板：已被点检记录引用时仅允许停用。
     */
    void deleteTemplate(Long id);

    /**
     * 点检模板分页（编码/名称/大类/周期/状态）。
     */
    IPage<AssetInspectionTemplate> selectTemplatePage(Page<AssetInspectionTemplate> page,
            AssetInspectionTemplate query);

    /**
     * 点检模板详情（含明细项，按 sort_order 升序）。
     */
    AssetInspectionTemplate selectTemplateDetail(Long id);

    /**
     * 执行点检（design §4.5）：锁资产 → 逐项判定 → 落记录与明细 → 异常自动报修，同一事务。
     *
     * @return 点检记录ID
     */
    Long executeInspection(AssetInspectionExecuteDTO dto);

    /**
     * 点检记录分页（单号/资产/模板/结论/日期）。
     */
    IPage<AssetInspectionRecord> selectRecordPage(Page<AssetInspectionRecord> page, AssetInspectionRecord query);

    /**
     * 点检记录详情（主记录 + 逐项结论）。
     */
    AssetInspectionDetailVO selectRecordDetail(Long id);
}
