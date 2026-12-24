package com.bory.qms.capa.service.impl;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.capa.domain.Capa;
import com.bory.qms.capa.domain.CapaAction;
import com.bory.qms.capa.domain.CapaVerification;
import com.bory.qms.capa.domain.dto.CapaActionCompleteDTO;
import com.bory.qms.capa.domain.dto.CapaActionDTO;
import com.bory.qms.capa.domain.dto.CapaCreateDTO;
import com.bory.qms.capa.domain.dto.CapaVerifyDTO;
import com.bory.qms.capa.mapper.CapaActionMapper;
import com.bory.qms.capa.mapper.CapaMapper;
import com.bory.qms.capa.mapper.CapaVerificationMapper;
import com.bory.qms.capa.service.ICapaService;
import com.bory.qms.statuslog.service.IStatusLogService;
import com.bory.system.service.IBusinessCodeService;

/**
 * CAPA 服务实现
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class CapaServiceImpl implements ICapaService
{
    private static final List<String> ACTION_TYPES = List.of("CONTAINMENT", "CORRECTIVE", "PREVENTIVE");

    @Autowired
    private CapaMapper capaMapper;

    @Autowired
    private CapaActionMapper capaActionMapper;

    @Autowired
    private CapaVerificationMapper verificationMapper;

    @Autowired
    private IStatusLogService statusLogService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<Capa> selectPage(Page<Capa> page, Capa query)
    {
        Capa q = query == null ? new Capa() : query;
        return capaMapper.selectPage(page, new LambdaQueryWrapper<Capa>()
                .like(StringUtils.hasText(q.getCapaNo()), Capa::getCapaNo, q.getCapaNo())
                .like(StringUtils.hasText(q.getTitle()), Capa::getTitle, q.getTitle())
                .eq(StringUtils.hasText(q.getCapaStatus()), Capa::getCapaStatus, q.getCapaStatus())
                .eq(StringUtils.hasText(q.getCapaType()), Capa::getCapaType, q.getCapaType())
                .eq(StringUtils.hasText(q.getSourceType()), Capa::getSourceType, q.getSourceType())
                .eq(q.getOwnerId() != null, Capa::getOwnerId, q.getOwnerId())
                .eq(q.getNcrId() != null, Capa::getNcrId, q.getNcrId())
                .orderByDesc(Capa::getCreatedAt)
                .orderByDesc(Capa::getId));
    }

    @Override
    public Map<String, Object> detail(Long id)
    {
        Capa capa = get(id);
        Map<String, Object> result = new HashMap<>();
        result.put("capa", capa);
        result.put("actions", capaActionMapper.selectList(new LambdaQueryWrapper<CapaAction>()
                .eq(CapaAction::getCapaId, id)
                .orderByAsc(CapaAction::getId)));
        result.put("verifications", verificationMapper.selectList(new LambdaQueryWrapper<CapaVerification>()
                .eq(CapaVerification::getCapaId, id)
                .orderByAsc(CapaVerification::getId)));
        return result;
    }

    @Override
    public Capa get(Long id)
    {
        Capa capa = id == null ? null : capaMapper.selectById(id);
        if (capa == null)
        {
            throw new ServiceException("CAPA 不存在：" + id);
        }
        return capa;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(CapaCreateDTO dto, Long userId)
    {
        if (dto == null || !StringUtils.hasText(dto.getTitle()))
        {
            throw new ServiceException("CAPA 标题必填");
        }
        if (!StringUtils.hasText(dto.getCapaType())
                || !List.of("CORRECTIVE", "PREVENTIVE", "BOTH").contains(dto.getCapaType()))
        {
            throw new ServiceException("CAPA 类型非法：" + dto.getCapaType());
        }
        Capa capa = new Capa();
        capa.setCapaNo(businessCodeService.generate(QualityStatus.CodeRule.CAPA));
        capa.setCapaType(dto.getCapaType());
        capa.setSourceType(StringUtils.hasText(dto.getSourceType()) ? dto.getSourceType() : "MANUAL");
        capa.setSourceId(dto.getSourceId());
        capa.setNcrId(dto.getNcrId());
        capa.setTitle(dto.getTitle());
        capa.setProblemDescription(dto.getProblemDescription());
        capa.setResponsibleDeptId(dto.getResponsibleDeptId());
        capa.setOwnerId(dto.getOwnerId() != null ? dto.getOwnerId() : userId);
        capa.setPriority(StringUtils.hasText(dto.getPriority()) ? dto.getPriority() : "NORMAL");
        capa.setTargetDate(dto.getTargetDate());
        capa.setCapaStatus(QualityStatus.CapaStatus.OPEN);
        capa.setCreatedBy(userId);
        capa.setUpdatedBy(userId);
        capaMapper.insert(capa);
        statusLogService.log(QualityStatus.BusinessType.CAPA, capa.getId(), null, capa.getCapaStatus(), "创建 CAPA", userId);
        return capa.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(CapaCreateDTO dto, Long id, Long userId)
    {
        Capa capa = get(id);
        if (QualityStatus.CapaStatus.CLOSED.equals(capa.getCapaStatus())
                || QualityStatus.CapaStatus.CANCELLED.equals(capa.getCapaStatus()))
        {
            throw new ServiceException("已关闭/取消的 CAPA 不能修改");
        }
        if (StringUtils.hasText(dto.getTitle()))
        {
            capa.setTitle(dto.getTitle());
        }
        capa.setProblemDescription(dto.getProblemDescription());
        capa.setResponsibleDeptId(dto.getResponsibleDeptId());
        capa.setOwnerId(dto.getOwnerId());
        capa.setPriority(dto.getPriority());
        capa.setTargetDate(dto.getTargetDate());
        capa.setUpdatedBy(userId);
        capa.setUpdatedAt(new Date());
        capaMapper.updateById(capa);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void analyze(Long capaId, String rootCauseMethod, String rootCauseDescription, Long userId)
    {
        Capa capa = get(capaId);
        if (!QualityStatus.CapaStatus.OPEN.equals(capa.getCapaStatus())
                && !QualityStatus.CapaStatus.ANALYZING.equals(capa.getCapaStatus()))
        {
            throw new ServiceException("当前状态不允许原因分析：" + capa.getCapaStatus());
        }
        if (!StringUtils.hasText(rootCauseMethod)
                || !List.of("5WHY", "FISHBONE", "OTHER").contains(rootCauseMethod))
        {
            throw new ServiceException("原因分析方法非法：" + rootCauseMethod);
        }
        if (!StringUtils.hasText(rootCauseDescription))
        {
            throw new ServiceException("根本原因描述必填");
        }
        String from = capa.getCapaStatus();
        capa.setRootCauseMethod(rootCauseMethod);
        capa.setRootCauseDescription(rootCauseDescription);
        capa.setCapaStatus(QualityStatus.CapaStatus.ANALYZING);
        capa.setUpdatedBy(userId);
        capa.setUpdatedAt(new Date());
        capaMapper.updateById(capa);
        statusLogService.log(QualityStatus.BusinessType.CAPA, capaId, from, capa.getCapaStatus(), "原因分析", userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addAction(CapaActionDTO dto, Long userId)
    {
        if (dto == null || dto.getCapaId() == null)
        {
            throw new ServiceException("CAPA ID必填");
        }
        Capa capa = get(dto.getCapaId());
        if (!QualityStatus.CapaStatus.OPEN.equals(capa.getCapaStatus())
                && !QualityStatus.CapaStatus.ANALYZING.equals(capa.getCapaStatus())
                && !QualityStatus.CapaStatus.ACTION.equals(capa.getCapaStatus()))
        {
            throw new ServiceException("当前状态不允许新增措施：" + capa.getCapaStatus());
        }
        if (!StringUtils.hasText(dto.getActionType()) || !ACTION_TYPES.contains(dto.getActionType()))
        {
            throw new ServiceException("措施类型非法：" + dto.getActionType());
        }
        if (!StringUtils.hasText(dto.getActionDescription()))
        {
            throw new ServiceException("措施内容必填");
        }
        CapaAction action = new CapaAction();
        action.setCapaId(capa.getId());
        action.setActionType(dto.getActionType());
        action.setActionDescription(dto.getActionDescription());
        action.setOwnerId(dto.getOwnerId() == null ? capa.getOwnerId() : dto.getOwnerId());
        action.setPlannedDate(dto.getPlannedDate());
        action.setActionStatus(QualityStatus.CapaActionStatus.PENDING);
        action.setCreatedBy(userId);
        capaActionMapper.insert(action);

        if (!QualityStatus.CapaStatus.ACTION.equals(capa.getCapaStatus()))
        {
            String from = capa.getCapaStatus();
            capa.setCapaStatus(QualityStatus.CapaStatus.ACTION);
            capa.setUpdatedBy(userId);
            capa.setUpdatedAt(new Date());
            capaMapper.updateById(capa);
            statusLogService.log(QualityStatus.BusinessType.CAPA, capa.getId(), from, capa.getCapaStatus(),
                    "制定纠正预防措施", userId);
        }
        return action.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeAction(CapaActionCompleteDTO dto, Long userId)
    {
        if (dto == null || dto.getCapaActionId() == null)
        {
            throw new ServiceException("措施ID必填");
        }
        CapaAction action = capaActionMapper.selectById(dto.getCapaActionId());
        if (action == null)
        {
            throw new ServiceException("CAPA 措施不存在：" + dto.getCapaActionId());
        }
        if (QualityStatus.CapaActionStatus.COMPLETED.equals(action.getActionStatus())
                || QualityStatus.CapaActionStatus.CANCELLED.equals(action.getActionStatus()))
        {
            throw new ServiceException("措施已结束：" + action.getActionStatus());
        }
        if (!StringUtils.hasText(dto.getCompletionEvidence()))
        {
            throw new ServiceException("措施完成必须填写完成证据");
        }
        action.setActionStatus(QualityStatus.CapaActionStatus.COMPLETED);
        action.setCompletionEvidence(dto.getCompletionEvidence());
        action.setActualCompletedAt(new Date());
        action.setUpdatedAt(new Date());
        capaActionMapper.updateById(action);

        Capa capa = get(action.getCapaId());
        if (QualityStatus.CapaStatus.ACTION.equals(capa.getCapaStatus()))
        {
            long unfinished = capaActionMapper.selectCount(new LambdaQueryWrapper<CapaAction>()
                    .eq(CapaAction::getCapaId, capa.getId())
                    .in(CapaAction::getActionStatus, QualityStatus.CapaActionStatus.PENDING,
                            QualityStatus.CapaActionStatus.IN_PROGRESS, QualityStatus.CapaActionStatus.OVERDUE));
            if (unfinished == 0)
            {
                String from = capa.getCapaStatus();
                capa.setCapaStatus(QualityStatus.CapaStatus.VERIFYING);
                capa.setUpdatedBy(userId);
                capa.setUpdatedAt(new Date());
                capaMapper.updateById(capa);
                statusLogService.log(QualityStatus.BusinessType.CAPA, capa.getId(), from, capa.getCapaStatus(),
                        "措施全部完成，进入效果验证", userId);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void verify(CapaVerifyDTO dto, Long userId)
    {
        if (dto == null || dto.getCapaId() == null)
        {
            throw new ServiceException("CAPA ID必填");
        }
        Capa capa = get(dto.getCapaId());
        if (!QualityStatus.CapaStatus.VERIFYING.equals(capa.getCapaStatus()))
        {
            throw new ServiceException("只有效果验证中的 CAPA 可以验证：" + capa.getCapaStatus());
        }
        if (dto.getVerificationResult() == null
                || !(QualityStatus.VerifyResult.PASS.equals(dto.getVerificationResult())
                        || QualityStatus.VerifyResult.FAIL.equals(dto.getVerificationResult())))
        {
            throw new ServiceException("验证结果必须为 PASS 或 FAIL");
        }
        if (!StringUtils.hasText(dto.getVerificationMethod()) || !StringUtils.hasText(dto.getVerificationCriteria()))
        {
            throw new ServiceException("验证方法与验证标准必填");
        }
        CapaVerification verification = new CapaVerification();
        verification.setCapaId(capa.getId());
        verification.setVerificationNo(businessCodeService.generate(QualityStatus.CodeRule.VERIFY));
        verification.setVerificationMethod(dto.getVerificationMethod());
        verification.setVerificationCriteria(dto.getVerificationCriteria());
        verification.setVerificationResult(dto.getVerificationResult());
        verification.setVerificationComment(dto.getVerificationComment());
        verification.setVerifiedBy(userId);
        verification.setVerifiedAt(new Date());
        verification.setNextReviewDate(dto.getNextReviewDate());
        verificationMapper.insert(verification);

        String from = capa.getCapaStatus();
        if (QualityStatus.VerifyResult.PASS.equals(dto.getVerificationResult()))
        {
            capa.setCapaStatus(QualityStatus.CapaStatus.CLOSED);
            capa.setClosedAt(new Date());
            capa.setClosedBy(userId);
        }
        else
        {
            capa.setCapaStatus(QualityStatus.CapaStatus.ACTION);
        }
        capa.setUpdatedBy(userId);
        capa.setUpdatedAt(new Date());
        capaMapper.updateById(capa);
        statusLogService.log(QualityStatus.BusinessType.CAPA, capa.getId(), from, capa.getCapaStatus(),
                QualityStatus.VerifyResult.PASS.equals(dto.getVerificationResult())
                        ? "验证通过，关闭 CAPA" : "验证不通过，退回措施执行", userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, String reason, Long userId)
    {
        Capa capa = get(id);
        if (QualityStatus.CapaStatus.CLOSED.equals(capa.getCapaStatus())
                || QualityStatus.CapaStatus.CANCELLED.equals(capa.getCapaStatus()))
        {
            throw new ServiceException("CAPA 已关闭或已取消");
        }
        if (!StringUtils.hasText(reason))
        {
            throw new ServiceException("取消原因必填");
        }
        String from = capa.getCapaStatus();
        capa.setCapaStatus(QualityStatus.CapaStatus.CANCELLED);
        capa.setUpdatedBy(userId);
        capa.setUpdatedAt(new Date());
        capaMapper.updateById(capa);
        statusLogService.log(QualityStatus.BusinessType.CAPA, id, from, capa.getCapaStatus(), reason, userId);
    }
}
