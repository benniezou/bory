package com.bory.qms.service.impl;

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
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmCapa;
import com.bory.qms.domain.QmCapaAction;
import com.bory.qms.domain.QmCapaVerification;
import com.bory.qms.domain.dto.QmsDtos.CapaActionCompleteDTO;
import com.bory.qms.domain.dto.QmsDtos.CapaActionDTO;
import com.bory.qms.domain.dto.QmsDtos.CapaCreateDTO;
import com.bory.qms.domain.dto.QmsDtos.CapaVerifyDTO;
import com.bory.qms.mapper.QmCapaActionMapper;
import com.bory.qms.mapper.QmCapaMapper;
import com.bory.qms.mapper.QmCapaVerificationMapper;
import com.bory.qms.service.ICapaService;
import com.bory.qms.service.IQmsStatusLogService;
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
    private QmCapaMapper capaMapper;

    @Autowired
    private QmCapaActionMapper capaActionMapper;

    @Autowired
    private QmCapaVerificationMapper verificationMapper;

    @Autowired
    private IQmsStatusLogService statusLogService;

    @Autowired
    private IBusinessCodeService businessCodeService;

    @Override
    public IPage<QmCapa> selectPage(Page<QmCapa> page, QmCapa query)
    {
        QmCapa q = query == null ? new QmCapa() : query;
        return capaMapper.selectPage(page, new LambdaQueryWrapper<QmCapa>()
                .like(StringUtils.hasText(q.getCapaNo()), QmCapa::getCapaNo, q.getCapaNo())
                .like(StringUtils.hasText(q.getTitle()), QmCapa::getTitle, q.getTitle())
                .eq(StringUtils.hasText(q.getCapaStatus()), QmCapa::getCapaStatus, q.getCapaStatus())
                .eq(StringUtils.hasText(q.getCapaType()), QmCapa::getCapaType, q.getCapaType())
                .eq(StringUtils.hasText(q.getSourceType()), QmCapa::getSourceType, q.getSourceType())
                .eq(q.getOwnerId() != null, QmCapa::getOwnerId, q.getOwnerId())
                .eq(q.getNcrId() != null, QmCapa::getNcrId, q.getNcrId())
                .orderByDesc(QmCapa::getCreatedAt)
                .orderByDesc(QmCapa::getId));
    }

    @Override
    public Map<String, Object> detail(Long id)
    {
        QmCapa capa = get(id);
        Map<String, Object> result = new HashMap<>();
        result.put("capa", capa);
        result.put("actions", capaActionMapper.selectList(new LambdaQueryWrapper<QmCapaAction>()
                .eq(QmCapaAction::getCapaId, id)
                .orderByAsc(QmCapaAction::getId)));
        result.put("verifications", verificationMapper.selectList(new LambdaQueryWrapper<QmCapaVerification>()
                .eq(QmCapaVerification::getCapaId, id)
                .orderByAsc(QmCapaVerification::getId)));
        return result;
    }

    @Override
    public QmCapa get(Long id)
    {
        QmCapa capa = id == null ? null : capaMapper.selectById(id);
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
        QmCapa capa = new QmCapa();
        capa.setCapaNo(businessCodeService.generate(QmsStatus.CodeRule.CAPA));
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
        capa.setCapaStatus(QmsStatus.CapaStatus.OPEN);
        capa.setCreatedBy(userId);
        capa.setUpdatedBy(userId);
        capaMapper.insert(capa);
        statusLogService.log(QmsStatus.BusinessType.CAPA, capa.getId(), null, capa.getCapaStatus(), "创建 CAPA", userId);
        return capa.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(CapaCreateDTO dto, Long id, Long userId)
    {
        QmCapa capa = get(id);
        if (QmsStatus.CapaStatus.CLOSED.equals(capa.getCapaStatus())
                || QmsStatus.CapaStatus.CANCELLED.equals(capa.getCapaStatus()))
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
        QmCapa capa = get(capaId);
        if (!QmsStatus.CapaStatus.OPEN.equals(capa.getCapaStatus())
                && !QmsStatus.CapaStatus.ANALYZING.equals(capa.getCapaStatus()))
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
        capa.setCapaStatus(QmsStatus.CapaStatus.ANALYZING);
        capa.setUpdatedBy(userId);
        capa.setUpdatedAt(new Date());
        capaMapper.updateById(capa);
        statusLogService.log(QmsStatus.BusinessType.CAPA, capaId, from, capa.getCapaStatus(), "原因分析", userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addAction(CapaActionDTO dto, Long userId)
    {
        if (dto == null || dto.getCapaId() == null)
        {
            throw new ServiceException("CAPA ID必填");
        }
        QmCapa capa = get(dto.getCapaId());
        if (!QmsStatus.CapaStatus.OPEN.equals(capa.getCapaStatus())
                && !QmsStatus.CapaStatus.ANALYZING.equals(capa.getCapaStatus())
                && !QmsStatus.CapaStatus.ACTION.equals(capa.getCapaStatus()))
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
        QmCapaAction action = new QmCapaAction();
        action.setCapaId(capa.getId());
        action.setActionType(dto.getActionType());
        action.setActionDescription(dto.getActionDescription());
        action.setOwnerId(dto.getOwnerId() == null ? capa.getOwnerId() : dto.getOwnerId());
        action.setPlannedDate(dto.getPlannedDate());
        action.setActionStatus(QmsStatus.CapaActionStatus.PENDING);
        action.setCreatedBy(userId);
        capaActionMapper.insert(action);

        if (!QmsStatus.CapaStatus.ACTION.equals(capa.getCapaStatus()))
        {
            String from = capa.getCapaStatus();
            capa.setCapaStatus(QmsStatus.CapaStatus.ACTION);
            capa.setUpdatedBy(userId);
            capa.setUpdatedAt(new Date());
            capaMapper.updateById(capa);
            statusLogService.log(QmsStatus.BusinessType.CAPA, capa.getId(), from, capa.getCapaStatus(),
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
        QmCapaAction action = capaActionMapper.selectById(dto.getCapaActionId());
        if (action == null)
        {
            throw new ServiceException("CAPA 措施不存在：" + dto.getCapaActionId());
        }
        if (QmsStatus.CapaActionStatus.COMPLETED.equals(action.getActionStatus())
                || QmsStatus.CapaActionStatus.CANCELLED.equals(action.getActionStatus()))
        {
            throw new ServiceException("措施已结束：" + action.getActionStatus());
        }
        if (!StringUtils.hasText(dto.getCompletionEvidence()))
        {
            throw new ServiceException("措施完成必须填写完成证据");
        }
        action.setActionStatus(QmsStatus.CapaActionStatus.COMPLETED);
        action.setCompletionEvidence(dto.getCompletionEvidence());
        action.setActualCompletedAt(new Date());
        action.setUpdatedAt(new Date());
        capaActionMapper.updateById(action);

        QmCapa capa = get(action.getCapaId());
        if (QmsStatus.CapaStatus.ACTION.equals(capa.getCapaStatus()))
        {
            long unfinished = capaActionMapper.selectCount(new LambdaQueryWrapper<QmCapaAction>()
                    .eq(QmCapaAction::getCapaId, capa.getId())
                    .in(QmCapaAction::getActionStatus, QmsStatus.CapaActionStatus.PENDING,
                            QmsStatus.CapaActionStatus.IN_PROGRESS, QmsStatus.CapaActionStatus.OVERDUE));
            if (unfinished == 0)
            {
                String from = capa.getCapaStatus();
                capa.setCapaStatus(QmsStatus.CapaStatus.VERIFYING);
                capa.setUpdatedBy(userId);
                capa.setUpdatedAt(new Date());
                capaMapper.updateById(capa);
                statusLogService.log(QmsStatus.BusinessType.CAPA, capa.getId(), from, capa.getCapaStatus(),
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
        QmCapa capa = get(dto.getCapaId());
        if (!QmsStatus.CapaStatus.VERIFYING.equals(capa.getCapaStatus()))
        {
            throw new ServiceException("只有效果验证中的 CAPA 可以验证：" + capa.getCapaStatus());
        }
        if (dto.getVerificationResult() == null
                || !(QmsStatus.VerifyResult.PASS.equals(dto.getVerificationResult())
                        || QmsStatus.VerifyResult.FAIL.equals(dto.getVerificationResult())))
        {
            throw new ServiceException("验证结果必须为 PASS 或 FAIL");
        }
        if (!StringUtils.hasText(dto.getVerificationMethod()) || !StringUtils.hasText(dto.getVerificationCriteria()))
        {
            throw new ServiceException("验证方法与验证标准必填");
        }
        QmCapaVerification verification = new QmCapaVerification();
        verification.setCapaId(capa.getId());
        verification.setVerificationNo(businessCodeService.generate(QmsStatus.CodeRule.VERIFY));
        verification.setVerificationMethod(dto.getVerificationMethod());
        verification.setVerificationCriteria(dto.getVerificationCriteria());
        verification.setVerificationResult(dto.getVerificationResult());
        verification.setVerificationComment(dto.getVerificationComment());
        verification.setVerifiedBy(userId);
        verification.setVerifiedAt(new Date());
        verification.setNextReviewDate(dto.getNextReviewDate());
        verificationMapper.insert(verification);

        String from = capa.getCapaStatus();
        if (QmsStatus.VerifyResult.PASS.equals(dto.getVerificationResult()))
        {
            capa.setCapaStatus(QmsStatus.CapaStatus.CLOSED);
            capa.setClosedAt(new Date());
            capa.setClosedBy(userId);
        }
        else
        {
            capa.setCapaStatus(QmsStatus.CapaStatus.ACTION);
        }
        capa.setUpdatedBy(userId);
        capa.setUpdatedAt(new Date());
        capaMapper.updateById(capa);
        statusLogService.log(QmsStatus.BusinessType.CAPA, capa.getId(), from, capa.getCapaStatus(),
                QmsStatus.VerifyResult.PASS.equals(dto.getVerificationResult())
                        ? "验证通过，关闭 CAPA" : "验证不通过，退回措施执行", userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, String reason, Long userId)
    {
        QmCapa capa = get(id);
        if (QmsStatus.CapaStatus.CLOSED.equals(capa.getCapaStatus())
                || QmsStatus.CapaStatus.CANCELLED.equals(capa.getCapaStatus()))
        {
            throw new ServiceException("CAPA 已关闭或已取消");
        }
        if (!StringUtils.hasText(reason))
        {
            throw new ServiceException("取消原因必填");
        }
        String from = capa.getCapaStatus();
        capa.setCapaStatus(QmsStatus.CapaStatus.CANCELLED);
        capa.setUpdatedBy(userId);
        capa.setUpdatedAt(new Date());
        capaMapper.updateById(capa);
        statusLogService.log(QmsStatus.BusinessType.CAPA, id, from, capa.getCapaStatus(), reason, userId);
    }
}
