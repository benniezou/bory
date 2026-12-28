package com.bory.sop.service.impl;

import java.util.Date;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.event.BoryDomainEventBus;
import com.bory.common.exception.ServiceException;
import com.bory.common.json.BoryJson;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.sop.domain.SopContentSnapshot;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopMedia;
import com.bory.sop.domain.SopReview;
import com.bory.sop.domain.SopReviewPolicy;
import com.bory.sop.domain.SopStep;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.dto.SopNewVersionRequest;
import com.bory.sop.domain.dto.SopResumeRequest;
import com.bory.sop.domain.dto.SopRetireRequest;
import com.bory.sop.domain.dto.SopSuspendRequest;
import com.bory.sop.domain.dto.SopVersionUpdateRequest;
import com.bory.sop.domain.enums.SopVersionEvent;
import com.bory.sop.domain.enums.SopVersionStatus;
import com.bory.sop.domain.event.SopVersionLifecycleEvent;
import com.bory.sop.domain.vo.SopVersionDetailVO;
import com.bory.sop.mapper.SopMasterMapper;
import com.bory.sop.mapper.SopMediaMapper;
import com.bory.sop.mapper.SopReviewMapper;
import com.bory.sop.mapper.SopStepMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.service.ISopContentSnapshotService;
import com.bory.sop.service.ISopReviewPolicyService;
import com.bory.sop.service.ISopReviewService;
import com.bory.sop.service.ISopVersionService;
import com.bory.sop.support.SopCanonicalContent;
import com.bory.sop.support.SopConstants;
import com.bory.sop.support.SopVersionStateMachine;
import tools.jackson.databind.JsonNode;

/**
 * 版本状态机命令服务实现（§4）。
 * <p>I3：状态列只能通过本服务的方法迁移；实体不暴露状态字段的通用更新入口，
 * Controller 侧的 PUT 仅允许 DRAFT 内容编辑（saveSteps/saveMedias），改状态一律走命令端点。</p>
 */
@Service
public class SopVersionServiceImpl implements ISopVersionService
{
    @Autowired
    private SopVersionMapper versionMapper;

    @Autowired
    private SopMasterMapper masterMapper;

    @Autowired
    private SopStepMapper stepMapper;

    @Autowired
    private SopMediaMapper mediaMapper;

    @Autowired
    private SopReviewMapper reviewMapper;

    @Autowired
    private ISopContentSnapshotService snapshotService;

    @Autowired
    private ISopReviewPolicyService policyService;

    @Autowired
    private ISopReviewService reviewService;

    @Autowired
    private BoryDomainEventBus eventBus;

    @Override
    public List<SopVersion> listBySop(Long sopId)
    {
        return versionMapper.selectList(Wrappers.<SopVersion>lambdaQuery()
                .eq(SopVersion::getSopId, sopId)
                .orderByDesc(SopVersion::getVersionSeq));
    }

    @Override
    public SopVersion get(Long versionId)
    {
        SopVersion version = versionMapper.selectById(versionId);
        if (version == null)
        {
            throw new ServiceException("SOP 版本不存在: " + versionId);
        }
        return version;
    }

    @Override
    public SopVersionDetailVO detail(Long versionId)
    {
        SopVersion version = get(versionId);
        SopVersionDetailVO vo = new SopVersionDetailVO();
        vo.setVersion(version);
        vo.setSteps(listSteps(versionId));
        vo.setMedia(listMedias(versionId));
        List<SopReview> reviews = reviewService.listByVersion(versionId);
        vo.setReviews(reviews);
        int round = currentRound(reviews);
        vo.setReviewRound(round == 0 ? null : round);
        SopReview head = headOf(reviews, round);
        vo.setPolicySnapshot(head == null ? null : head.getPolicySnapshot());
        vo.setCurrentStage(resolveCurrentStage(head, reviews, round));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createDraft(Long sopId, SopNewVersionRequest request, Long operatorId)
    {
        SopMaster master = masterMapper.selectById(sopId);
        if (master == null)
        {
            throw new ServiceException("SOP 主档不存在: " + sopId);
        }
        Long rollbackFromId = request == null ? null : request.getRollbackFromVersionId();
        Long sourceId = request == null ? null : request.getSourceVersionId();
        SopVersion base = null;
        if (rollbackFromId != null)
        {
            base = get(rollbackFromId);
            requireSameSop(base, sopId);
        }
        else if (sourceId != null)
        {
            base = get(sourceId);
            requireSameSop(base, sopId);
        }
        else
        {
            // 默认基于最新版本（含已废止版本内容复制，草稿不受源版本状态影响）
            List<SopVersion> all = listBySop(sopId);
            base = all.isEmpty() ? null : all.get(0);
        }
        Integer maxSeq = versionMapper.selectMaxVersionSeq(sopId);
        int seq = (maxSeq == null ? 0 : maxSeq) + 1;

        SopVersion draft = new SopVersion();
        draft.setSopId(sopId);
        draft.setVersionSeq(seq);
        // 决策：version_no "V{seq}.0" 由应用侧渲染，不占编码中心规则（跨版本递增语义非流水号）
        draft.setVersionNo("V" + seq + ".0");
        draft.setVersionStatus(SopVersionStatus.DRAFT.name());
        draft.setSourceVersionId(base == null ? null : base.getId());
        draft.setRollbackFromVersionId(rollbackFromId);
        draft.setChangeReason(request == null ? null : request.getChangeReason());
        versionMapper.insert(draft);

        boolean copy = base != null && (request == null || request.getCopyContent() == null
                || Boolean.TRUE.equals(request.getCopyContent()));
        if (copy)
        {
            for (SopStep step : listSteps(base.getId()))
            {
                step.setId(null);
                step.setVersionId(draft.getId());
                step.setVersion(null);
                stepMapper.insert(step);
            }
            for (SopMedia media : listMedias(base.getId()))
            {
                media.setId(null);
                media.setVersionId(draft.getId());
                media.setVersion(null);
                mediaMapper.insert(media);
            }
        }
        return draft.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveSteps(Long versionId, List<SopStep> steps, Long operatorId)
    {
        requireDraft(versionId, "步骤编辑");
        // 全量替换：先逻辑删除旧行，再按提交顺序重插
        stepMapper.delete(Wrappers.<SopStep>lambdaQuery().eq(SopStep::getVersionId, versionId));
        steps = steps == null ? List.of() : steps;
        for (int i = 0; i < steps.size(); i++)
        {
            SopStep step = steps.get(i);
            if (step.getStepNo() == null)
            {
                throw new ServiceException("步骤序号不能为空");
            }
            if (steps.stream().filter(s -> s.getStepNo().equals(step.getStepNo())).count() > 1)
            {
                throw new ServiceException("步骤序号重复: " + step.getStepNo());
            }
            if ("PARAMETER".equals(step.getStepType()))
            {
                if (step.getLowerLimit() != null && step.getUpperLimit() != null
                        && step.getLowerLimit().compareTo(step.getUpperLimit()) > 0)
                {
                    throw new ServiceException("参数下限不能大于上限: stepNo=" + step.getStepNo());
                }
            }
            else
            {
                // 非参数步清空参数终态列（PM-68C D09：列按类型置空，不残留）
                step.setParamCode(null);
                step.setParamName(null);
                step.setLowerLimit(null);
                step.setUpperLimit(null);
                step.setUnit(null);
                step.setPrecisionScale(null);
                step.setTolerance(null);
            }
            if ("QMS_REFERENCE".equals(step.getStepType()) && step.getQmsPlanId() == null)
            {
                throw new ServiceException("质检引用步骤必须携带 qmsPlanId（只引用不复制检验项）");
            }
            step.setId(null);
            step.setVersionId(versionId);
            stepMapper.insert(step);
        }
        touchVersion(versionId, operatorId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveMedias(Long versionId, List<SopMedia> medias, Long operatorId)
    {
        requireDraft(versionId, "资料编辑");
        mediaMapper.delete(Wrappers.<SopMedia>lambdaQuery().eq(SopMedia::getVersionId, versionId));
        medias = medias == null ? List.of() : medias;
        for (SopMedia media : medias)
        {
            if (media.getFileId() == null)
            {
                throw new ServiceException("资料必须挂接 DMS fileId（文件本体走 sop:standard:media 上传）");
            }
            media.setId(null);
            media.setVersionId(versionId);
            media.setUploadedBy(operatorId);
            mediaMapper.insert(media);
        }
        touchVersion(versionId, operatorId);
    }

    /**
     * 仅 DRAFT 可改版本属性（非空字段覆盖）；送审必填的 effective_time 由此入口写入。
     * 区间校验与 submit 同口径（左闭右开）。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateVersionAttrs(Long versionId, SopVersionUpdateRequest request, Long operatorId)
    {
        SopVersion version = get(versionId);
        if (!SopVersionStatus.DRAFT.name().equals(version.getVersionStatus()))
        {
            throw new ServiceException("版本属性修改仅允许在 DRAFT 状态进行，当前状态: " + version.getVersionStatus());
        }
        java.util.Date effective = request != null && request.getEffectiveTime() != null
                ? request.getEffectiveTime() : version.getEffectiveTime();
        java.util.Date expire = request != null && request.getExpireTime() != null
                ? request.getExpireTime() : version.getExpireTime();
        if (expire != null && effective != null && !expire.after(effective))
        {
            throw new ServiceException("失效时间必须晚于生效时间（区间左闭右开）");
        }
        SopVersion patch = new SopVersion();
        patch.setId(versionId);
        if (request != null)
        {
            patch.setEffectiveTime(request.getEffectiveTime());
            patch.setExpireTime(request.getExpireTime());
            patch.setChangeReason(request.getChangeReason());
        }
        versionMapper.updateById(patch);
        touchVersion(versionId, operatorId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long versionId, Long operatorId)
    {
        SopVersion version = get(versionId);
        SopVersionStatus from = SopVersionStatus.valueOf(version.getVersionStatus());
        SopVersionStateMachine.requireAllowed(SopVersionEvent.SUBMIT, from);
        if (version.getEffectiveTime() == null)
        {
            throw new ServiceException("提交审核前必须设定生效时间（effective_time 必填）");
        }
        if (version.getExpireTime() != null && !version.getExpireTime().after(version.getEffectiveTime()))
        {
            throw new ServiceException("失效时间必须晚于生效时间（区间左闭右开）");
        }
        List<SopStep> steps = listSteps(versionId);
        if (steps.isEmpty())
        {
            throw new ServiceException("无步骤内容，禁止提交审核");
        }
        SopMaster master = masterMapper.selectById(version.getSopId());
        if (master == null)
        {
            throw new ServiceException("SOP 主档不存在: " + version.getSopId());
        }

        // canonical 内容快照（提交冻结；发布时断言哈希一致，审核期任何漂移都会暴露）
        SopContentSnapshot snapshot = snapshotService.buildAndPersist(master, version, steps,
                listMedias(versionId), SopConstants.SNAPSHOT_FROM_SUBMIT, operatorId);

        // 三层解析审核策略并冻结快照（提交后策略变更不影响在审轮次）
        SopReviewPolicy policy = policyService.resolveFor(master);
        String policySnapshot = policyService.buildSnapshotJson(policy,
                policyService.listStages(policy.getId()));

        int round = maxRound(versionId) + 1;
        SopReview frozenHead = new SopReview();
        frozenHead.setPolicyId(policy.getId());
        frozenHead.setPolicySnapshot(policySnapshot);
        frozenHead.setSnapshotId(snapshot.getId());
        reviewService.recordSubmit(versionId, (long) round, frozenHead, operatorId);

        SopVersion patch = new SopVersion();
        patch.setId(versionId);
        patch.setVersionStatus(SopVersionStatus.REVIEWING.name());
        patch.setSubmittedBy(operatorId);
        patch.setSubmittedTime(new Date());
        patch.setSnapshotId(snapshot.getId());
        patch.setContentHash(snapshot.getContentHash());
        patch.setSnapshotSchemaVersion(snapshot.getSnapshotSchemaVersion());
        patch.setSnapshotHash(snapshot.getContentHash());
        patch.setSnapshotTime(new Date());
        patch.setVersion(version.getVersion());
        OptimisticLockUtils.checkUpdated(versionMapper.updateById(patch), "SOP 版本提交");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void suspend(Long versionId, SopSuspendRequest request, Long operatorId)
    {
        SopVersion version = get(versionId);
        SopVersionStatus from = SopVersionStatus.valueOf(version.getVersionStatus());
        SopVersionStateMachine.requireAllowed(SopVersionEvent.SUSPEND, from);
        if (request == null || request.getReason() == null || request.getReason().isBlank())
        {
            throw new ServiceException("暂停原因必填");
        }
        SopVersion patch = new SopVersion();
        patch.setId(versionId);
        patch.setVersionStatus(SopVersionStatus.SUSPENDED.name());
        patch.setSuspendedBy(operatorId);
        patch.setSuspendedTime(new Date());
        patch.setSuspendReason(request.getReason());
        patch.setVersion(version.getVersion());
        // T1 边界 2：暂停不动主档当前有效指针
        OptimisticLockUtils.checkUpdated(versionMapper.updateById(patch), "SOP 版本暂停");
        // 在途未过期签收由 T3 异步过期（G08），此处只发事件
        eventBus.publishEvent(new SopVersionLifecycleEvent(SopConstants.EVENT_VERSION_SUSPENDED,
                version.getSopId(), versionId, operatorId, new Date()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resume(Long versionId, SopResumeRequest request, Long operatorId)
    {
        SopVersion version = get(versionId);
        SopVersionStatus from = SopVersionStatus.valueOf(version.getVersionStatus());
        SopVersionStateMachine.requireAllowed(SopVersionEvent.RESUME, from);
        // G07 情形①：内容错误类暂停禁止恢复，必须走新版本修订
        if (version.getSuspendReason() != null
                && version.getSuspendReason().startsWith(SopConstants.SUSPEND_REASON_CONTENT_ERROR_PREFIX))
        {
            throw new ServiceException("内容错误类暂停不允许恢复，请创建新版本（G07）");
        }
        // G07 情形②：非内容错误暂停需确认新一轮审核后方可恢复
        if (request == null || !request.isNewReviewRoundConfirmed())
        {
            throw new ServiceException("恢复前必须确认将进入新一轮审核（newReviewRoundConfirmed=true，G07）");
        }
        Date now = new Date();
        if (version.getExpireTime() != null && !version.getExpireTime().after(now))
        {
            throw new ServiceException("版本有效区间已过，不允许恢复，请发布新版本");
        }
        boolean due = !version.getEffectiveTime().after(now);
        String target = due ? SopVersionStatus.EFFECTIVE.name() : SopVersionStatus.SCHEDULED.name();
        if (due)
        {
            // I1 防双生效：暂停期间若同主档已发布其它有效版本，禁止直接恢复为生效
            SopMaster master = masterMapper.selectById(version.getSopId());
            if (master != null && master.getCurrentEffectiveVersionId() != null
                    && !master.getCurrentEffectiveVersionId().equals(versionId))
            {
                throw new ServiceException("该 SOP 已由其它版本生效，不允许恢复此版本为生效中，请创建新版本顶替");
            }
        }
        SopVersion patch = new SopVersion();
        patch.setId(versionId);
        patch.setVersionStatus(target);
        patch.setVersion(version.getVersion());
        OptimisticLockUtils.checkUpdated(versionMapper.updateById(patch), "SOP 版本恢复");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void retire(Long versionId, SopRetireRequest request, Long operatorId)
    {
        SopVersion version = get(versionId);
        SopVersionStatus from = SopVersionStatus.valueOf(version.getVersionStatus());
        SopVersionStateMachine.requireAllowed(SopVersionEvent.RETIRE, from);
        if (request == null || request.getReason() == null || request.getReason().isBlank())
        {
            throw new ServiceException("废止原因必填");
        }
        SopVersion patch = new SopVersion();
        patch.setId(versionId);
        patch.setVersionStatus(SopVersionStatus.RETIRED.name());
        patch.setRemark(request.getReason());
        patch.setVersion(version.getVersion());
        OptimisticLockUtils.checkUpdated(versionMapper.updateById(patch), "SOP 版本废止");

        // 指针兜底清理（理论上 SUPERSEDED/非生效态不指向它，防御性置空）
        SopMaster master = masterMapper.selectById(version.getSopId());
        if (master != null && versionId.equals(master.getCurrentEffectiveVersionId()))
        {
            masterMapper.updateEffectivePointer(master.getId(), null);
        }
        // 在途签收由 T3 异步过期；规则侧 STALE 消费在 ESOP 线
        eventBus.publishEvent(new SopVersionLifecycleEvent(SopConstants.EVENT_VERSION_RETIRED,
                version.getSopId(), versionId, operatorId, new Date()));
    }

    @Override
    public SopContentSnapshot getSnapshot(Long versionId)
    {
        SopVersion version = get(versionId);
        if (version.getSnapshotId() == null)
        {
            throw new ServiceException("该版本尚无内容快照（提交审核后生成）");
        }
        return snapshotService.getById(version.getSnapshotId());
    }

    @Override
    public SopContentSnapshot getEffectiveSnapshot(Long versionId)
    {
        SopVersion version = get(versionId);
        if (!SopVersionStatus.EFFECTIVE.name().equals(version.getVersionStatus()))
        {
            throw new ServiceException("仅当前生效版本可查看内容，当前状态: " + version.getVersionStatus());
        }
        return getSnapshot(versionId);
    }

    @Override
    public List<SopStep> listSteps(Long versionId)
    {
        return stepMapper.selectList(Wrappers.<SopStep>lambdaQuery()
                .eq(SopStep::getVersionId, versionId)
                .orderByAsc(SopStep::getStepNo));
    }

    @Override
    public List<SopMedia> listMedias(Long versionId)
    {
        return mediaMapper.selectList(Wrappers.<SopMedia>lambdaQuery()
                .eq(SopMedia::getVersionId, versionId)
                .orderByAsc(SopMedia::getSortNo));
    }

    // ---------------- helpers ----------------

    private void requireDraft(Long versionId, String action)
    {
        SopVersion version = get(versionId);
        if (!SopVersionStatus.DRAFT.name().equals(version.getVersionStatus()))
        {
            throw new ServiceException(action + "仅允许在 DRAFT 状态进行，当前状态: " + version.getVersionStatus());
        }
    }

    /** REVIEWING 状态允许编辑内容列的入口不存在；此处仅刷新审计列（updateById 自动带 update_time）。 */
    private void touchVersion(Long versionId, Long operatorId)
    {
        SopVersion version = get(versionId);
        SopVersion patch = new SopVersion();
        patch.setId(versionId);
        patch.setChangeReason(version.getChangeReason());
        patch.setVersion(version.getVersion());
        OptimisticLockUtils.checkUpdated(versionMapper.updateById(patch), "SOP 版本内容保存");
    }

    private void requireSameSop(SopVersion version, Long sopId)
    {
        if (!sopId.equals(version.getSopId()))
        {
            throw new ServiceException("源版本不属于该 SOP: versionId=" + version.getId());
        }
    }

    private int maxRound(Long versionId)
    {
        List<SopReview> reviews = reviewMapper.selectList(Wrappers.<SopReview>lambdaQuery()
                .eq(SopReview::getVersionId, versionId)
                .orderByDesc(SopReview::getReviewRound)
                .last("LIMIT 1"));
        return reviews.isEmpty() || reviews.get(0).getReviewRound() == null ? 0 : reviews.get(0).getReviewRound();
    }

    static int currentRound(List<SopReview> reviews)
    {
        int round = 0;
        for (SopReview r : reviews)
        {
            if (r.getReviewRound() != null && r.getReviewRound() > round)
            {
                round = r.getReviewRound();
            }
        }
        return round;
    }

    static SopReview headOf(List<SopReview> reviews, int round)
    {
        for (SopReview r : reviews)
        {
            if (Integer.valueOf(round).equals(r.getReviewRound())
                    && SopConstants.SUBMITTED.equals(r.getReviewResult()))
            {
                return r;
            }
        }
        return null;
    }

    /** 当前阶段：本轮快照 stages 中第一个尚无 APPROVED 决策行的阶段；全部通过返回 null。 */
    static String resolveCurrentStage(SopReview head, List<SopReview> reviews, int round)
    {
        if (head == null || head.getPolicySnapshot() == null)
        {
            return null;
        }
        List<String> stageCodes = stageCodes(head.getPolicySnapshot());
        java.util.Set<String> approved = new java.util.HashSet<>();
        for (SopReview r : reviews)
        {
            if (Integer.valueOf(round).equals(r.getReviewRound())
                    && SopConstants.REVIEW_APPROVED.equals(r.getReviewResult())
                    && r.getReviewOrder() != null && r.getReviewOrder() > 0)
            {
                approved.add(r.getReviewStage());
            }
        }
        for (String code : stageCodes)
        {
            if (!approved.contains(code))
            {
                return code;
            }
        }
        return null;
    }

    static List<String> stageCodes(String policySnapshotJson)
    {
        List<String> codes = new java.util.ArrayList<>();
        try
        {
            JsonNode root = BoryJson.codec().readTree(policySnapshotJson);
            JsonNode stages = root.path("stages");
            if (stages.isArray())
            {
                for (JsonNode s : stages)
                {
                    codes.add(s.path("stageCode").asString(""));
                }
            }
        }
        catch (RuntimeException e)
        {
            throw new ServiceException("策略快照 JSON 解析失败: " + e.getMessage());
        }
        return codes;
    }

    /** 供审核/发布服务复用的哈希断言口径。 */
    static String canonicalHash(SopMaster master, SopVersion version, List<SopStep> steps, List<SopMedia> medias)
    {
        return SopCanonicalContent.sha256Hex(BoryJson.codec().toJson(
                SopCanonicalContent.build(master, version, steps, medias)));
    }
}
