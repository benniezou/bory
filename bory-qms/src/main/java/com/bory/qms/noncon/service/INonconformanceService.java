package com.bory.qms.noncon.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qms.Inspection.domain.InspectionOrder;
import com.bory.qms.Inspection.domain.InspectionTask;
import com.bory.qms.noncon.domain.Nonconformance;
import com.bory.qms.domain.dto.QmsDtos.ActionCompleteDTO;
import com.bory.qms.domain.dto.QmsDtos.DispositionApproveDTO;
import com.bory.qms.domain.dto.QmsDtos.DispositionCreateDTO;
import com.bory.qms.domain.dto.QmsDtos.NcrCreateDTO;

/**
 * 不合格品管理（NCR/处置决定/处置执行/关闭）
 *
 * @author bory
 * @date 2026-12-09
 */
public interface INonconformanceService
{
    IPage<Nonconformance> selectPage(Page<Nonconformance> page, Nonconformance query);

    Map<String, Object> detail(Long id);

    Nonconformance get(Long id);

    List<Nonconformance> selectByOrder(Long orderId);

    /** 手工登记不合格单 */
    Long create(NcrCreateDTO dto, Long userId);

    /** 检验确认不合格时自动生成（同事务，含自动冻结） */
    Long createFromInspection(InspectionTask task, InspectionOrder order, String failReason, Long userId);

    Long addDisposition(DispositionCreateDTO dto, Long userId);

    void approveDisposition(DispositionApproveDTO dto, Long userId);

    Long addAction(Long dispositionId, Long userId);

    void completeAction(ActionCompleteDTO dto, Long userId);

    /** 关闭：处置完成 + 数量闭合 + 无活动冻结 */
    void close(Long id, Long userId);

    void cancel(Long id, String reason, Long userId);
}
