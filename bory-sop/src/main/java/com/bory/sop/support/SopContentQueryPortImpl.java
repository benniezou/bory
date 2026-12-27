package com.bory.sop.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.esop.port.SopContentQueryPort;
import com.bory.common.esop.port.SopMasterSummary;
import com.bory.common.esop.port.SopStepView;
import com.bory.common.esop.port.SopVersionView;
import com.bory.sop.domain.SopMaster;
import com.bory.sop.domain.SopStep;
import com.bory.sop.domain.SopVersion;
import com.bory.sop.domain.enums.SopVersionStatus;
import com.bory.sop.mapper.SopMasterMapper;
import com.bory.sop.mapper.SopStepMapper;
import com.bory.sop.mapper.SopVersionMapper;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * ESOP 消费的 SOP 内容只读端口提供方（sop-port-notes 契约）：
 * 悬空返回 null 不抛；当前有效版本仅 EFFECTIVE 且区间左闭右开。
 *
 * @author bory
 * @date 2026-12-28
 */
@Component
public class SopContentQueryPortImpl implements SopContentQueryPort
{
    private final SopMasterMapper masterMapper;
    private final SopVersionMapper versionMapper;
    private final SopStepMapper stepMapper;

    public SopContentQueryPortImpl(SopMasterMapper masterMapper, SopVersionMapper versionMapper, SopStepMapper stepMapper)
    {
        this.masterMapper = masterMapper;
        this.versionMapper = versionMapper;
        this.stepMapper = stepMapper;
    }

    @Override
    public SopMasterSummary findMaster(Long sopId)
    {
        if (sopId == null)
        {
            return null;
        }
        SopMaster master = masterMapper.selectById(sopId);
        if (master == null)
        {
            return null;
        }
        SopMasterSummary summary = new SopMasterSummary();
        summary.setSopId(master.getId());
        summary.setSopCode(master.getSopCode());
        summary.setSopName(master.getSopName());
        summary.setStatus(master.getStatus());
        summary.setRiskLevel(master.getRiskLevel());
        summary.setSafetyFlag(master.getSafetyFlag());
        summary.setOwnerUserId(master.getOwnerUserId());
        summary.setCurrentEffectiveVersionId(master.getCurrentEffectiveVersionId());
        return summary;
    }

    @Override
    public SopVersionView findVersion(Long versionId)
    {
        if (versionId == null)
        {
            return null;
        }
        SopVersion version = versionMapper.selectById(versionId);
        return toView(version);
    }

    @Override
    public SopVersionView findCurrentEffectiveVersion(Long sopId, LocalDateTime at)
    {
        if (sopId == null || at == null)
        {
            return null;
        }
        Date moment = toDate(at);
        SopVersion version = versionMapper.selectOne(new LambdaQueryWrapper<SopVersion>()
                .eq(SopVersion::getSopId, sopId)
                .eq(SopVersion::getVersionStatus, SopVersionStatus.EFFECTIVE.name())
                .le(SopVersion::getEffectiveTime, moment)
                .and(w -> w.isNull(SopVersion::getExpireTime).or().gt(SopVersion::getExpireTime, moment))
                .orderByDesc(SopVersion::getVersionSeq)
                .last("LIMIT 1"));
        return toView(version);
    }

    private SopVersionView toView(SopVersion version)
    {
        if (version == null)
        {
            return null;
        }
        SopVersionView view = new SopVersionView();
        view.setVersionId(version.getId());
        view.setSopId(version.getSopId());
        view.setVersionSeq(version.getVersionSeq());
        view.setVersionNo(version.getVersionNo());
        view.setVersionStatus(version.getVersionStatus());
        view.setEffectiveTime(toLocalDateTime(version.getEffectiveTime()));
        view.setExpireTime(toLocalDateTime(version.getExpireTime()));
        view.setSnapshotId(version.getSnapshotId());
        view.setContentHash(version.getContentHash());
        List<SopStep> steps = stepMapper.selectList(new LambdaQueryWrapper<SopStep>()
                .eq(SopStep::getVersionId, version.getId())
                .orderByAsc(SopStep::getStepNo));
        List<SopStepView> stepViews = new ArrayList<>(steps.size());
        for (SopStep step : steps)
        {
            SopStepView sv = new SopStepView();
            sv.setStepId(step.getId());
            sv.setStepGroup(step.getStepGroup());
            sv.setStepNo(step.getStepNo());
            sv.setStepTitle(step.getStepTitle());
            sv.setStepType(step.getStepType());
            sv.setContentText(step.getContentText());
            sv.setWarningText(step.getWarningText());
            sv.setMustRead(step.getMustRead());
            sv.setConfirmRequired(step.getConfirmRequired());
            sv.setEvidenceRequired(step.getEvidenceRequired());
            sv.setSafetyCriticalFlag(step.getSafetyCriticalFlag());
            sv.setParamCode(step.getParamCode());
            sv.setParamName(step.getParamName());
            sv.setLowerLimit(step.getLowerLimit());
            sv.setUpperLimit(step.getUpperLimit());
            sv.setUnit(step.getUnit());
            stepViews.add(sv);
        }
        view.setSteps(stepViews);
        return view;
    }

    private static Date toDate(LocalDateTime ldt)
    {
        return Date.from(ldt.atZone(ZoneId.systemDefault()).toInstant());
    }

    private static LocalDateTime toLocalDateTime(Date date)
    {
        return date == null ? null : LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
    }
}
