package com.bory.scm.supplier.exception.service;

import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.scm.supplier.exception.domain.ScmException;
import com.bory.scm.supplier.exception.domain.ScmExceptionRule;
import com.bory.scm.supplier.exception.domain.ScmNotification;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.ActionCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.AssignmentCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.EscalationCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.ExceptionCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.ExceptionQuery;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.NotificationCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.NotificationQuery;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.RelationCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.RuleCreateRequest;
import com.bory.scm.supplier.exception.dto.ScmExceptionDtos.RuleQuery;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.ActionVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.AssignmentVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.EscalationVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.ExceptionDetailVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.ExceptionVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.NotificationVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.RelationVO;
import com.bory.scm.supplier.exception.vo.ScmExceptionVOs.RuleVO;

public interface IScmExceptionService
{
    RuleVO createRule(RuleCreateRequest request, Long operatorId);

    IPage<RuleVO> pageRules(Page<ScmExceptionRule> page, RuleQuery query);

    RuleVO ruleDetail(Long ruleId);

    ExceptionVO createException(ExceptionCreateRequest request);

    IPage<ExceptionVO> pageExceptions(Page<ScmException> page, ExceptionQuery query);

    ExceptionDetailVO exceptionDetail(Long exceptionId);

    List<AssignmentVO> assignException(Long exceptionId, AssignmentCreateRequest request,
            LocalDateTime assignedAt, Long assignedBy);

    ActionVO appendAction(Long exceptionId, ActionCreateRequest request, String operatorType,
            String operatorId);

    EscalationVO escalateException(Long exceptionId, EscalationCreateRequest request,
            Long operatorId, LocalDateTime escalatedAt);

    RelationVO relateException(Long exceptionId, RelationCreateRequest request, Long createdBy,
            LocalDateTime createdAt);

    NotificationVO createNotification(NotificationCreateRequest request);

    IPage<NotificationVO> pageNotifications(Page<ScmNotification> page, NotificationQuery query);

    NotificationVO notificationDetail(Long notificationId);
}
