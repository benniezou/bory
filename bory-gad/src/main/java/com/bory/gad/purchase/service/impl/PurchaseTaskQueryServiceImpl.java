package com.bory.gad.purchase.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.purchase.domain.PurchaseTask;
import com.bory.gad.purchase.domain.PurchaseTaskAssignee;
import com.bory.gad.purchase.domain.PurchaseTaskChange;
import com.bory.gad.purchase.domain.PurchaseTaskItem;
import com.bory.gad.purchase.dto.PurchaseTaskQuery;
import com.bory.gad.purchase.mapper.PurchaseExecutionMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskAssigneeMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskChangeMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskItemMapper;
import com.bory.gad.purchase.mapper.PurchaseTaskMapper;
import com.bory.gad.purchase.service.PurchaseTaskQueryService;
import com.bory.gad.purchase.vo.PurchaseTaskItemVO;
import com.bory.gad.purchase.vo.PurchaseTaskVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 采购任务读侧：查询强制带公司范围，动作矩阵由服务端计算（前端不猜状态机）。 */
@Service
public class PurchaseTaskQueryServiceImpl implements PurchaseTaskQueryService {

    private static final Logger log = LoggerFactory.getLogger(PurchaseTaskQueryServiceImpl.class);

    private final PurchaseTaskMapper taskMapper;

    private final PurchaseTaskItemMapper itemMapper;

    private final PurchaseTaskAssigneeMapper assigneeMapper;

    private final PurchaseTaskChangeMapper changeMapper;

    private final PurchaseExecutionMapper executionMapper;

    private final ObjectMapper objectMapper;

    public PurchaseTaskQueryServiceImpl(PurchaseTaskMapper taskMapper, PurchaseTaskItemMapper itemMapper,
                                        PurchaseTaskAssigneeMapper assigneeMapper,
                                        PurchaseTaskChangeMapper changeMapper,
                                        PurchaseExecutionMapper executionMapper,
                                        ObjectMapper objectMapper) {
        this.taskMapper = taskMapper;
        this.itemMapper = itemMapper;
        this.assigneeMapper = assigneeMapper;
        this.changeMapper = changeMapper;
        this.executionMapper = executionMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public IPage<PurchaseTaskVO> page(PurchaseTaskQuery query) {
        if (query.getCompanyId() == null) {
            throw new ServiceException("缺少公司ID");
        }
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        LambdaQueryWrapper<PurchaseTask> wrapper = Wrappers.<PurchaseTask>lambdaQuery()
                .eq(PurchaseTask::getCompanyId, query.getCompanyId())
                .eq(query.getRequestId() != null, PurchaseTask::getRequestId, query.getRequestId())
                .eq(StringUtils.hasText(query.getStatus()), PurchaseTask::getStatus, trim(query.getStatus()))
                .eq(StringUtils.hasText(query.getAcceptStatus()), PurchaseTask::getAcceptStatus,
                        trim(query.getAcceptStatus()))
                .eq(StringUtils.hasText(query.getConfirmStatus()), PurchaseTask::getConfirmStatus,
                        trim(query.getConfirmStatus()))
                .eq(StringUtils.hasText(query.getDemandType()), PurchaseTask::getDemandType,
                        trim(query.getDemandType()))
                .eq(query.getOwnerUserId() != null, PurchaseTask::getOwnerUserId, query.getOwnerUserId());
        String keyword = trim(query.getKeyword());
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(PurchaseTask::getTaskNo, keyword)
                    .or().like(PurchaseTask::getTaskTitle, keyword)
                    .or().like(PurchaseTask::getRequestNoSnapshot, keyword));
        }
        if (Boolean.TRUE.equals(query.getOnlyMine())) {
            Long me = OperatorContext.current().getOperatorId();
            wrapper.and(w -> w.eq(PurchaseTask::getOwnerUserId, me).or()
                    .apply("EXISTS (SELECT 1 FROM gad_purchase_task_assignee a"
                            + " WHERE a.task_id = gad_purchase_task.id AND a.user_id = {0}"
                            + " AND a.revoked_at IS NULL AND a.del_flag = '0')", me));
        }
        wrapper.orderByDesc(PurchaseTask::getUpdatedAt).orderByDesc(PurchaseTask::getId);
        Map<Long, String> nameCache = new HashMap<>();
        IPage<PurchaseTask> source = taskMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return source.convert(task -> toVO(task, nameCache, false));
    }

    @Override
    public PurchaseTaskVO detail(Long companyId, Long id) {
        PurchaseTask task = requireTask(companyId, id);
        Map<Long, String> nameCache = new HashMap<>();
        PurchaseTaskVO vo = toVO(task, nameCache, true);
        vo.setLines(buildLines(companyId, task.getId()));
        vo.setAssignees(buildAssignees(task.getId()));
        vo.setChanges(buildChanges(task.getId()));
        vo.setAvailableActions(computeActions(task));
        return vo;
    }

    @Override
    public List<String> availableActions(Long companyId, Long id) {
        return computeActions(requireTask(companyId, id));
    }

    // ------------------------------------------------------------ 动作矩阵

    private List<String> computeActions(PurchaseTask task) {
        OperatorContext operator = OperatorContext.current();
        List<String> actions = new ArrayList<>();
        boolean owner = Objects.equals(task.getOwnerUserId(), operator.getOperatorId());
        boolean participant = owner || isParticipant(task.getId(), operator.getOperatorId());
        String status = task.getStatus();
        if (PurchaseTask.STATUS_DRAFT.equals(status)) {
            actions.addAll(Arrays.asList("EDIT", "ASSIGN", "CANCEL", "REMOVE"));
        } else if (PurchaseTask.STATUS_ASSIGNED.equals(status)) {
            if (owner && PurchaseTask.ACCEPT_PENDING.equals(task.getAcceptStatus())) {
                actions.addAll(Arrays.asList("ACCEPT", "DECLINE"));
            }
            actions.addAll(Arrays.asList("ASSIGN", "REASSIGN", "CHANGE", "CANCEL", "CLOSE"));
        } else if (PurchaseTask.STATUS_IN_PROGRESS.equals(status)
                || PurchaseTask.STATUS_PARTIAL_COMPLETED.equals(status)) {
            if (participant) {
                actions.add("EXECUTE");
            }
            actions.addAll(Arrays.asList("REASSIGN", "CHANGE"));
            if (PurchaseTask.CONFIRM_PENDING.equals(task.getConfirmStatus())) {
                actions.add("CONFIRM");
            }
            actions.addAll(Arrays.asList("CANCEL", "CLOSE"));
        } else if (PurchaseTask.STATUS_COMPLETED.equals(status)) {
            if (PurchaseTask.CONFIRM_PENDING.equals(task.getConfirmStatus())
                    || PurchaseTask.CONFIRM_NOT_CHECKED.equals(task.getConfirmStatus())) {
                actions.add("CONFIRM");
            }
            actions.addAll(Arrays.asList("CHANGE", "REOPEN", "CLOSE"));
        } else if (PurchaseTask.STATUS_CLOSED.equals(status)) {
            actions.add("REOPEN");
        }
        long pending = changeMapper.selectCount(Wrappers.<PurchaseTaskChange>lambdaQuery()
                .eq(PurchaseTaskChange::getTaskId, task.getId())
                .eq(PurchaseTaskChange::getReviewStatus, PurchaseTaskChange.REVIEW_PENDING));
        if (pending > 0) {
            actions.add("REVIEW");
        }
        return actions;
    }

    private boolean isParticipant(Long taskId, Long userId) {
        return assigneeMapper.selectCount(Wrappers.<PurchaseTaskAssignee>lambdaQuery()
                .eq(PurchaseTaskAssignee::getTaskId, taskId)
                .eq(PurchaseTaskAssignee::getUserId, userId)
                .isNull(PurchaseTaskAssignee::getRevokedAt)) > 0;
    }

    // ------------------------------------------------------------ 装配

    private List<PurchaseTaskItemVO> buildLines(Long companyId, Long taskId) {
        Map<Long, BigDecimal> executed = new HashMap<>();
        for (Map<String, Object> row : executionMapper.selectNetExecutedByTask(companyId, taskId)) {
            Object key = row.get("taskItemId");
            if (key != null) {
                executed.put(((Number) key).longValue(), toDecimal(row.get("netQty")));
            }
        }
        List<PurchaseTaskItemVO> result = new ArrayList<>();
        for (PurchaseTaskItem item : itemMapper.selectList(Wrappers.<PurchaseTaskItem>lambdaQuery()
                .eq(PurchaseTaskItem::getTaskId, taskId)
                .orderByAsc(PurchaseTaskItem::getId))) {
            PurchaseTaskItemVO vo = new PurchaseTaskItemVO();
            vo.setId(str(item.getId()));
            vo.setTaskId(str(item.getTaskId()));
            vo.setRequestLineId(str(item.getRequestLineId()));
            vo.setItemId(str(item.getItemId()));
            vo.setItemCodeSnapshot(item.getItemCodeSnapshot());
            vo.setItemNameSnapshot(item.getItemNameSnapshot());
            vo.setSpecificationSnapshot(item.getSpecificationSnapshot());
            vo.setUnitCode(item.getUnitCode());
            vo.setStockUnitCode(item.getStockUnitCode());
            vo.setConversionFactor(dec(item.getConversionFactor()));
            vo.setRequestedQty(dec(item.getRequestedQty()));
            vo.setAssignedQty(dec(item.getAssignedQty()));
            BigDecimal net = executed.getOrDefault(item.getId(), BigDecimal.ZERO);
            vo.setExecutedQty(dec(net));
            vo.setLineStatus(item.getLineStatus());
            vo.setCancelReason(item.getCancelReason());
            vo.setRemark(item.getRemark());
            result.add(vo);
        }
        return result;
    }

    private List<PurchaseTaskVO.AssigneeVO> buildAssignees(Long taskId) {
        List<PurchaseTaskVO.AssigneeVO> result = new ArrayList<>();
        for (PurchaseTaskAssignee assignee : assigneeMapper.selectList(
                Wrappers.<PurchaseTaskAssignee>lambdaQuery()
                        .eq(PurchaseTaskAssignee::getTaskId, taskId)
                        .orderByAsc(PurchaseTaskAssignee::getId))) {
            PurchaseTaskVO.AssigneeVO vo = new PurchaseTaskVO.AssigneeVO();
            vo.setId(str(assignee.getId()));
            vo.setUserId(str(assignee.getUserId()));
            vo.setUserName(assignee.getUserNameSnapshot());
            vo.setNickName(assignee.getNickNameSnapshot());
            vo.setParticipantRole(assignee.getParticipantRole());
            vo.setAssignedBy(str(assignee.getAssignedBy()));
            vo.setAssignedAt(assignee.getAssignedAt() == null ? null : assignee.getAssignedAt().toString());
            vo.setRevokedAt(assignee.getRevokedAt() == null ? null : assignee.getRevokedAt().toString());
            result.add(vo);
        }
        return result;
    }

    private List<PurchaseTaskVO.ChangeVO> buildChanges(Long taskId) {
        List<PurchaseTaskVO.ChangeVO> result = new ArrayList<>();
        for (PurchaseTaskChange change : changeMapper.selectList(
                Wrappers.<PurchaseTaskChange>lambdaQuery()
                        .eq(PurchaseTaskChange::getTaskId, taskId)
                        .orderByDesc(PurchaseTaskChange::getChangedAt)
                        .orderByDesc(PurchaseTaskChange::getId))) {
            PurchaseTaskVO.ChangeVO vo = new PurchaseTaskVO.ChangeVO();
            vo.setId(str(change.getId()));
            vo.setTaskId(str(change.getTaskId()));
            vo.setChangeType(change.getChangeType());
            vo.setBeforeJson(change.getBeforeJson());
            vo.setAfterJson(change.getAfterJson());
            vo.setChangeReason(change.getChangeReason());
            vo.setReviewStatus(change.getReviewStatus());
            vo.setChangedBy(str(change.getChangedBy()));
            vo.setChangedAt(change.getChangedAt() == null ? null : change.getChangedAt().toString());
            vo.setReviewedBy(str(change.getReviewedBy()));
            vo.setReviewedAt(change.getReviewedAt() == null ? null : change.getReviewedAt().toString());
            vo.setReviewOpinion(change.getReviewOpinion());
            result.add(vo);
        }
        return result;
    }

    private PurchaseTaskVO toVO(PurchaseTask task, Map<Long, String> nameCache, boolean withActions) {
        PurchaseTaskVO vo = new PurchaseTaskVO();
        vo.setId(str(task.getId()));
        vo.setCompanyId(str(task.getCompanyId()));
        vo.setTaskNo(task.getTaskNo());
        vo.setTaskTitle(task.getTaskTitle());
        vo.setRequestId(str(task.getRequestId()));
        vo.setRequestNoSnapshot(task.getRequestNoSnapshot());
        vo.setApplicantId(str(task.getApplicantId()));
        vo.setApplicantDeptId(str(task.getApplicantDeptId()));
        vo.setOwnerUserId(str(task.getOwnerUserId()));
        if (task.getOwnerUserId() != null) {
            vo.setOwnerName(nameCache.computeIfAbsent(task.getOwnerUserId(), uid -> {
                Map<String, Object> snapshot = assigneeMapper.selectUserSnapshot(uid);
                return snapshot == null ? "" : String.valueOf(snapshot.get("nickName"));
            }));
        }
        vo.setStatus(task.getStatus());
        vo.setAcceptStatus(task.getAcceptStatus());
        vo.setConfirmStatus(task.getConfirmStatus());
        vo.setDemandType(task.getDemandType());
        vo.setBudgetAmount(dec(task.getBudgetAmount()));
        vo.setCurrencyCode(task.getCurrencyCode());
        vo.setPlannedStartDate(task.getPlannedStartDate() == null ? null : task.getPlannedStartDate().toString());
        vo.setPlannedFinishDate(task.getPlannedFinishDate() == null ? null : task.getPlannedFinishDate().toString());
        vo.setDeliveryLocationId(str(task.getDeliveryLocationId()));
        vo.setDeliveryAddressSnapshot(task.getDeliveryAddressSnapshot());
        vo.setAttachmentRefs(readJson(task.getAttachmentRefs()));
        vo.setAssignRemark(task.getAssignRemark());
        vo.setAssignedBy(str(task.getAssignedBy()));
        vo.setAssignedAt(task.getAssignedAt() == null ? null : task.getAssignedAt().toString());
        vo.setCompletedBy(str(task.getCompletedBy()));
        vo.setCompletedAt(task.getCompletedAt() == null ? null : task.getCompletedAt().toString());
        vo.setClosedFlag(task.getClosedFlag());
        vo.setClosedBy(str(task.getClosedBy()));
        vo.setClosedAt(task.getClosedAt() == null ? null : task.getClosedAt().toString());
        vo.setCloseReason(task.getCloseReason());
        vo.setRemark(task.getRemark());
        vo.setVersion(task.getVersionNo());
        vo.setCreatedBy(str(task.getCreatedBy()));
        vo.setCreatedAt(task.getCreatedAt() == null ? null : task.getCreatedAt().toString());
        vo.setUpdatedBy(str(task.getUpdatedBy()));
        vo.setUpdatedAt(task.getUpdatedAt() == null ? null : task.getUpdatedAt().toString());
        if (withActions) {
            vo.setAvailableActions(computeActions(task));
        }
        return vo;
    }

    private List<String> readJson(String json) {
        if (!StringUtils.hasText(json)) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() { });
        } catch (tools.jackson.core.JacksonException ex) {
            log.warn("采购任务附件引用非合法 JSON，返回空列表: jsonLength={}", json.length(), ex);
            return Collections.emptyList();
        }
    }

    private PurchaseTask requireTask(Long companyId, Long id) {
        if (companyId == null || id == null) {
            throw new ServiceException("缺少公司ID或任务ID");
        }
        PurchaseTask task = taskMapper.selectOne(Wrappers.<PurchaseTask>lambdaQuery()
                .eq(PurchaseTask::getId, id)
                .eq(PurchaseTask::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (task == null) {
            throw new ServiceException("采购任务不存在或无权访问");
        }
        return task;
    }

    private static String str(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String dec(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static BigDecimal toDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        return new BigDecimal(value.toString());
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
