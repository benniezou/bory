package com.bory.sop.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopReviewPolicy;
import com.bory.sop.domain.SopReviewPolicyStage;

/**
 * 审核策略服务（§5）：三层解析（分类×风险 → 分类通配 → DEFAULT）+ 策略快照序列化。
 */
public interface ISopReviewPolicyService
{
    IPage<SopReviewPolicy> page(int pageNum, int pageSize);

    List<SopReviewPolicyStage> listStages(Long policyId);

    Long save(SopReviewPolicy policy, List<SopReviewPolicyStage> stages, Long operatorId);

    void update(SopReviewPolicy policy, List<SopReviewPolicyStage> stages, Long operatorId);

    /**
     * 三层解析（提交审核时执行一次）；三层都查不到抛业务异常（生成管理待办由通知侧承接）。
     */
    SopReviewPolicy resolveFor(SopMaster master);

    /** 冻结快照 JSON（policy_id + 阶段序列），落 sop_review.policy_snapshot。 */
    String buildSnapshotJson(SopReviewPolicy policy, List<SopReviewPolicyStage> stages);
}
