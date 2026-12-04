package com.bory.qc.service;

import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.qc.domain.QcNcr;
import com.bory.qc.domain.dto.QcNcrDisposeDTO;

/**
 * 不合格品单服务：列表、详情、轻量评审流与处置
 * <p>
 * 评审流：OPEN → REVIEWING → DISPOSING → CLOSED；处置允许从任一未关闭状态直接提交，
 * 不做强制审批闸门（V1 不做 MRB 会签，design 1.2）。
 * 处置与 HOLD 库存转换同事务完成。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public interface IQcNcrService
{
    /**
     * 不合格品单分页列表
     */
    IPage<QcNcr> selectNcrPage(Page<QcNcr> page, QcNcr query);

    /**
     * 不合格品单详情
     */
    QcNcr selectNcrById(Long id);

    /**
     * 提交评审：OPEN → REVIEWING
     */
    void submitReview(Long id, String operator);

    /**
     * 审批通过：REVIEWING → DISPOSING（进入待处置）
     */
    void approveReview(Long id, String operator);

    /**
     * 审批驳回：REVIEWING → OPEN
     */
    void rejectReview(Long id, String operator);

    /**
     * 处置并关闭：按处置方式转换 HOLD 库存，回写处置信息并关闭单据
     */
    void dispose(QcNcrDisposeDTO dto, String operator);

    /**
     * 顶部统计：各状态数量与未关闭冻结总量
     */
    Map<String, Object> selectStats();
}
