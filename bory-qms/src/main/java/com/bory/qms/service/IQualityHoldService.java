package com.bory.qms.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qms.domain.dto.QmsDtos.HoldCreateDTO;
import com.bory.qms.domain.dto.QmsDtos.HoldReleaseDTO;
import com.bory.qms.domain.QmQualityHold;
import com.bory.qms.noncon.domain.Nonconformance;

/**
 * 质量冻结服务（冻结/释放全量审计，释放必须有质量授权人）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IQualityHoldService
{
    IPage<QmQualityHold> selectPage(Page<QmQualityHold> page, QmQualityHold query);

    Map<String, Object> detail(Long id);

    QmQualityHold get(Long id);

    List<QmQualityHold> selectByNcr(Long ncrId);

    List<QmQualityHold> selectActiveByNcr(Long ncrId);

    /**
     * 手工创建质量冻结。
     * <p>
     * {@code qm_quality_hold.ncr_id} 为 NOT NULL，dto.ncrId 必填且须指向已存在的不合格品处理单，
     * 否则抛 {@code ServiceException}（不落库）。
     * </p>
     */
    Long create(HoldCreateDTO dto, Long userId);

    /** 不合格单自动冻结（NCR 数量默认全冻） */
    Long createAutoHold(Nonconformance ncr, Long userId);

    void release(HoldReleaseDTO dto, Long userId);

    void cancel(Long holdId, String reason, Long userId);
}
