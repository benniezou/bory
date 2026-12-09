package com.bory.qms.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qms.domain.QmNonconformance;
import com.bory.qms.domain.QmQualityHold;
import com.bory.qms.domain.dto.QmsDtos.HoldCreateDTO;
import com.bory.qms.domain.dto.QmsDtos.HoldReleaseDTO;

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

    Long create(HoldCreateDTO dto, Long userId);

    /** 不合格单自动冻结（NCR 数量默认全冻） */
    Long createAutoHold(QmNonconformance ncr, Long userId);

    void release(HoldReleaseDTO dto, Long userId);

    void cancel(Long holdId, String reason, Long userId);
}
