package com.bory.sop.service;

import java.util.List;
import java.util.Set;

import com.bory.sop.domain.SopReview;
import com.bory.sop.domain.dto.SopReviewDecision;

/**
 * 审核记录服务（§3.1.6/§5）：追加式记录 + 多阶段顺序 + 审核人≠提交人 + 哈希断言。
 */
public interface ISopReviewService
{
    /** SUBMIT 首行占位：冻结策略快照与提交快照（§4.2 SUBMIT 附加动作）。 */
    void recordSubmit(Long versionId, Long round, SopReview frozenHead, Long operatorId);

    /**
     * 审核决定（APPROVE 非末轮/末轮、REJECT/RETURN→DRAFT）。
     *
     * @param reviewerRoles 审核人角色 key 集合（服务端解析，前端隐藏不构成安全控制）
     */
    void decide(Long versionId, SopReviewDecision decision, Long reviewerId, Set<String> reviewerRoles);

    List<SopReview> listByVersion(Long versionId);
}
