package com.bory.crm.service.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.crm.common.domain.CrmAuditEntity;
import com.bory.crm.common.support.CrmCodeValidator;
import com.bory.crm.common.support.CrmCompanyContext;
import com.bory.crm.common.support.CrmDataScopeSupport;
import com.bory.crm.common.support.CrmEmployeeValidator;
import com.bory.crm.common.support.CrmNumberService;
import com.bory.crm.customer.domain.CrmCustomer;
import com.bory.crm.customer.domain.CrmCustomerContact;
import com.bory.crm.customer.mapper.CrmCustomerContactMapper;
import com.bory.crm.customer.mapper.CrmCustomerMapper;
import com.bory.crm.service.constants.CrmServiceConstants;
import com.bory.crm.service.constants.CrmServiceTicketAction;
import com.bory.crm.service.domain.CrmServiceAssignment;
import com.bory.crm.service.domain.CrmServiceFeedback;
import com.bory.crm.service.domain.CrmServiceProcess;
import com.bory.crm.service.domain.CrmServiceTicket;
import com.bory.crm.service.domain.CrmServiceTicketItem;
import com.bory.crm.service.dto.CrmServiceDtos;
import com.bory.crm.service.mapper.CrmServiceAssignmentMapper;
import com.bory.crm.service.mapper.CrmServiceFeedbackMapper;
import com.bory.crm.service.mapper.CrmServiceProcessMapper;
import com.bory.crm.service.mapper.CrmServiceTicketItemMapper;
import com.bory.crm.service.mapper.CrmServiceTicketMapper;
import com.bory.crm.service.service.ICrmServiceTicketService;
import com.bory.crm.service.vo.CrmServiceAssignmentVO;
import com.bory.crm.service.vo.CrmServiceFeedbackVO;
import com.bory.crm.service.vo.CrmServiceProcessVO;
import com.bory.crm.service.vo.CrmServiceTicketDetailVO;
import com.bory.crm.service.vo.CrmServiceTicketItemVO;
import com.bory.crm.service.vo.CrmServiceTicketVO;

@Service
public class CrmServiceTicketServiceImpl implements ICrmServiceTicketService
{
    private static final String TICKET_LABEL = "服务单";

    private final CrmServiceTicketMapper ticketMapper;
    private final CrmServiceTicketItemMapper ticketItemMapper;
    private final CrmServiceAssignmentMapper assignmentMapper;
    private final CrmServiceProcessMapper processMapper;
    private final CrmServiceFeedbackMapper feedbackMapper;
    private final CrmCustomerMapper customerMapper;
    private final CrmCustomerContactMapper customerContactMapper;
    private final CrmCompanyContext companyContext;
    private final CrmDataScopeSupport dataScopeSupport;
    private final CrmEmployeeValidator employeeValidator;
    private final CrmNumberService numberService;

    public CrmServiceTicketServiceImpl(CrmServiceTicketMapper ticketMapper,
            CrmServiceTicketItemMapper ticketItemMapper, CrmServiceAssignmentMapper assignmentMapper,
            CrmServiceProcessMapper processMapper, CrmServiceFeedbackMapper feedbackMapper,
            CrmCustomerMapper customerMapper, CrmCustomerContactMapper customerContactMapper,
            CrmCompanyContext companyContext, CrmDataScopeSupport dataScopeSupport,
            CrmEmployeeValidator employeeValidator, CrmNumberService numberService)
    {
        this.ticketMapper = ticketMapper;
        this.ticketItemMapper = ticketItemMapper;
        this.assignmentMapper = assignmentMapper;
        this.processMapper = processMapper;
        this.feedbackMapper = feedbackMapper;
        this.customerMapper = customerMapper;
        this.customerContactMapper = customerContactMapper;
        this.companyContext = companyContext;
        this.dataScopeSupport = dataScopeSupport;
        this.employeeValidator = employeeValidator;
        this.numberService = numberService;
    }

    @Override
    public IPage<CrmServiceTicketVO> pageTickets(Page<CrmServiceTicket> page, CrmServiceDtos.Query query)
    {
        CrmServiceDtos.Query effectiveQuery = query == null ? new CrmServiceDtos.Query() : query;
        dataScopeSupport.applyListScope(effectiveQuery, "t", CrmServiceConstants.PERMISSION_READ);
        IPage<CrmServiceTicket> result = ticketMapper.selectTicketPage(page, effectiveQuery,
                companyContext.currentCompanyId());
        List<CrmServiceTicket> records = result == null || result.getRecords() == null
                ? List.of() : result.getRecords();
        Map<Long, String> customerNames = loadCustomerNames(records);
        Page<CrmServiceTicketVO> voPage = new Page<>(result == null ? 1 : result.getCurrent(),
                result == null ? 10 : result.getSize(), result == null ? 0 : result.getTotal());
        voPage.setRecords(records.stream()
                .map(ticket -> CrmServiceTicketVO.from(ticket, customerNames.get(ticket.getCustomerId())))
                .toList());
        return voPage;
    }

    @Override
    public CrmServiceTicketDetailVO getTicket(Long id)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmServiceTicket ticket = requireAccessibleTicket(id, companyId);
        return buildDetail(ticket, resolveCustomerName(ticket.getCustomerId()), null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmServiceTicketDetailVO createTicket(CrmServiceDtos.SaveRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("服务单参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        LocalDateTime now = LocalDateTime.now();
        CrmCustomer customer = requireSameCompanyCustomer(request.customerId(), companyId);
        validateContact(request.contactId(), customer.getId(), companyId);
        validateTicketRequest(request);

        CrmServiceTicket ticket = new CrmServiceTicket();
        ticket.setId(IdWorker.getId());
        ticket.setCompanyId(companyId);
        ticket.setCustomerId(customer.getId());
        applyTicketFields(ticket, request);
        ticket.setTicketStatus(CrmServiceConstants.STATUS_PENDING);
        ticket.setReceivedAt(now);
        ticket.setCustomerConfirmed(CrmServiceConstants.FLAG_NO);
        ticket.setVersion(1);
        prepareInsertAudit(ticket, operatorId, now);
        ticket.setTicketNo(numberService.next(CrmServiceConstants.NUMBER_RULE_TICKET, ticket.getId()));
        ticketMapper.insert(ticket);

        List<CrmServiceTicketItemVO> itemVOs = insertItems(ticket, request.items(), operatorId, now);
        return new CrmServiceTicketDetailVO(CrmServiceTicketVO.from(ticket, customer.getCustomerName()), itemVOs,
                List.of(), List.of(), List.of());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmServiceTicketDetailVO updateTicket(Long id, CrmServiceDtos.SaveRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("服务单参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmServiceTicket existing = requireAccessibleTicket(id, companyId);
        if (!CrmServiceConstants.STATUS_PENDING.equals(existing.getTicketStatus()))
        {
            throw new ServiceException("当前服务单状态不允许修改");
        }
        OptimisticLockUtils.requireVersion(request.version(), TICKET_LABEL);
        if (!Objects.equals(existing.getVersion(), request.version()))
        {
            throw new ServiceException("服务单已被他人修改或删除，请刷新后重试", HttpStatus.CONFLICT);
        }
        if (!Objects.equals(existing.getCustomerId(), request.customerId()))
        {
            throw new ServiceException("不能修改服务单所属客户");
        }
        CrmCustomer customer = requireSameCompanyCustomer(request.customerId(), companyId);
        validateContact(request.contactId(), customer.getId(), companyId);
        validateTicketRequest(request);

        LocalDateTime now = LocalDateTime.now();
        applyTicketFields(existing, request);
        existing.setUpdateBy(operatorId);
        existing.setUpdateTime(now);
        existing.setVersion(request.version());
        int rows = ticketMapper.updateById(existing);
        OptimisticLockUtils.checkUpdated(rows, TICKET_LABEL);
        ticketItemMapper.deleteByTicket(id, companyId);
        List<CrmServiceTicketItemVO> itemVOs = insertItems(existing, request.items(), operatorId, now);
        return buildDetail(existing, customer.getCustomerName(), itemVOs);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmServiceTicketDetailVO acceptTicket(Long id, CrmServiceDtos.AcceptRequest request, Long operatorId)
    {
        Long companyId = companyContext.currentCompanyId();
        CrmServiceTicket ticket = requireLockedTicket(id, companyId);
        String nextStatus = CrmServiceTicketAction.ACCEPT.requireNextStatus(ticket.getTicketStatus());
        Long requestedEmployeeId = request == null ? null : request.responsibleEmployeeId();
        Long responsibleEmployeeId = requestedEmployeeId != null
                ? requestedEmployeeId : ticket.getResponsibleEmployeeId();
        if (responsibleEmployeeId == null)
        {
            throw new ServiceException("服务单负责人不能为空");
        }
        if (requestedEmployeeId != null)
        {
            employeeValidator.requireActiveEmployee(requestedEmployeeId, "服务单负责人");
        }
        String reason = request == null ? null : CrmCodeValidator.trimToNull(request.reason());
        LocalDateTime now = LocalDateTime.now();
        ticket.setResponsibleEmployeeId(responsibleEmployeeId);
        if (request != null && request.deptId() != null)
        {
            ticket.setDeptId(request.deptId());
        }
        ticket.setReceivedAt(now);
        ticket.setTicketStatus(nextStatus);
        persistTicketStatusChange(ticket, operatorId, now);
        addProcessRecord(ticket, CrmServiceConstants.DEFAULT_PROCESS_TYPE, "服务单受理",
                reason == null ? "服务单已受理" : reason, null, null, CrmServiceConstants.FLAG_NO,
                responsibleEmployeeId, null, operatorId, now);
        return buildDetail(ticket, resolveCustomerName(ticket.getCustomerId()), null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmServiceTicketDetailVO assignTicket(Long id, CrmServiceDtos.AssignRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("分派参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmServiceTicket ticket = requireLockedTicket(id, companyId);
        String nextStatus = CrmServiceTicketAction.ASSIGN.requireNextStatus(ticket.getTicketStatus());
        if (request.toEmployeeId() == null)
        {
            throw new ServiceException("被分派员工不能为空");
        }
        employeeValidator.requireActiveEmployee(request.toEmployeeId(), "被分派员工");
        LocalDateTime now = LocalDateTime.now();
        String assignmentReason = CrmCodeValidator.trimToNull(request.assignmentReason());
        Long fromEmployeeId = ticket.getResponsibleEmployeeId();
        Long fromDeptId = ticket.getDeptId();

        CrmServiceAssignment assignment = new CrmServiceAssignment();
        assignment.setId(IdWorker.getId());
        assignment.setCompanyId(companyId);
        assignment.setTicketId(ticket.getId());
        assignment.setAssignmentNo(assignmentMapper.selectMaxAssignmentNo(ticket.getId(), companyId) + 1);
        assignment.setFromEmployeeId(fromEmployeeId);
        assignment.setToEmployeeId(request.toEmployeeId());
        assignment.setFromDeptId(fromDeptId);
        assignment.setToDeptId(request.toDeptId());
        assignment.setAssignmentReason(assignmentReason);
        assignment.setAssignedBy(operatorId);
        assignment.setAssignedAt(now);
        prepareInsertAudit(assignment, operatorId, now);
        assignmentMapper.insert(assignment);

        ticket.setResponsibleEmployeeId(request.toEmployeeId());
        if (request.toDeptId() != null)
        {
            ticket.setDeptId(request.toDeptId());
        }
        ticket.setTicketStatus(nextStatus);
        persistTicketStatusChange(ticket, operatorId, now);

        String processContent = assignmentReason == null
                ? "服务单已分派给员工" + request.toEmployeeId() : assignmentReason;
        addProcessRecord(ticket, CrmServiceConstants.DEFAULT_PROCESS_TYPE, "服务单分派", processContent, null, null,
                CrmServiceConstants.FLAG_NO, request.toEmployeeId(), null, operatorId, now);
        return buildDetail(ticket, resolveCustomerName(ticket.getCustomerId()), null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmServiceTicketDetailVO addProcess(Long id, CrmServiceDtos.ProcessRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("处理参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmServiceTicket ticket = requireLockedTicket(id, companyId);
        String nextStatus = CrmServiceTicketAction.PROCESS.requireNextStatus(ticket.getTicketStatus());
        String processContent = CrmCodeValidator.requireText(request.processContent(), "处理内容");
        String processType = CrmCodeValidator.optionalAllowed(request.processType(),
                CrmServiceConstants.PROCESS_TYPE, "处理类型");
        if (processType == null)
        {
            processType = CrmServiceConstants.DEFAULT_PROCESS_TYPE;
        }
        int customerVisible = validateFlag(request.isCustomerVisible(), "客户可见标识",
                CrmServiceConstants.FLAG_NO);
        Long processEmployeeId = resolveProcessEmployeeId(ticket, request.processEmployeeId());
        LocalDateTime now = LocalDateTime.now();
        ticket.setTicketStatus(nextStatus);
        persistTicketStatusChange(ticket, operatorId, now);
        addProcessRecord(ticket, processType, CrmCodeValidator.trimToNull(request.processTitle()), processContent,
                CrmCodeValidator.trimToNull(request.investigationResult()),
                CrmCodeValidator.trimToNull(request.solutionContent()), customerVisible, processEmployeeId,
                request.nextFollowupAt(), operatorId, now);
        return buildDetail(ticket, resolveCustomerName(ticket.getCustomerId()), null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmServiceTicketDetailVO resolveTicket(Long id, CrmServiceDtos.ResolveRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("解决参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmServiceTicket ticket = requireLockedTicket(id, companyId);
        String nextStatus = CrmServiceTicketAction.RESOLVE.requireNextStatus(ticket.getTicketStatus());
        String resolveContent = CrmCodeValidator.requireText(request.resolveContent(), "解决说明");
        int customerVisible = validateFlag(request.isCustomerVisible(), "客户可见标识",
                CrmServiceConstants.FLAG_NO);
        Long processEmployeeId = resolveProcessEmployeeId(ticket, null);
        LocalDateTime now = LocalDateTime.now();
        ticket.setTicketStatus(nextStatus);
        persistTicketStatusChange(ticket, operatorId, now);
        addProcessRecord(ticket, CrmServiceConstants.PROCESS_TYPE_SOLUTION, "提交处理结果", resolveContent,
                CrmCodeValidator.trimToNull(request.investigationResult()), resolveContent, customerVisible,
                processEmployeeId, request.nextFollowupAt(), operatorId, now);
        return buildDetail(ticket, resolveCustomerName(ticket.getCustomerId()), null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmServiceTicketDetailVO closeTicket(Long id, CrmServiceDtos.CloseRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("关闭参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmServiceTicket ticket = requireLockedTicket(id, companyId);
        String nextStatus = CrmServiceTicketAction.CLOSE.requireNextStatus(ticket.getTicketStatus());
        String closeReason = CrmCodeValidator.requireText(request.closeReason(), "关闭原因");
        Long processEmployeeId = resolveProcessEmployeeId(ticket, null);
        LocalDateTime now = LocalDateTime.now();
        ticket.setTicketStatus(nextStatus);
        ticket.setClosedAt(now);
        ticket.setClosedBy(operatorId);
        ticket.setCloseReason(closeReason);
        persistTicketStatusChange(ticket, operatorId, now);
        addProcessRecord(ticket, CrmServiceConstants.DEFAULT_PROCESS_TYPE, "关闭服务单", closeReason, null, null,
                CrmServiceConstants.FLAG_NO, processEmployeeId, null, operatorId, now);
        return buildDetail(ticket, resolveCustomerName(ticket.getCustomerId()), null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmServiceTicketDetailVO reopenTicket(Long id, CrmServiceDtos.ReopenRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("重新打开参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmServiceTicket ticket = requireLockedTicket(id, companyId);
        String nextStatus = CrmServiceTicketAction.REOPEN.requireNextStatus(ticket.getTicketStatus());
        String reopenReason = CrmCodeValidator.requireText(request.reopenReason(), "重新打开原因");
        Long processEmployeeId = resolveProcessEmployeeId(ticket, null);
        LocalDateTime now = LocalDateTime.now();
        ticket.setTicketStatus(nextStatus);
        ticket.setClosedAt(null);
        ticket.setClosedBy(null);
        ticket.setCloseReason(null);
        ticket.setCustomerConfirmed(CrmServiceConstants.FLAG_NO);
        persistTicketStatusChange(ticket, operatorId, now);
        addProcessRecord(ticket, CrmServiceConstants.DEFAULT_PROCESS_TYPE, "重新打开服务单", reopenReason, null,
                null, CrmServiceConstants.FLAG_NO, processEmployeeId, null, operatorId, now);
        return buildDetail(ticket, resolveCustomerName(ticket.getCustomerId()), null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CrmServiceTicketDetailVO addFeedback(Long id, CrmServiceDtos.FeedbackRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("客户反馈参数不能为空");
        }
        Long companyId = companyContext.currentCompanyId();
        CrmServiceTicket ticket = requireLockedTicket(id, companyId);
        CrmServiceTicketAction.FEEDBACK.requireSourceStatus(ticket.getTicketStatus());
        int customerConfirmed = validateFlag(request.customerConfirmed(), "客户确认解决标识",
                CrmServiceConstants.FLAG_NO);
        int needFollowup = validateFlag(request.needFollowup(), "是否需要再次跟进标识",
                CrmServiceConstants.FLAG_NO);
        String satisfactionLevel = CrmCodeValidator.optionalAllowed(request.satisfactionLevel(),
                CrmServiceConstants.SATISFACTION_LEVEL, "满意度等级");
        Integer satisfactionScore = request.satisfactionScore();
        if (satisfactionScore != null && (satisfactionScore < CrmServiceConstants.MIN_SATISFACTION_SCORE
                || satisfactionScore > CrmServiceConstants.MAX_SATISFACTION_SCORE))
        {
            throw new ServiceException("满意度评分须在0到10之间");
        }
        validateContact(request.feedbackContactId(), ticket.getCustomerId(), companyId);
        Long processEmployeeId = resolveProcessEmployeeId(ticket, null);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime feedbackAt = request.feedbackAt() == null ? now : request.feedbackAt();
        LocalDateTime followupAt = needFollowup == CrmServiceConstants.FLAG_YES ? request.followupAt() : null;
        String feedbackContent = CrmCodeValidator.trimToNull(request.feedbackContent());

        CrmServiceFeedback feedback = new CrmServiceFeedback();
        feedback.setId(IdWorker.getId());
        feedback.setCompanyId(companyId);
        feedback.setTicketId(ticket.getId());
        feedback.setFeedbackNo(feedbackMapper.selectMaxFeedbackNo(ticket.getId(), companyId) + 1);
        feedback.setCustomerConfirmed(customerConfirmed);
        feedback.setSatisfactionScore(satisfactionScore);
        feedback.setSatisfactionLevel(satisfactionLevel);
        feedback.setFeedbackContent(feedbackContent);
        feedback.setFeedbackContactId(request.feedbackContactId());
        feedback.setFeedbackAt(feedbackAt);
        feedback.setNeedFollowup(needFollowup);
        feedback.setFollowupAt(followupAt);
        prepareInsertAudit(feedback, operatorId, now);
        feedbackMapper.insert(feedback);

        String currentStatus = ticket.getTicketStatus();
        String nextStatus;
        if (CrmServiceConstants.STATUS_CLOSED.equals(currentStatus))
        {
            nextStatus = CrmServiceConstants.STATUS_CLOSED;
        }
        else if (customerConfirmed == CrmServiceConstants.FLAG_YES)
        {
            nextStatus = CrmServiceConstants.STATUS_RESOLVED;
        }
        else
        {
            nextStatus = CrmServiceConstants.STATUS_WAITING_CUSTOMER;
        }
        ticket.setTicketStatus(nextStatus);
        ticket.setCustomerConfirmed(customerConfirmed);
        ticket.setCustomerFeedbackAt(feedbackAt);
        persistTicketStatusChange(ticket, operatorId, now);

        String processContent = buildFeedbackProcessContent(customerConfirmed, satisfactionLevel, feedbackContent,
                needFollowup);
        addProcessRecord(ticket, CrmServiceConstants.PROCESS_TYPE_FOLLOWUP, "客户反馈", processContent, null, null,
                CrmServiceConstants.FLAG_NO, processEmployeeId, followupAt, operatorId, now);
        return buildDetail(ticket, resolveCustomerName(ticket.getCustomerId()), null);
    }

    private CrmServiceTicket requireAccessibleTicket(Long id, Long companyId)
    {
        CrmServiceTicket ticket = ticketMapper.selectById(id);
        if (ticket == null || !Objects.equals(companyId, ticket.getCompanyId()))
        {
            throw new ServiceException("服务单不存在");
        }
        dataScopeSupport.assertAccessible(companyId, ticket.getDeptId(), ticket.getResponsibleEmployeeId(),
                CrmServiceConstants.PERMISSION_READ);
        return ticket;
    }

    private CrmServiceTicket requireLockedTicket(Long id, Long companyId)
    {
        CrmServiceTicket ticket = ticketMapper.selectForUpdate(id, companyId);
        if (ticket == null)
        {
            throw new ServiceException("服务单不存在");
        }
        dataScopeSupport.assertAccessible(companyId, ticket.getDeptId(), ticket.getResponsibleEmployeeId(),
                CrmServiceConstants.PERMISSION_READ);
        return ticket;
    }

    private CrmCustomer requireSameCompanyCustomer(Long customerId, Long companyId)
    {
        if (customerId == null)
        {
            throw new ServiceException("客户不能为空");
        }
        CrmCustomer customer = customerMapper.selectById(customerId);
        if (customer == null || !Objects.equals(companyId, customer.getCompanyId()))
        {
            throw new ServiceException("客户不存在");
        }
        return customer;
    }

    private void validateContact(Long contactId, Long customerId, Long companyId)
    {
        if (contactId == null)
        {
            return;
        }
        CrmCustomerContact contact = customerContactMapper.selectById(contactId);
        if (contact == null || !Objects.equals(companyId, contact.getCompanyId())
                || !Objects.equals(customerId, contact.getCustomerId()))
        {
            throw new ServiceException("联系人不存在或不属于该客户");
        }
    }

    private void validateTicketRequest(CrmServiceDtos.SaveRequest request)
    {
        CrmCodeValidator.requireAllowed(request.ticketType(), CrmServiceConstants.TICKET_TYPE, "服务类型");
        CrmCodeValidator.requireText(request.ticketTitle(), "问题标题");
        CrmCodeValidator.optionalAllowed(request.problemPriority(), CrmServiceConstants.PROBLEM_PRIORITY, "优先级");
        if (request.responsibleEmployeeId() == null)
        {
            throw new ServiceException("服务单负责人不能为空");
        }
        employeeValidator.requireActiveEmployee(request.responsibleEmployeeId(), "服务单负责人");
        validateFlag(request.isQualityIssue(), "质量问题标识", CrmServiceConstants.FLAG_NO);
        validateItems(request.items());
    }

    private void validateItems(List<CrmServiceDtos.ItemInput> items)
    {
        if (items == null || items.isEmpty())
        {
            throw new ServiceException("问题明细不能为空");
        }
        for (CrmServiceDtos.ItemInput item : items)
        {
            if (item == null)
            {
                throw new ServiceException("问题明细不能为空");
            }
            CrmCodeValidator.requireText(item.problemDescription(), "问题描述");
            if (item.affectedQuantity() != null && item.affectedQuantity().compareTo(BigDecimal.ZERO) < 0)
            {
                throw new ServiceException("影响数量不能为负数");
            }
        }
    }

    private void applyTicketFields(CrmServiceTicket ticket, CrmServiceDtos.SaveRequest request)
    {
        ticket.setContactId(request.contactId());
        ticket.setTicketType(CrmCodeValidator.requireAllowed(request.ticketType(),
                CrmServiceConstants.TICKET_TYPE, "服务类型"));
        ticket.setProblemCategory(CrmCodeValidator.trimToNull(request.problemCategory()));
        ticket.setTicketTitle(CrmCodeValidator.requireText(request.ticketTitle(), "问题标题"));
        ticket.setProblemDescription(CrmCodeValidator.trimToNull(request.problemDescription()));
        ticket.setCustomerRequirement(CrmCodeValidator.trimToNull(request.customerRequirement()));
        ticket.setComplaintLevel(CrmCodeValidator.trimToNull(request.complaintLevel()));
        String priority = CrmCodeValidator.optionalAllowed(request.problemPriority(),
                CrmServiceConstants.PROBLEM_PRIORITY, "优先级");
        ticket.setProblemPriority(priority == null ? CrmServiceConstants.DEFAULT_PRIORITY : priority);
        ticket.setContractId(request.contractId());
        ticket.setProductId(request.productId());
        ticket.setSalesOrderId(request.salesOrderId());
        ticket.setBatchCode(CrmCodeValidator.trimToNull(request.batchCode()));
        ticket.setCustomerFeedbackAt(request.customerFeedbackAt());
        ticket.setExpectedFinishAt(request.expectedFinishAt());
        ticket.setResponsibleEmployeeId(request.responsibleEmployeeId());
        ticket.setDeptId(request.deptId());
        ticket.setIsQualityIssue(validateFlag(request.isQualityIssue(), "质量问题标识",
                CrmServiceConstants.FLAG_NO));
        ticket.setQmsIssueId(request.qmsIssueId());
        ticket.setErpReturnId(CrmCodeValidator.trimToNull(request.erpReturnId()));
        ticket.setErpRepairId(CrmCodeValidator.trimToNull(request.erpRepairId()));
        ticket.setRemarks(CrmCodeValidator.trimToNull(request.remarks()));
    }

    private List<CrmServiceTicketItemVO> insertItems(CrmServiceTicket ticket, List<CrmServiceDtos.ItemInput> items,
            Long operatorId, LocalDateTime now)
    {
        List<CrmServiceTicketItemVO> result = new ArrayList<>();
        int lineNo = 0;
        for (CrmServiceDtos.ItemInput input : items)
        {
            lineNo++;
            CrmServiceTicketItem item = new CrmServiceTicketItem();
            item.setId(IdWorker.getId());
            item.setCompanyId(ticket.getCompanyId());
            item.setTicketId(ticket.getId());
            item.setLineNo(lineNo);
            item.setProblemCategory(CrmCodeValidator.trimToNull(input.problemCategory()));
            item.setProductId(input.productId());
            item.setProductCode(CrmCodeValidator.trimToNull(input.productCode()));
            item.setProductName(CrmCodeValidator.trimToNull(input.productName()));
            item.setSpecification(CrmCodeValidator.trimToNull(input.specification()));
            item.setBatchCode(CrmCodeValidator.trimToNull(input.batchCode()));
            item.setAffectedQuantity(input.affectedQuantity());
            item.setAffectedUnit(CrmCodeValidator.trimToNull(input.affectedUnit()));
            item.setProblemDescription(CrmCodeValidator.requireText(input.problemDescription(), "问题描述"));
            item.setCustomerRequirement(CrmCodeValidator.trimToNull(input.customerRequirement()));
            prepareInsertAudit(item, operatorId, now);
            ticketItemMapper.insert(item);
            result.add(CrmServiceTicketItemVO.from(item));
        }
        return result;
    }

    private void persistTicketStatusChange(CrmServiceTicket ticket, Long operatorId, LocalDateTime now)
    {
        ticket.setUpdateBy(operatorId);
        ticket.setUpdateTime(now);
        int rows = ticketMapper.updateById(ticket);
        OptimisticLockUtils.checkUpdated(rows, TICKET_LABEL);
    }

    private CrmServiceProcess addProcessRecord(CrmServiceTicket ticket, String processType, String processTitle,
            String processContent, String investigationResult, String solutionContent, int isCustomerVisible,
            Long processEmployeeId, LocalDateTime nextFollowupAt, Long operatorId, LocalDateTime now)
    {
        CrmServiceProcess record = new CrmServiceProcess();
        record.setId(IdWorker.getId());
        record.setCompanyId(ticket.getCompanyId());
        record.setTicketId(ticket.getId());
        record.setProcessNo(processMapper.selectMaxProcessNo(ticket.getId(), ticket.getCompanyId()) + 1);
        record.setProcessType(processType);
        record.setProcessTitle(processTitle);
        record.setProcessContent(processContent);
        record.setInvestigationResult(investigationResult);
        record.setSolutionContent(solutionContent);
        record.setIsCustomerVisible(isCustomerVisible);
        record.setProcessEmployeeId(processEmployeeId);
        record.setProcessAt(now);
        record.setNextFollowupAt(nextFollowupAt);
        prepareInsertAudit(record, operatorId, now);
        processMapper.insert(record);
        return record;
    }

    private Long resolveProcessEmployeeId(CrmServiceTicket ticket, Long requestedEmployeeId)
    {
        if (requestedEmployeeId != null)
        {
            employeeValidator.requireActiveEmployee(requestedEmployeeId, "处理人员");
            return requestedEmployeeId;
        }
        if (ticket.getResponsibleEmployeeId() == null)
        {
            throw new ServiceException("服务单负责人不能为空，无法记录处理人");
        }
        return ticket.getResponsibleEmployeeId();
    }

    private String buildFeedbackProcessContent(int customerConfirmed, String satisfactionLevel,
            String feedbackContent, int needFollowup)
    {
        StringBuilder sb = new StringBuilder();
        sb.append("客户").append(customerConfirmed == CrmServiceConstants.FLAG_YES ? "已确认解决" : "未确认解决");
        if (satisfactionLevel != null)
        {
            sb.append("，满意度等级：").append(satisfactionLevel);
        }
        if (feedbackContent != null)
        {
            sb.append("，反馈内容：").append(feedbackContent);
        }
        if (needFollowup == CrmServiceConstants.FLAG_YES)
        {
            sb.append("，需要再次跟进");
        }
        return sb.toString();
    }

    private CrmServiceTicketDetailVO buildDetail(CrmServiceTicket ticket, String customerName,
            List<CrmServiceTicketItemVO> itemOverride)
    {
        Long companyId = ticket.getCompanyId();
        Long ticketId = ticket.getId();
        List<CrmServiceTicketItemVO> itemVOs;
        if (itemOverride != null)
        {
            itemVOs = itemOverride;
        }
        else
        {
            List<CrmServiceTicketItem> items = safeList(ticketItemMapper.selectList(
                    new LambdaQueryWrapper<CrmServiceTicketItem>()
                            .eq(CrmServiceTicketItem::getCompanyId, companyId)
                            .eq(CrmServiceTicketItem::getTicketId, ticketId)
                            .orderByAsc(CrmServiceTicketItem::getLineNo)
                            .orderByAsc(CrmServiceTicketItem::getId)));
            itemVOs = items.stream().map(CrmServiceTicketItemVO::from).toList();
        }
        List<CrmServiceAssignmentVO> assignmentVOs = safeList(assignmentMapper.selectList(
                new LambdaQueryWrapper<CrmServiceAssignment>()
                        .eq(CrmServiceAssignment::getCompanyId, companyId)
                        .eq(CrmServiceAssignment::getTicketId, ticketId)
                        .orderByAsc(CrmServiceAssignment::getAssignmentNo)))
                .stream().map(CrmServiceAssignmentVO::from).toList();
        List<CrmServiceProcessVO> processVOs = safeList(processMapper.selectList(
                new LambdaQueryWrapper<CrmServiceProcess>()
                        .eq(CrmServiceProcess::getCompanyId, companyId)
                        .eq(CrmServiceProcess::getTicketId, ticketId)
                        .orderByAsc(CrmServiceProcess::getProcessNo)))
                .stream().map(CrmServiceProcessVO::from).toList();
        List<CrmServiceFeedbackVO> feedbackVOs = safeList(feedbackMapper.selectList(
                new LambdaQueryWrapper<CrmServiceFeedback>()
                        .eq(CrmServiceFeedback::getCompanyId, companyId)
                        .eq(CrmServiceFeedback::getTicketId, ticketId)
                        .orderByAsc(CrmServiceFeedback::getFeedbackNo)))
                .stream().map(CrmServiceFeedbackVO::from).toList();
        return new CrmServiceTicketDetailVO(CrmServiceTicketVO.from(ticket, customerName), itemVOs, assignmentVOs,
                processVOs, feedbackVOs);
    }

    private Map<Long, String> loadCustomerNames(List<CrmServiceTicket> records)
    {
        Set<Long> customerIds = new LinkedHashSet<>();
        for (CrmServiceTicket ticket : records)
        {
            if (ticket != null && ticket.getCustomerId() != null)
            {
                customerIds.add(ticket.getCustomerId());
            }
        }
        if (customerIds.isEmpty())
        {
            return Map.of();
        }
        List<CrmCustomer> customers = customerMapper.selectBatchIds(customerIds);
        Map<Long, String> names = new HashMap<>();
        if (customers != null)
        {
            for (CrmCustomer customer : customers)
            {
                if (customer != null && customer.getId() != null)
                {
                    names.put(customer.getId(), customer.getCustomerName());
                }
            }
        }
        return names;
    }

    private String resolveCustomerName(Long customerId)
    {
        if (customerId == null)
        {
            return null;
        }
        CrmCustomer customer = customerMapper.selectById(customerId);
        return customer == null ? null : customer.getCustomerName();
    }

    private int validateFlag(Integer value, String label, int defaultValue)
    {
        if (value == null)
        {
            return defaultValue;
        }
        if (value != CrmServiceConstants.FLAG_NO && value != CrmServiceConstants.FLAG_YES)
        {
            throw new ServiceException(label + "仅支持0或1");
        }
        return value;
    }

    private void prepareInsertAudit(CrmAuditEntity entity, Long operatorId, LocalDateTime now)
    {
        entity.setCreateBy(operatorId);
        entity.setCreateTime(now);
        entity.setUpdateBy(operatorId);
        entity.setUpdateTime(now);
        entity.setDelFlag("0");
    }

    private static <T> List<T> safeList(List<T> list)
    {
        return list == null ? List.of() : list;
    }
}
