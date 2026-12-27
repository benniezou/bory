package com.bory.sop.service.impl;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.json.BoryJson;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.sop.domain.SopReview;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.dto.SopReviewDecision;
import com.bory.sop.domain.enums.SopVersionEvent;
import com.bory.sop.domain.enums.SopVersionStatus;
import com.bory.sop.mapper.SopReviewMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.service.ISopReviewService;
import com.bory.sop.support.SopConstants;
import com.bory.sop.support.SopVersionStateMachine;
import tools.jackson.databind.JsonNode;

/**
 * 审核记录服务实现（§3.1.6/§5）：
 * <ul>
 *   <li>追加式：sop_review 只 INSERT，永不 UPDATE/DELETE（留痕）；</li>
 *   <li>顺序：本轮当前阶段 = 冻结策略快照 stages 中第一个尚无 APPROVED 行的阶段；
 *       allowSkip=1 的阶段可被后续阶段审核人隐式跳过（不补写占位行——自裁决策）；</li>
 *   <li>审核人≠提交人（含同轮既往决策去重）；</li>
 *   <li>REJECT/RETURN：意见必填 → 版本回 DRAFT（结论不是状态，X02），下一轮 SUBMIT 时 round+1；</li>
 *   <li>末阶段 APPROVED：状态保持 REVIEWING（发布是独立命令，I3），仅写 approved_time。</li>
 * </ul>
 */
@Service
public class SopReviewServiceImpl implements ISopReviewService
{
    @Autowired
    private SopReviewMapper reviewMapper;

    @Autowired
    private SopVersionMapper versionMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recordSubmit(Long versionId, Long round, SopReview frozenHead, Long operatorId)
    {
        List<StageView> stages = parseStages(frozenHead.getPolicySnapshot());
        if (stages.isEmpty())
        {
            throw new ServiceException("策略快照缺少阶段定义，无法冻结审核轮次");
        }
        SopReview head = new SopReview();
        head.setVersionId(versionId);
        head.setReviewRound(round == null ? Integer.valueOf(1) : round.intValue());
        head.setReviewStage(stages.get(0).stageCode);
        head.setReviewOrder(0);
        head.setReviewerId(operatorId);
        head.setReviewResult(SopConstants.SUBMITTED);
        head.setReviewComment("提交占位：冻结策略快照与内容快照");
        head.setReviewTime(new Date());
        head.setSnapshotId(frozenHead.getSnapshotId());
        head.setPolicyId(frozenHead.getPolicyId());
        head.setPolicySnapshot(frozenHead.getPolicySnapshot());
        reviewMapper.insert(head);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void decide(Long versionId, SopReviewDecision decision, Long reviewerId, Set<String> reviewerRoles)
    {
        if (decision == null || decision.getResult() == null)
        {
            throw new ServiceException("审核结论不能为空");
        }
        String result = decision.getResult().toUpperCase();
        SopVersionEvent event = switch (result)
        {
            case SopConstants.REVIEW_APPROVED -> SopVersionEvent.APPROVE;
            case SopConstants.REVIEW_REJECTED -> SopVersionEvent.REJECT;
            case SopConstants.REVIEW_RETURNED -> SopVersionEvent.RETURN;
            default -> throw new ServiceException("非法审核结论: " + decision.getResult()
                    + "（值域 APPROVED/REJECTED/RETURNED）");
        };

        SopVersion version = versionMapper.selectById(versionId);
        if (version == null)
        {
            throw new ServiceException("SOP 版本不存在: " + versionId);
        }
        SopVersionStateMachine.requireAllowed(event, SopVersionStatus.valueOf(version.getVersionStatus()));
        if (version.getContentHash() == null)
        {
            throw new ServiceException("版本缺少提交快照哈希，审核拒绝：数据异常");
        }
        // 审核人≠提交人（服务端强制，前端隐藏不构成安全控制）
        if (reviewerId == null || reviewerId.equals(version.getSubmittedBy()))
        {
            throw new ServiceException("审核人不能是提交人（reviewer≠submitter）");
        }

        int round = reviewMapper.selectList(Wrappers.<SopReview>lambdaQuery()
                        .eq(SopReview::getVersionId, versionId)
                        .orderByDesc(SopReview::getReviewRound)
                        .last("LIMIT 1"))
                .stream().findFirst().map(SopReview::getReviewRound).orElse(0);
        if (round <= 0)
        {
            throw new ServiceException("版本无在审轮次（须先提交审核）");
        }
        List<SopReview> roundRows = reviewMapper.selectList(Wrappers.<SopReview>lambdaQuery()
                .eq(SopReview::getVersionId, versionId)
                .eq(SopReview::getReviewRound, round)
                .orderByAsc(SopReview::getReviewOrder));

        SopReview head = roundRows.isEmpty() ? null : roundRows.get(0);
        List<StageView> stages = parseStages(head == null ? null : head.getPolicySnapshot());
        if (head == null || stages.isEmpty())
        {
            throw new ServiceException("本轮缺少冻结的策略快照，无法审核");
        }
        Set<String> approvedCodes = new HashSet<>();
        for (SopReview r : roundRows)
        {
            if (SopConstants.REVIEW_APPROVED.equals(r.getReviewResult())
                    && r.getReviewOrder() != null && r.getReviewOrder() > 0)
            {
                approvedCodes.add(r.getReviewStage());
            }
        }
        int currentIdx = -1;
        for (int i = 0; i < stages.size(); i++)
        {
            if (!approvedCodes.contains(stages.get(i).stageCode))
            {
                currentIdx = i;
                break;
            }
        }
        if (currentIdx < 0)
        {
            throw new ServiceException("本轮全部阶段已通过，等待发布命令，不再接受审核决策");
        }

        // 定位本次决策归属阶段：当前阶段；或（APPROVED 时）跳过后允许的阶段
        int targetIdx = currentIdx;
        if (event == SopVersionEvent.APPROVE)
        {
            for (int i = currentIdx; i < stages.size(); i++)
            {
                if (matchesReviewer(stages.get(i), reviewerId, reviewerRoles))
                {
                    targetIdx = i;
                    break;
                }
            }
            if (targetIdx != currentIdx)
            {
                // 仅当 currentIdx..targetIdx-1 全部 allowSkip 才允许隐式跳级
                for (int i = currentIdx; i < targetIdx; i++)
                {
                    if (stages.get(i).allowSkip != 1)
                    {
                        throw new ServiceException("审核人身份匹配的阶段之前存在不可跳过阶段: "
                                + stages.get(i).stageCode);
                    }
                }
            }
        }
        StageView stage = stages.get(targetIdx);
        // 去重口径与 uk(version_id, review_round, review_stage, reviewer_id) 对齐
        for (SopReview r : roundRows)
        {
            if (reviewerId.equals(r.getReviewerId()) && stage.stageCode.equals(r.getReviewStage()))
            {
                throw new ServiceException("审核人在该阶段已给出结论，不允许重复决策");
            }
        }
        if (!matchesReviewer(stage, reviewerId, reviewerRoles))
        {
            throw new ServiceException("审核人身份不匹配当前阶段 " + stage.stageCode
                    + "（需角色 " + stage.reviewerRole + " 或指定审核人）");
        }
        if (event != SopVersionEvent.APPROVE
                && (decision.getComment() == null || decision.getComment().isBlank()))
        {
            throw new ServiceException("驳回/退回必须填写审核意见");
        }

        SopReview row = new SopReview();
        row.setVersionId(versionId);
        row.setReviewRound(round);
        row.setReviewStage(stage.stageCode);
        row.setReviewOrder(nextOrder(roundRows));
        row.setReviewerId(reviewerId);
        row.setReviewerRole(stage.reviewerRole);
        row.setReviewResult(result);
        row.setReviewComment(decision.getComment());
        row.setReviewTime(new Date());
        row.setSnapshotId(head.getSnapshotId());
        row.setReviewSnapshotHash(version.getContentHash());
        row.setPolicyId(head.getPolicyId());
        reviewMapper.insert(row);

        if (event == SopVersionEvent.REJECT || event == SopVersionEvent.RETURN)
        {
            SopVersion patch = new SopVersion();
            patch.setId(versionId);
            patch.setVersionStatus(SopVersionStatus.DRAFT.name());
            patch.setVersion(version.getVersion());
            OptimisticLockUtils.checkUpdated(versionMapper.updateById(patch), "审核驳回回草稿");
            return;
        }

        // APPROVED：末阶段通过 → 写 approved_time，状态保持 REVIEWING（发布是独立事务 T1）
        approvedCodes.add(stage.stageCode);
        boolean allPassed = stages.stream().allMatch(s -> approvedCodes.contains(s.stageCode));
        if (allPassed)
        {
            SopVersion patch = new SopVersion();
            patch.setId(versionId);
            patch.setApprovedTime(new Date());
            patch.setVersion(version.getVersion());
            OptimisticLockUtils.checkUpdated(versionMapper.updateById(patch), "审核通过登记");
        }
    }

    @Override
    public List<SopReview> listByVersion(Long versionId)
    {
        return reviewMapper.selectList(Wrappers.<SopReview>lambdaQuery()
                .eq(SopReview::getVersionId, versionId)
                .orderByAsc(SopReview::getReviewRound)
                .orderByAsc(SopReview::getReviewOrder));
    }

    // ---------------- helpers ----------------

    private static int nextOrder(List<SopReview> roundRows)
    {
        int max = 0;
        for (SopReview r : roundRows)
        {
            if (r.getReviewOrder() != null && r.getReviewOrder() > max)
            {
                max = r.getReviewOrder();
            }
        }
        return max + 1;
    }

    private static boolean matchesReviewer(StageView stage, Long reviewerId, Set<String> roles)
    {
        if (stage.reviewerUserId != null && stage.reviewerUserId.equals(reviewerId))
        {
            return true;
        }
        if (stage.reviewerRole == null || stage.reviewerRole.isBlank())
        {
            // 阶段未限定角色时任何非提交审核人都可决策（配合 mustAllPass 的点名语义见交付报告）
            return true;
        }
        return roles != null && roles.contains(stage.reviewerRole);
    }

    record StageView(int stageNo, String stageCode, String reviewerRole, Long reviewerUserId,
            int mustAllPass, int allowSkip)
    {
    }

    static List<StageView> parseStages(String policySnapshotJson)
    {
        List<StageView> stages = new ArrayList<>();
        if (policySnapshotJson == null || policySnapshotJson.isBlank())
        {
            return stages;
        }
        JsonNode root;
        try
        {
            root = BoryJson.codec().readTree(policySnapshotJson);
        }
        catch (RuntimeException e)
        {
            throw new ServiceException("策略快照 JSON 解析失败: " + e.getMessage());
        }
        JsonNode arr = root.path("stages");
        if (arr.isArray())
        {
            for (JsonNode s : arr)
            {
                stages.add(new StageView(
                        s.path("stageNo").asInt(),
                        s.path("stageCode").asText(),
                        s.path("reviewerRole").asString(null),
                        s.path("reviewerUserId").isMissingNode() || s.path("reviewerUserId").isNull()
                                ? null : Long.valueOf(s.path("reviewerUserId").asString()),
                        s.path("mustAllPass").asInt(1),
                        s.path("allowSkip").asInt(0)));
            }
        }
        stages.sort((a, b) -> Integer.compare(a.stageNo, b.stageNo));
        return stages;
    }
}
