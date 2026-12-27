package com.bory.sop.service.impl;

import java.util.Date;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.event.BoryDomainEventBus;
import com.bory.common.exception.ServiceException;
import com.bory.common.support.BusinessNumberGenerator;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.sop.domain.SopContentSnapshot;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopMedia;
import com.bory.sop.domain.SopRelease;
import com.bory.sop.domain.SopStep;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.dto.SopPublishRequest;
import com.bory.sop.domain.enums.SopVersionEvent;
import com.bory.sop.domain.enums.SopVersionStatus;
import com.bory.sop.domain.event.SopVersionLifecycleEvent;
import com.bory.sop.domain.vo.SopPublishResultVO;
import com.bory.sop.mapper.SopMasterMapper;
import com.bory.sop.mapper.SopMediaMapper;
import com.bory.sop.mapper.SopReleaseMapper;
import com.bory.sop.mapper.SopStepMapper;
import com.bory.sop.mapper.SopVersionMapper;
import com.bory.sop.service.ISopContentSnapshotService;
import com.bory.sop.service.ISopReleaseService;
import com.bory.sop.support.SopConstants;
import com.bory.sop.support.SopVersionStateMachine;

/**
 * 发布服务实现（§6.1 T1）：单事务、sop_master 行锁锚点，10 步固定顺序——
 * ①行锁主档 ②重读版本防绕过状态机 ③发布前置校验（REVIEWING+审核通过+原因/区间）
 * ④I2 区间求交（SCHEDULED 有交即拒；唯一 EFFECTIVE 交=被顶替旧版）
 * ⑤canonical 哈希断言（内容自提交后漂移即拒）+快照复用
 * ⑥sop_release uk(version_id)/uk(request_key) 幂等（命中返回"已发布"）
 * ⑦EFFECTIVE/SCHEDULED 判定（effective&lt;=now？）
 * ⑧即时生效：旧版 SUPERSEDED（expire 截断+留痕）；定时生效：顶替推迟到 T2
 * ⑨更新主档当前有效指针（G2-1：SCHEDULED 不进指针）
 * ⑩领域事件外发（签收过期/通知/影响分析全部异步，G08 绝不并入本事务）。
 */
@Service
public class SopReleaseServiceImpl implements ISopReleaseService
{
    @Autowired
    private SopMasterMapper masterMapper;

    @Autowired
    private SopVersionMapper versionMapper;

    @Autowired
    private SopStepMapper stepMapper;

    @Autowired
    private SopMediaMapper mediaMapper;

    @Autowired
    private SopReleaseMapper releaseMapper;

    @Autowired
    private ISopContentSnapshotService snapshotService;

    @Autowired
    private BusinessNumberGenerator numberGenerator;

    @Autowired
    private BoryDomainEventBus eventBus;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SopPublishResultVO publish(Long versionId, SopPublishRequest request, Long operatorId)
    {
        SopVersion probe = versionMapper.selectById(versionId);
        if (probe == null)
        {
            throw new ServiceException("SOP 版本不存在: " + versionId);
        }

        // 幂等提前返回（发布成功重试/双击）：uk(version_id) 命中
        SopRelease existed = releaseMapper.selectOne(Wrappers.<SopRelease>lambdaQuery()
                .eq(SopRelease::getVersionId, versionId), false);
        String requestKey = request == null || request.getRequestKey() == null || request.getRequestKey().isBlank()
                ? null : request.getRequestKey().trim();
        if (existed == null && requestKey != null)
        {
            existed = releaseMapper.selectOne(Wrappers.<SopRelease>lambdaQuery()
                    .eq(SopRelease::getRequestKey, requestKey), false);
            if (existed != null)
            {
                throw new ServiceException("requestKey 已被其它版本发布使用: " + requestKey);
            }
        }
        if (existed != null)
        {
            if (!SopConstants.RELEASE_PUBLISHED.equals(existed.getReleaseStatus()))
            {
                throw new ServiceException("该版本发布记录状态异常: " + existed.getReleaseStatus());
            }
            SopPublishResultVO vo = new SopPublishResultVO();
            vo.setReleaseId(existed.getId());
            vo.setReleaseCode(existed.getReleaseCode());
            SopVersion v = versionMapper.selectById(versionId);
            vo.setVersionStatus(v == null ? null : v.getVersionStatus());
            vo.setAlreadyReleased(true);
            vo.setMessage("已发布（幂等返回）");
            return vo;
        }

        // ① 行锁主档：同 sop 发布串行化的唯一锚点
        SopMaster master = masterMapper.selectForUpdate(probe.getSopId());
        if (master == null)
        {
            throw new ServiceException("SOP 主档不存在: " + probe.getSopId());
        }
        // ② 锁内重读版本（防并发绕过状态机）
        SopVersion version = versionMapper.selectForUpdate(versionId);
        SopVersionStateMachine.requireAllowed(SopVersionEvent.PUBLISH,
                SopVersionStatus.valueOf(version.getVersionStatus()));
        // ③ 发布前置校验
        if (version.getApprovedTime() == null)
        {
            throw new ServiceException("全部审核阶段通过后方可发布（缺少 approved_time）");
        }
        if (version.getEffectiveTime() == null)
        {
            throw new ServiceException("生效时间缺失，无法发布");
        }
        if (version.getExpireTime() != null && !version.getExpireTime().after(version.getEffectiveTime()))
        {
            throw new ServiceException("失效时间必须晚于生效时间");
        }
        // ④ I2 区间求交：SCHEDULED 有交即拒；EFFECTIVE 有交=本次要顶替的旧版
        List<SopVersion> overlaps = versionMapper.selectOverlapping(master.getId(),
                version.getEffectiveTime(), version.getExpireTime(), versionId);
        Long previousVersionId = null;
        for (SopVersion o : overlaps)
        {
            if (SopVersionStatus.SCHEDULED.name().equals(o.getVersionStatus()))
            {
                throw new ServiceException("存在生效区间相交的待生效版本（I2 拒绝，不自动合并）: "
                        + o.getVersionNo() + " [" + o.getEffectiveTime() + ", " + o.getExpireTime() + ")");
            }
            previousVersionId = o.getId();
        }
        // ⑤ canonical 哈希断言：提交后任何内容漂移都必须重新走审核
        List<SopStep> steps = stepMapper.selectList(Wrappers.<SopStep>lambdaQuery()
                .eq(SopStep::getVersionId, versionId).orderByAsc(SopStep::getStepNo));
        if (steps.isEmpty())
        {
            throw new ServiceException("无步骤内容，禁止发布");
        }
        List<SopMedia> medias = mediaMapper.selectList(Wrappers.<SopMedia>lambdaQuery()
                .eq(SopMedia::getVersionId, versionId).orderByAsc(SopMedia::getSortNo));
        String liveHash = SopVersionServiceImpl.canonicalHash(master, version, steps, medias);
        if (version.getContentHash() == null || !version.getContentHash().equals(liveHash))
        {
            throw new ServiceException("内容自提交审核后发生漂移（哈希不一致），必须退回后重新提交审核");
        }
        SopContentSnapshot snapshot = snapshotService.getById(version.getSnapshotId());
        if (snapshot == null || !liveHash.equals(snapshot.getContentHash()))
        {
            throw new ServiceException("快照行与哈希不一致（数据异常）: snapshotId=" + version.getSnapshotId());
        }

        Date now = new Date();
        boolean immediate = !version.getEffectiveTime().after(now);
        String targetStatus = immediate ? SopVersionStatus.EFFECTIVE.name() : SopVersionStatus.SCHEDULED.name();

        // ⑥ 发布记录（release_code 走编码中心；uk 并发兜底由唯一键冲突显性抛出）
        SopRelease release = new SopRelease();
        release.setReleaseCode(numberGenerator.next(SopConstants.NUMBER_SOP_RELEASE, master.getId()));
        release.setVersionId(versionId);
        String releaseType = request == null || request.getReleaseType() == null
                ? null : request.getReleaseType().toUpperCase();
        if (releaseType == null)
        {
            releaseType = version.getRollbackFromVersionId() != null
                    ? SopConstants.RELEASE_ROLLBACK : SopConstants.RELEASE_NORMAL;
        }
        if (!SopConstants.RELEASE_NORMAL.equals(releaseType)
                && !SopConstants.RELEASE_EMERGENCY.equals(releaseType)
                && !SopConstants.RELEASE_ROLLBACK.equals(releaseType))
        {
            throw new ServiceException("非法发布类型: " + releaseType);
        }
        release.setReleaseType(releaseType);
        release.setReleaseStatus(SopConstants.RELEASE_PUBLISHED);
        release.setPreviousVersionId(immediate ? previousVersionId : null);
        release.setSnapshotId(snapshot.getId());
        release.setContentHash(liveHash);
        release.setEffectiveTime(version.getEffectiveTime());
        release.setExpireTime(version.getExpireTime());
        release.setRequestKey(requestKey);
        release.setPublishedBy(operatorId);
        release.setPublishedTime(now);
        releaseMapper.insert(release);

        // ⑦ 版本进入 EFFECTIVE/SCHEDULED（I3：仅此事务与 T2 推动该迁移）
        SopVersion patch = new SopVersion();
        patch.setId(versionId);
        patch.setVersionStatus(targetStatus);
        patch.setPublishedTime(now);
        patch.setVersion(version.getVersion());
        OptimisticLockUtils.checkUpdated(versionMapper.updateById(patch), "SOP 发布状态迁移");

        if (immediate)
        {
            // ⑧ 旧版顶替：EFFECTIVE→SUPERSEDED，expire 截断至新生效时刻
            if (previousVersionId != null)
            {
                versionMapper.supersedeOnPublish(master.getId(), versionId, version.getEffectiveTime());
            }
            // ⑨ 主档当前有效指针切换
            OptimisticLockUtils.checkUpdated(
                    masterMapper.updateEffectivePointer(master.getId(), versionId), "SOP 主档指针切换");
        }
        // SCHEDULED：不动旧版、不进指针（G2-1），到期由 T2 顶替

        // ⑩ 事件外发：通知/影响分析/签收基线准备均异步；签收过期绝不进本事务（G08）
        eventBus.publishEvent(new SopVersionLifecycleEvent(SopConstants.EVENT_VERSION_PUBLISHED,
                master.getId(), versionId, operatorId, now));

        SopPublishResultVO vo = new SopPublishResultVO();
        vo.setReleaseId(release.getId());
        vo.setReleaseCode(release.getReleaseCode());
        vo.setVersionStatus(targetStatus);
        vo.setAlreadyReleased(false);
        vo.setMessage(immediate ? "已发布并生效" : "已发布，预定 " + version.getEffectiveTime() + " 自动生效");
        return vo;
    }
}
