package com.bory.gad.affair.inspection.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.history.constants.AffairHistoryConstants;
import com.bory.gad.affair.history.service.IAffairHistoryService;
import com.bory.gad.affair.inspection.constants.InspectionConstants;
import com.bory.gad.affair.inspection.domain.InspectionRectification;
import com.bory.gad.affair.inspection.dto.InspectionRectificationCancelRequest;
import com.bory.gad.affair.inspection.dto.InspectionRectificationCompleteRequest;
import com.bory.gad.affair.inspection.dto.InspectionRectificationProcessRequest;
import com.bory.gad.affair.inspection.dto.InspectionRectificationQuery;
import com.bory.gad.affair.inspection.dto.InspectionRectificationRecheckRequest;
import com.bory.gad.affair.inspection.mapper.InspectionRectificationMapper;
import com.bory.gad.affair.inspection.service.IInspectionRectificationService;
import com.bory.gad.affair.inspection.vo.InspectionRectificationVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 行政巡检整改记录编排（gad_admin_inspection_rectification）。
 *
 * <p>整改状态：OPEN → PROCESSING（开始处理，可调整责任部门/责任人/期望完成时间）
 * → WAITING_RECHECK（提交完成，仅进入待复查，不得自动关闭）
 * →（复查 PASS）COMPLETED /（复查 FAIL）PROCESSING；
 * OPEN/PROCESSING/WAITING_RECHECK → CANCELLED（取消原因必填）。
 * 复查人不得为整改责任人本人；写操作成功后尽力追加业务历史，历史失败不阻断主流程。
 */
@Service
public class InspectionRectificationServiceImpl implements IInspectionRectificationService {

    private static final Logger log = LoggerFactory.getLogger(InspectionRectificationServiceImpl.class);

    private static final String BIZ = InspectionConstants.BIZ_RECTIFICATION;

    private final InspectionTxService txService;

    private final InspectionRectificationMapper rectificationMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final IAffairHistoryService historyService;

    private final ObjectMapper objectMapper;

    public InspectionRectificationServiceImpl(InspectionTxService txService,
                                              InspectionRectificationMapper rectificationMapper,
                                              IdempotencyGuard idempotencyGuard,
                                              CompanyScopeResolver companyScopeResolver,
                                              IAffairHistoryService historyService,
                                              ObjectMapper objectMapper) {
        this.txService = txService;
        this.rectificationMapper = rectificationMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.historyService = historyService;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<InspectionRectificationVO> page(InspectionRectificationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<InspectionRectification> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<InspectionRectification>lambdaQuery()
                .eq(InspectionRectification::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getRectificationStatus()),
                        InspectionRectification::getRectificationStatus,
                        upperOrNull(query.getRectificationStatus()))
                .eq(query.getResponsibleEmployeeId() != null,
                        InspectionRectification::getResponsibleEmployeeId, query.getResponsibleEmployeeId())
                .eq(query.getInspectionResultId() != null,
                        InspectionRectification::getInspectionResultId, query.getInspectionResultId());
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(InspectionRectification::getRectificationNo, kw).or()
                    .like(InspectionRectification::getRectificationDescription, kw));
        }
        if (Boolean.TRUE.equals(query.getOverdueOnly())) {
            wrapper.in(InspectionRectification::getRectificationStatus,
                            InspectionConstants.RECTIFICATION_ACTIVE_STATUSES)
                    .isNotNull(InspectionRectification::getExpectedCompleteAt)
                    .lt(InspectionRectification::getExpectedCompleteAt, LocalDateTime.now());
        }
        wrapper.orderByDesc(InspectionRectification::getCreatedAt)
                .orderByDesc(InspectionRectification::getId);
        IPage<InspectionRectification> source = rectificationMapper.selectPage(page, wrapper);
        Page<InspectionRectificationVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public InspectionRectificationVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        InspectionRectification rectification = requireRectification(company, id);
        return toVO(rectification);
    }

    // ------------------------------------------------------------ 流程动作

    @Override
    public void process(Long companyIdRaw, Long id, InspectionRectificationProcessRequest request,
                        String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long rectificationId = ValueFormats.requireId(id, "整改记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        InspectionRectificationProcessRequest req = request == null
                ? new InspectionRectificationProcessRequest() : request;
        Long departmentId = req.getResponsibleDepartmentId();
        Long employeeId = req.getResponsibleEmployeeId();
        LocalDateTime expectedCompleteAt = req.getExpectedCompleteAt();
        if (departmentId != null) {
            ValueFormats.requireId(departmentId, "责任部门ID");
        }
        if (employeeId != null) {
            ValueFormats.requireId(employeeId, "责任人ID");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, InspectionConstants.ACTION_PROCESS,
                str(companyId), str(rectificationId), str(departmentId), str(employeeId),
                str(expectedCompleteAt)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        InspectionRectification current = requireRectification(companyId, rectificationId);
        String fromStatus = current.getRectificationStatus();
        if (!InspectionConstants.RECTIFICATION_OPEN.equals(fromStatus)
                && !InspectionConstants.RECTIFICATION_PROCESSING.equals(fromStatus)) {
            throw new ServiceException("仅待处理或处理中的整改记录可开始处理，当前状态：" + fromStatus);
        }
        InspectionRectification patch = new InspectionRectification();
        patch.setRectificationStatus(InspectionConstants.RECTIFICATION_PROCESSING);
        patch.setResponsibleDepartmentId(departmentId);
        patch.setResponsibleEmployeeId(employeeId);
        patch.setExpectedCompleteAt(expectedCompleteAt);
        txService.transitionRectification(companyId, rectificationId, fromStatus, patch,
                InspectionConstants.ACTION_PROCESS, null, operator, key, fingerprint);
        recordHistory(companyId, rectificationId, AffairHistoryConstants.CHANGE_UPDATE, current,
                merge(current, patch), null, operator);
    }

    @Override
    public void complete(Long companyIdRaw, Long id, InspectionRectificationCompleteRequest request,
                         String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long rectificationId = ValueFormats.requireId(id, "整改记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String completionDescription = ValueFormats.requireText(request.getCompletionDescription(),
                "整改说明", 2000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, InspectionConstants.ACTION_COMPLETE,
                str(companyId), str(rectificationId), completionDescription));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        InspectionRectification current = requireRectification(companyId, rectificationId);
        String fromStatus = current.getRectificationStatus();
        if (!InspectionConstants.RECTIFICATION_PROCESSING.equals(fromStatus)) {
            throw new ServiceException("仅处理中的整改记录可提交完成，当前状态：" + fromStatus);
        }
        InspectionRectification patch = new InspectionRectification();
        patch.setRectificationStatus(InspectionConstants.RECTIFICATION_WAITING_RECHECK);
        patch.setCompletionDescription(completionDescription);
        patch.setCompletedAt(LocalDateTime.now());
        txService.transitionRectification(companyId, rectificationId, fromStatus, patch,
                InspectionConstants.ACTION_COMPLETE, null, operator, key, fingerprint);
        recordHistory(companyId, rectificationId, AffairHistoryConstants.CHANGE_SUBMIT, current,
                merge(current, patch), null, operator);
    }

    @Override
    public void recheck(Long companyIdRaw, Long id, InspectionRectificationRecheckRequest request,
                        String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long rectificationId = ValueFormats.requireId(id, "整改记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (!StringUtils.hasText(request.getDecision())) {
            throw new ServiceException("复查结论不能为空");
        }
        String decision = request.getDecision().trim().toUpperCase();
        if (!InspectionConstants.RECHECK_RESULTS.contains(decision)) {
            throw new ServiceException("复查结论不正确，仅支持 PASS/FAIL");
        }
        String remark = ValueFormats.trimToNull(request.getRemark(), 1000, "复查说明");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, InspectionConstants.ACTION_RECHECK,
                str(companyId), str(rectificationId), decision, trim(remark)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        InspectionRectification current = requireRectification(companyId, rectificationId);
        String fromStatus = current.getRectificationStatus();
        if (!InspectionConstants.RECTIFICATION_WAITING_RECHECK.equals(fromStatus)) {
            throw new ServiceException("仅待复查的整改记录可复查，当前状态：" + fromStatus);
        }
        if (current.getResponsibleEmployeeId() != null
                && current.getResponsibleEmployeeId().equals(operator.getOperatorId())) {
            throw new ServiceException("复查人不能是整改责任人本人，请交由他人复查");
        }
        InspectionRectification patch = new InspectionRectification();
        patch.setRecheckedBy(operator.getOperatorId());
        patch.setRecheckedAt(LocalDateTime.now());
        patch.setRecheckResult(decision);
        patch.setRectificationStatus(InspectionConstants.RECHECK_PASS.equals(decision)
                ? InspectionConstants.RECTIFICATION_COMPLETED
                : InspectionConstants.RECTIFICATION_PROCESSING);
        txService.transitionRectification(companyId, rectificationId, fromStatus, patch,
                InspectionConstants.ACTION_RECHECK, remark, operator, key, fingerprint);
        recordHistory(companyId, rectificationId, AffairHistoryConstants.CHANGE_REVIEW, current,
                merge(current, patch), remark, operator);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, InspectionRectificationCancelRequest request,
                       String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long rectificationId = ValueFormats.requireId(id, "整改记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = ValueFormats.requireText(actionReason(request), "取消原因", 1000);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, InspectionConstants.ACTION_CANCEL,
                str(companyId), str(rectificationId), reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        InspectionRectification current = requireRectification(companyId, rectificationId);
        String fromStatus = current.getRectificationStatus();
        if (!InspectionConstants.RECTIFICATION_CANCELLABLE_STATUSES.contains(fromStatus)) {
            throw new ServiceException("当前状态不可取消，当前状态：" + fromStatus);
        }
        InspectionRectification patch = new InspectionRectification();
        patch.setRectificationStatus(InspectionConstants.RECTIFICATION_CANCELLED);
        txService.transitionRectification(companyId, rectificationId, fromStatus, patch,
                InspectionConstants.ACTION_CANCEL, reason, operator, key, fingerprint);
        recordHistory(companyId, rectificationId, AffairHistoryConstants.CHANGE_CANCEL, current,
                merge(current, patch), reason, operator);
    }

    // ------------------------------------------------------------ 内部装配

    private InspectionRectification requireRectification(Long companyId, Long id) {
        Long rectificationId = ValueFormats.requireId(id, "整改记录ID");
        InspectionRectification rectification = txService.selectRectificationInCompany(companyId,
                rectificationId);
        if (rectification == null) {
            throw new ServiceException("巡检整改记录不存在或无权访问");
        }
        return rectification;
    }

    private InspectionRectification merge(InspectionRectification current, InspectionRectification patch) {
        InspectionRectification after = new InspectionRectification();
        after.setId(current.getId());
        after.setCompanyId(current.getCompanyId());
        after.setRectificationNo(current.getRectificationNo());
        after.setInspectionResultId(current.getInspectionResultId());
        after.setRectificationDescription(current.getRectificationDescription());
        after.setResponsibleDepartmentId(patch.getResponsibleDepartmentId() != null
                ? patch.getResponsibleDepartmentId() : current.getResponsibleDepartmentId());
        after.setResponsibleEmployeeId(patch.getResponsibleEmployeeId() != null
                ? patch.getResponsibleEmployeeId() : current.getResponsibleEmployeeId());
        after.setExpectedCompleteAt(patch.getExpectedCompleteAt() != null
                ? patch.getExpectedCompleteAt() : current.getExpectedCompleteAt());
        after.setRectificationStatus(patch.getRectificationStatus() != null
                ? patch.getRectificationStatus() : current.getRectificationStatus());
        after.setCompletedAt(patch.getCompletedAt() != null
                ? patch.getCompletedAt() : current.getCompletedAt());
        after.setCompletionDescription(patch.getCompletionDescription() != null
                ? patch.getCompletionDescription() : current.getCompletionDescription());
        after.setRecheckedBy(patch.getRecheckedBy() != null
                ? patch.getRecheckedBy() : current.getRecheckedBy());
        after.setRecheckedAt(patch.getRecheckedAt() != null
                ? patch.getRecheckedAt() : current.getRecheckedAt());
        after.setRecheckResult(patch.getRecheckResult() != null
                ? patch.getRecheckResult() : current.getRecheckResult());
        after.setCreatedBy(current.getCreatedBy());
        after.setCreatedAt(current.getCreatedAt());
        return after;
    }

    private void recordHistory(Long companyId, Long rectificationId, String changeType,
                               InspectionRectification before, InspectionRectification after, String reason,
                               OperatorContext operator) {
        if (historyService == null) {
            return;
        }
        try {
            String beforeJson = before == null ? null : objectMapper.writeValueAsString(snapshot(before));
            String afterJson = objectMapper.writeValueAsString(snapshot(after));
            historyService.record(companyId, AffairHistoryConstants.BUSINESS_INSPECTION, rectificationId,
                    changeType, beforeJson, afterJson, reason, operator.getOperatorId());
        } catch (Exception ex) {
            log.warn("巡检整改业务历史记录失败，不阻断主流程: companyId={}, rectificationId={}, changeType={}",
                    companyId, rectificationId, changeType, ex);
        }
    }

    private Map<String, Object> snapshot(InspectionRectification rectification) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("rectificationNo", rectification.getRectificationNo());
        map.put("inspectionResultId", ValueFormats.id(rectification.getInspectionResultId()));
        map.put("rectificationStatus", rectification.getRectificationStatus());
        map.put("responsibleDepartmentId", ValueFormats.id(rectification.getResponsibleDepartmentId()));
        map.put("responsibleEmployeeId", ValueFormats.id(rectification.getResponsibleEmployeeId()));
        map.put("expectedCompleteAt", ValueFormats.dateTime(rectification.getExpectedCompleteAt()));
        map.put("completionDescription", rectification.getCompletionDescription());
        map.put("recheckedBy", ValueFormats.id(rectification.getRecheckedBy()));
        map.put("recheckResult", rectification.getRecheckResult());
        return map;
    }

    private InspectionRectificationVO toVO(InspectionRectification rectification) {
        InspectionRectificationVO vo = new InspectionRectificationVO();
        vo.setId(ValueFormats.id(rectification.getId()));
        vo.setCompanyId(ValueFormats.id(rectification.getCompanyId()));
        vo.setRectificationNo(rectification.getRectificationNo());
        vo.setInspectionResultId(ValueFormats.id(rectification.getInspectionResultId()));
        vo.setRectificationDescription(rectification.getRectificationDescription());
        vo.setResponsibleDepartmentId(ValueFormats.id(rectification.getResponsibleDepartmentId()));
        vo.setResponsibleEmployeeId(ValueFormats.id(rectification.getResponsibleEmployeeId()));
        vo.setExpectedCompleteAt(ValueFormats.dateTime(rectification.getExpectedCompleteAt()));
        vo.setRectificationStatus(rectification.getRectificationStatus());
        vo.setCompletedAt(ValueFormats.dateTime(rectification.getCompletedAt()));
        vo.setCompletionDescription(rectification.getCompletionDescription());
        vo.setRecheckedBy(ValueFormats.id(rectification.getRecheckedBy()));
        vo.setRecheckedAt(ValueFormats.dateTime(rectification.getRecheckedAt()));
        vo.setRecheckResult(rectification.getRecheckResult());
        vo.setCreatedBy(ValueFormats.id(rectification.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(rectification.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(rectification.getUpdatedAt()));
        return vo;
    }

    private static String actionReason(InspectionRectificationCancelRequest request) {
        if (request == null) {
            return null;
        }
        if (StringUtils.hasText(request.getReason())) {
            return request.getReason();
        }
        if (StringUtils.hasText(request.getComment())) {
            return request.getComment();
        }
        return request.getRemark();
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String upperOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : null;
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
