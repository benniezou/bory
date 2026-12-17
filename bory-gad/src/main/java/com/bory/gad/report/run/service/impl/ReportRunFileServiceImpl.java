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
import com.bory.gad.report.run.constants.ReportRunConstants;
import com.bory.gad.report.run.domain.ReportRun;
import com.bory.gad.report.run.domain.ReportRunFile;
import com.bory.gad.report.run.dto.ReportRunFileActionRequest;
import com.bory.gad.report.run.dto.ReportRunFileBindRequest;
import com.bory.gad.report.run.dto.ReportRunFileQuery;
import com.bory.gad.report.run.mapper.ReportRunFileMapper;
import com.bory.gad.report.run.mapper.ReportRunMapper;
import com.bory.gad.report.run.service.IReportRunFileService;
import com.bory.gad.report.run.vo.ReportRunFileVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表运行结果文件编排（gad_report_run_file）：
 * 仅执行成功(SUCCESS)的报表运行可绑定结果文件；(report_run_id, file_relation_id) 唯一，重复绑定拒绝；
 * 下载有效期如填必须晚于当前时间；详情拒绝已过期文件；失效仅 ACTIVE → INACTIVE 且重复失效拒绝。
 */
@Service
public class ReportRunFileServiceImpl implements IReportRunFileService {

    private static final String BIZ = ReportRunConstants.BIZ_RUN_FILE;

    private final ReportRunFileTxService txService;

    private final ReportRunFileMapper runFileMapper;

    private final ReportRunMapper runMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportRunFileServiceImpl(ReportRunFileTxService txService,
                                    ReportRunFileMapper runFileMapper,
                                    ReportRunMapper runMapper,
                                    IdempotencyGuard idempotencyGuard,
                                    CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.runFileMapper = runFileMapper;
        this.runMapper = runMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportRunFileVO> page(ReportRunFileQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportRunSupport.requireCompany(query.getCompanyId());
        ReportRunSupport.checkOptionalId(query.getReportRunId(), "报表运行ID");
        String fileType = ReportRunSupport.normalizeOptionalOrNull(query.getFileType(),
                ReportRunConstants.FILE_TYPES, "文件类型");
        String fileStatus = ReportRunSupport.normalizeOptionalOrNull(query.getFileStatus(),
                ReportRunConstants.FILE_STATUSES, "文件状态");
        long pageNum = ReportRunSupport.pageNum(query.getPageNum());
        long pageSize = ReportRunSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ReportRunFile>lambdaQuery()
                .eq(ReportRunFile::getCompanyId, companyId)
                .eq(query.getReportRunId() != null, ReportRunFile::getReportRunId,
                        query.getReportRunId())
                .eq(fileType != null, ReportRunFile::getFileType, fileType)
                .eq(fileStatus != null, ReportRunFile::getFileStatus, fileStatus)
                .orderByDesc(ReportRunFile::getCreatedAt)
                .orderByDesc(ReportRunFile::getId);
        Page<ReportRunFile> page = new Page<>(pageNum, pageSize);
        IPage<ReportRunFile> source = runFileMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportRunFileVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportRunFile> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        LocalDateTime now = LocalDateTime.now();
        result.setRecords(records.stream().map(file -> toVO(file, now))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportRunFileVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportRunSupport.requireCompany(companyId);
        Long fileId = ValueFormats.requireId(id, "结果文件ID");
        ReportRunFile file = requireAccessible(resolvedCompanyId, fileId);
        LocalDateTime now = LocalDateTime.now();
        if (isExpired(file, now)) {
            throw new ServiceException("报表运行结果文件已过期或不可用");
        }
        return toVO(file, now);
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String bind(ReportRunFileBindRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ReportRunSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long reportRunId = ValueFormats.requireId(request.getReportRunId(), "报表运行ID");
        Long fileRelationId = ValueFormats.requireId(request.getFileRelationId(), "公共附件关系ID");
        String fileType = ReportRunSupport.normalizeRequired(request.getFileType(),
                ReportRunConstants.FILE_TYPES, "文件类型");
        String fileName = ValueFormats.requireText(request.getFileName(), "文件名称",
                ReportRunConstants.FILE_NAME_MAX_LEN);
        Long fileSize = request.getFileSize();
        if (fileSize != null && fileSize < 0L) {
            throw new ServiceException("文件大小不能为负数");
        }
        LocalDateTime expiresAt = request.getExpiresAt();
        if (expiresAt != null && !expiresAt.isAfter(LocalDateTime.now())) {
            throw new ServiceException("下载有效期必须晚于当前时间");
        }
        String reason = ReportRunSupport.reasonOrDefault(request.getReason(),
                ReportRunConstants.DEFAULT_RUN_FILE_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_CREATE, ReportRunSupport.str(companyId),
                ReportRunSupport.str(reportRunId), ReportRunSupport.str(fileRelationId), fileType,
                fileName, ReportRunSupport.str(fileSize), ReportRunSupport.str(expiresAt), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ReportRun run = runMapper.selectById(reportRunId);
        if (run == null || !companyId.equals(run.getCompanyId())) {
            throw new ServiceException("报表运行记录不存在或无权访问");
        }
        if (!ReportRunConstants.RUN_STATUS_SUCCESS.equals(run.getExecutionStatus())) {
            throw new ServiceException("仅执行成功(SUCCESS)的报表运行可绑定结果文件，当前状态："
                    + run.getExecutionStatus());
        }
        Long existing = runFileMapper.selectCount(Wrappers.<ReportRunFile>lambdaQuery()
                .eq(ReportRunFile::getReportRunId, reportRunId)
                .eq(ReportRunFile::getFileRelationId, fileRelationId));
        if (existing != null && existing > 0L) {
            throw new ServiceException("报表运行结果文件关联已存在，请勿重复绑定");
        }
        ReportRunFile file = new ReportRunFile();
        file.setCompanyId(companyId);
        file.setReportRunId(reportRunId);
        file.setFileRelationId(fileRelationId);
        file.setFileType(fileType);
        file.setFileName(fileName);
        file.setFileSize(fileSize);
        file.setExpiresAt(expiresAt);
        return String.valueOf(txService.bind(file, reason, operator, key, fingerprint));
    }

    @Override
    public void invalidate(Long companyId, Long id, ReportRunFileActionRequest request,
                           String rawKey) {
        ReportRunFileActionRequest req = request == null ? new ReportRunFileActionRequest()
                : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ReportRunSupport.requireCompany(
                ReportRunSupport.resolveCompany(companyId, req.getCompanyId()));
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long fileId = ValueFormats.requireId(id, "结果文件ID");
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportRunConstants.DEFAULT_RUN_FILE_INVALIDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_INVALIDATE, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(fileId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportRunFile current = requireAccessible(resolvedCompanyId, fileId);
        if (!ReportRunConstants.FILE_STATUS_ACTIVE.equals(current.getFileStatus())) {
            throw new ServiceException("报表运行结果文件已失效，不能重复停用");
        }
        txService.invalidate(current, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private ReportRunFile requireAccessible(Long companyId, Long fileId) {
        ReportRunFile file = runFileMapper.selectById(fileId);
        if (file == null || companyId == null || !companyId.equals(file.getCompanyId())) {
            throw new ServiceException("报表运行结果文件不存在或无权访问");
        }
        return file;
    }

    private static boolean isExpired(ReportRunFile file, LocalDateTime now) {
        return file.getExpiresAt() != null && !file.getExpiresAt().isAfter(now);
    }

    private static ReportRunFileVO toVO(ReportRunFile file, LocalDateTime now) {
        ReportRunFileVO vo = new ReportRunFileVO();
        vo.setId(ValueFormats.id(file.getId()));
        vo.setCompanyId(ValueFormats.id(file.getCompanyId()));
        vo.setReportRunId(ValueFormats.id(file.getReportRunId()));
        vo.setFileRelationId(ValueFormats.id(file.getFileRelationId()));
        vo.setFileType(file.getFileType());
        vo.setFileName(file.getFileName());
        vo.setFileSize(file.getFileSize());
        vo.setFileStatus(file.getFileStatus());
        vo.setExpiresAt(ReportRunSupport.dateTime(file.getExpiresAt()));
        vo.setExpired(isExpired(file, now));
        vo.setCreatedAt(ReportRunSupport.dateTime(file.getCreatedAt()));
        return vo;
    }
}
