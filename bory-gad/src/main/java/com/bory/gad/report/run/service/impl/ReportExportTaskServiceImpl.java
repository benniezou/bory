package com.bory.gad.report.run.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.run.constants.ReportRunConstants;
import com.bory.gad.report.run.domain.ReportExportTask;
import com.bory.gad.report.run.domain.ReportRun;
import com.bory.gad.report.run.dto.ReportExportTaskActionRequest;
import com.bory.gad.report.run.dto.ReportExportTaskCreateRequest;
import com.bory.gad.report.run.dto.ReportExportTaskQuery;
import com.bory.gad.report.run.mapper.ReportExportTaskMapper;
import com.bory.gad.report.run.mapper.ReportRunMapper;
import com.bory.gad.report.run.service.IReportExportTaskService;
import com.bory.gad.report.run.vo.ReportExportTaskVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表导出任务编排（gad_report_export_task）：
 * export_no 由系统统一发号（拒绝手工填写）；创建时固化申请人/字段快照/数据权限快照/脱敏规则标志，
 * 字段与权限快照必须为合法 JSON；关联运行记录须同公司且属于同一报表；
 * 大数据量导出走异步任务状态机：PENDING→RUNNING→SUCCESS/FAILED/CANCELLED，PENDING→CANCELLED，
 * SUCCESS→EXPIRED，FAILED/CANCELLED/EXPIRED 终态。
 */
@Service
public class ReportExportTaskServiceImpl implements IReportExportTaskService {

    private static final String BIZ = ReportRunConstants.BIZ_EXPORT_TASK;

    private final ReportExportTaskTxService txService;

    private final ReportExportTaskMapper taskMapper;

    private final ReportRunMapper runMapper;

    private final ReportDefinitionMapper definitionMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportExportTaskServiceImpl(ReportExportTaskTxService txService,
                                       ReportExportTaskMapper taskMapper,
                                       ReportRunMapper runMapper,
                                       ReportDefinitionMapper definitionMapper,
                                       IdempotencyGuard idempotencyGuard,
                                       CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.taskMapper = taskMapper;
        this.runMapper = runMapper;
        this.definitionMapper = definitionMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportExportTaskVO> page(ReportExportTaskQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportRunSupport.requireCompany(query.getCompanyId());
        ReportRunSupport.checkOptionalId(query.getReportId(), "报表ID");
        ReportRunSupport.checkOptionalId(query.getReportRunId(), "报表运行ID");
        ReportRunSupport.checkOptionalId(query.getRequestedBy(), "申请人ID");
        String exportFormat = ReportRunSupport.normalizeOptionalOrNull(query.getExportFormat(),
                ReportRunConstants.EXPORT_FORMATS, "导出格式");
        String taskStatus = ReportRunSupport.normalizeOptionalOrNull(query.getTaskStatus(),
                ReportRunConstants.TASK_STATUSES, "任务状态");
        long pageNum = ReportRunSupport.pageNum(query.getPageNum());
        long pageSize = ReportRunSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ReportExportTask>lambdaQuery()
                .eq(ReportExportTask::getCompanyId, companyId)
                .eq(query.getReportId() != null, ReportExportTask::getReportId,
                        query.getReportId())
                .eq(query.getReportRunId() != null, ReportExportTask::getReportRunId,
                        query.getReportRunId())
                .eq(query.getRequestedBy() != null, ReportExportTask::getRequestedBy,
                        query.getRequestedBy())
                .eq(exportFormat != null, ReportExportTask::getExportFormat, exportFormat)
                .eq(taskStatus != null, ReportExportTask::getTaskStatus, taskStatus)
                .orderByDesc(ReportExportTask::getRequestedAt)
                .orderByDesc(ReportExportTask::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ReportExportTask::getExportNo, keyword)
                    .or().like(ReportExportTask::getFileName, keyword));
        }
        Page<ReportExportTask> page = new Page<>(pageNum, pageSize);
        IPage<ReportExportTask> source = taskMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportExportTaskVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportExportTask> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(ReportExportTaskServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportExportTaskVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportRunSupport.requireCompany(companyId);
        Long taskId = ValueFormats.requireId(id, "导出任务ID");
        return toVO(requireAccessible(resolvedCompanyId, taskId));
    }

    // ------------------------------------------------------------ 创建

    @Override
    public String create(ReportExportTaskCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ReportRunSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        if (StringUtils.hasText(request.getExportNo())) {
            throw new ServiceException("导出任务编号由系统生成，不允许手工填写");
        }
        Long reportId = ValueFormats.requireId(request.getReportId(), "报表ID");
        requireReport(companyId, reportId);
        Long reportRunId = request.getReportRunId();
        ReportRunSupport.checkOptionalId(reportRunId, "报表运行记录ID");
        if (reportRunId != null) {
            ReportRun run = runMapper.selectById(reportRunId);
            if (run == null || !companyId.equals(run.getCompanyId())) {
                throw new ServiceException("报表运行记录不存在或无权访问");
            }
            if (!reportId.equals(run.getReportId())) {
                throw new ServiceException("报表运行记录与报表不匹配");
            }
        }
        String exportFormat = ReportRunSupport.normalizeRequired(request.getExportFormat(),
                ReportRunConstants.EXPORT_FORMATS, "导出格式");
        String exportParameters = ReportRunSupport.normalizeJsonOrNull(
                request.getExportParameters(), ReportRunConstants.JSON_MAX_LEN, "导出参数快照");
        String fieldSnapshot = ReportRunSupport.normalizeJsonRequired(request.getFieldSnapshot(),
                ReportRunConstants.JSON_MAX_LEN, "导出字段快照");
        String permissionSnapshot = ReportRunSupport.normalizeJsonRequired(
                request.getPermissionSnapshot(), ReportRunConstants.JSON_MAX_LEN, "导出权限快照");
        int maskingApplied = ReportRunSupport.flag(request.getMaskingApplied(), 1, "脱敏标志");
        Long requestedBy = request.getRequestedBy() == null ? operator.getOperatorId()
                : request.getRequestedBy();
        if (!operator.getOperatorId().equals(requestedBy)) {
            throw new ServiceException("申请人必须为当前操作人");
        }
        String reason = ReportRunSupport.reasonOrDefault(request.getReason(),
                ReportRunConstants.DEFAULT_EXPORT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_CREATE, ReportRunSupport.str(companyId),
                ReportRunSupport.str(reportId), ReportRunSupport.str(reportRunId), exportFormat,
                ReportRunSupport.str(exportParameters), fieldSnapshot, permissionSnapshot,
                String.valueOf(maskingApplied), ReportRunSupport.str(requestedBy), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ReportExportTask task = new ReportExportTask();
        task.setCompanyId(companyId);
        task.setReportId(reportId);
        task.setReportRunId(reportRunId);
        task.setExportFormat(exportFormat);
        task.setExportParameters(exportParameters);
        task.setFieldSnapshot(fieldSnapshot);
        task.setPermissionSnapshot(permissionSnapshot);
        task.setMaskingApplied(maskingApplied);
        task.setRequestedBy(requestedBy);
        return String.valueOf(txService.create(task, reason, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 状态流转

    @Override
    public void start(Long companyId, Long id, ReportExportTaskActionRequest request,
                      String rawKey) {
        ReportExportTaskActionRequest req = request == null ? new ReportExportTaskActionRequest()
                : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = resolveWritableCompany(companyId, req.getCompanyId(), operator);
        Long taskId = ValueFormats.requireId(id, "导出任务ID");
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportRunConstants.DEFAULT_EXPORT_START_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_START, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(taskId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportExportTask current = requireAccessible(resolvedCompanyId, taskId);
        if (!ReportRunConstants.TASK_STATUS_PENDING.equals(current.getTaskStatus())) {
            throw new ServiceException("仅待执行(PENDING)的导出任务可开始，当前状态："
                    + current.getTaskStatus());
        }
        txService.start(current, reason, operator, key, fingerprint);
    }

    @Override
    public void complete(Long companyId, Long id, ReportExportTaskActionRequest request,
                         String rawKey) {
        ReportExportTaskActionRequest req = request == null ? new ReportExportTaskActionRequest()
                : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = resolveWritableCompany(companyId, req.getCompanyId(), operator);
        Long taskId = ValueFormats.requireId(id, "导出任务ID");
        Long fileRelationId = ValueFormats.requireId(req.getFileRelationId(),
                "导出文件公共附件关系ID");
        String fileName = ValueFormats.requireText(req.getFileName(), "导出文件名",
                ReportRunConstants.FILE_NAME_MAX_LEN);
        if (req.getFileSize() == null) {
            throw new ServiceException("文件大小不能为空");
        }
        long fileSize = ReportRunSupport.nonNegativeLong(req.getFileSize(), 0L, "文件大小");
        LocalDateTime expiresAt = req.getExpiresAt();
        if (expiresAt != null && !expiresAt.isAfter(LocalDateTime.now())) {
            throw new ServiceException("文件过期时间必须晚于当前时间");
        }
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportRunConstants.DEFAULT_EXPORT_COMPLETE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_COMPLETE, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(taskId), ReportRunSupport.str(fileRelationId), fileName,
                String.valueOf(fileSize), ReportRunSupport.str(expiresAt), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportExportTask current = requireAccessible(resolvedCompanyId, taskId);
        if (!ReportRunConstants.TASK_STATUS_RUNNING.equals(current.getTaskStatus())) {
            throw new ServiceException("仅执行中(RUNNING)的导出任务可完成，当前状态："
                    + current.getTaskStatus());
        }
        txService.complete(current, fileRelationId, fileName, fileSize, expiresAt, reason,
                operator, key, fingerprint);
    }

    @Override
    public void fail(Long companyId, Long id, ReportExportTaskActionRequest request,
                     String rawKey) {
        ReportExportTaskActionRequest req = request == null ? new ReportExportTaskActionRequest()
                : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = resolveWritableCompany(companyId, req.getCompanyId(), operator);
        Long taskId = ValueFormats.requireId(id, "导出任务ID");
        String errorMessage = ValueFormats.requireText(req.getErrorMessage(), "失败原因",
                ReportRunConstants.ERROR_MESSAGE_MAX_LEN);
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportRunConstants.DEFAULT_EXPORT_FAIL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_FAIL, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(taskId), errorMessage, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportExportTask current = requireAccessible(resolvedCompanyId, taskId);
        if (!ReportRunConstants.TASK_STATUS_RUNNING.equals(current.getTaskStatus())) {
            throw new ServiceException("仅执行中(RUNNING)的导出任务可标记失败，当前状态："
                    + current.getTaskStatus());
        }
        txService.fail(current, errorMessage, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, ReportExportTaskActionRequest request,
                       String rawKey) {
        ReportExportTaskActionRequest req = request == null ? new ReportExportTaskActionRequest()
                : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = resolveWritableCompany(companyId, req.getCompanyId(), operator);
        Long taskId = ValueFormats.requireId(id, "导出任务ID");
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportRunConstants.DEFAULT_EXPORT_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_CANCEL, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(taskId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportExportTask current = requireAccessible(resolvedCompanyId, taskId);
        if (!ReportRunConstants.canTaskTransit(current.getTaskStatus(),
                ReportRunConstants.TASK_STATUS_CANCELLED)) {
            throw new ServiceException("当前状态 " + current.getTaskStatus()
                    + " 不允许取消导出任务");
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    @Override
    public void expire(Long companyId, Long id, ReportExportTaskActionRequest request,
                       String rawKey) {
        ReportExportTaskActionRequest req = request == null ? new ReportExportTaskActionRequest()
                : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = resolveWritableCompany(companyId, req.getCompanyId(), operator);
        Long taskId = ValueFormats.requireId(id, "导出任务ID");
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportRunConstants.DEFAULT_EXPORT_EXPIRE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_EXPIRE, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(taskId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportExportTask current = requireAccessible(resolvedCompanyId, taskId);
        if (!ReportRunConstants.canTaskTransit(current.getTaskStatus(),
                ReportRunConstants.TASK_STATUS_EXPIRED)) {
            throw new ServiceException("仅执行成功(SUCCESS)的导出任务可标记过期，当前状态："
                    + current.getTaskStatus());
        }
        txService.expire(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private Long resolveWritableCompany(Long pathCompanyId, Long bodyCompanyId,
                                        OperatorContext operator) {
        Long resolvedCompanyId = ReportRunSupport.requireCompany(
                ReportRunSupport.resolveCompany(pathCompanyId, bodyCompanyId));
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        return resolvedCompanyId;
    }

    private ReportExportTask requireAccessible(Long companyId, Long taskId) {
        ReportExportTask task = taskMapper.selectById(taskId);
        if (task == null || companyId == null || !companyId.equals(task.getCompanyId())) {
            throw new ServiceException("报表导出任务不存在或无权访问");
        }
        return task;
    }

    private void requireReport(Long companyId, Long reportId) {
        ReportDefinition definition = definitionMapper.selectById(reportId);
        if (definition == null) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        if (definition.getCompanyId() != null && !definition.getCompanyId().equals(companyId)) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
    }

    private static ReportExportTaskVO toVO(ReportExportTask task) {
        ReportExportTaskVO vo = new ReportExportTaskVO();
        vo.setId(ValueFormats.id(task.getId()));
        vo.setCompanyId(ValueFormats.id(task.getCompanyId()));
        vo.setExportNo(task.getExportNo());
        vo.setReportId(ValueFormats.id(task.getReportId()));
        vo.setReportRunId(ValueFormats.id(task.getReportRunId()));
        vo.setExportFormat(task.getExportFormat());
        vo.setExportParameters(task.getExportParameters());
        vo.setFieldSnapshot(task.getFieldSnapshot());
        vo.setPermissionSnapshot(task.getPermissionSnapshot());
        vo.setMaskingApplied(task.getMaskingApplied());
        vo.setTaskStatus(task.getTaskStatus());
        vo.setFileRelationId(ValueFormats.id(task.getFileRelationId()));
        vo.setFileName(task.getFileName());
        vo.setFileSize(task.getFileSize());
        vo.setExpiresAt(ReportRunSupport.dateTime(task.getExpiresAt()));
        vo.setErrorMessage(task.getErrorMessage());
        vo.setRequestedBy(ValueFormats.id(task.getRequestedBy()));
        vo.setRequestedAt(ReportRunSupport.dateTime(task.getRequestedAt()));
        vo.setCompletedAt(ReportRunSupport.dateTime(task.getCompletedAt()));
        return vo;
    }
}
