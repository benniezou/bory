package com.bory.gad.resource.exchange.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.resource.exchange.constants.ExchangeConstants;
import com.bory.gad.resource.exchange.domain.ResourceExportTask;
import com.bory.gad.resource.exchange.dto.ResourceExportCompleteRequest;
import com.bory.gad.resource.exchange.dto.ResourceExportFailRequest;
import com.bory.gad.resource.exchange.dto.ResourceExportTaskCreateRequest;
import com.bory.gad.resource.exchange.dto.ResourceExportTaskQuery;
import com.bory.gad.resource.exchange.mapper.ResourceExportTaskMapper;
import com.bory.gad.resource.exchange.service.IResourceExportTaskService;
import com.bory.gad.resource.exchange.vo.ResourceExportTaskVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 办公资源导出任务服务：申请（快照/字段/授权/脱敏配置校验）、完成、失败与过期状态流转。
 */
@Service
public class ResourceExportTaskServiceImpl implements IResourceExportTaskService {

    private static final String BIZ = ExchangeConstants.BIZ_EXPORT;

    private final ResourceExportTaskTxService txService;

    private final ResourceExportTaskMapper exportTaskMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ResourceExportTaskServiceImpl(ResourceExportTaskTxService txService,
                                        ResourceExportTaskMapper exportTaskMapper,
                                        BusinessNumberGenerator numberGenerator,
                                        IdempotencyGuard idempotencyGuard,
                                        CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.exportTaskMapper = exportTaskMapper;
        this.numberGenerator = numberGenerator;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ResourceExportTaskVO> page(ResourceExportTaskQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExchangeSupport.requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<ResourceExportTask> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<ResourceExportTask>lambdaQuery()
                .eq(ResourceExportTask::getCompanyId, companyId)
                .eq(StringUtils.hasText(query.getExportType()), ResourceExportTask::getExportType,
                        ExchangeSupport.upperOrNull(query.getExportType()))
                .eq(StringUtils.hasText(query.getStatus()), ResourceExportTask::getStatus,
                        ExchangeSupport.upperOrNull(query.getStatus()))
                .orderByDesc(ResourceExportTask::getRequestedAt)
                .orderByDesc(ResourceExportTask::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(ResourceExportTask::getExportNo, query.getKeyword().trim());
        }
        IPage<ResourceExportTask> source = exportTaskMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ResourceExportTaskVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ResourceExportTaskVO detail(Long companyId, Long id) {
        ResourceExportTask task = requireAccessible(companyId, id, false);
        return toVO(task);
    }

    // ------------------------------------------------------------ 创建

    @Override
    public String create(ResourceExportTaskCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExchangeSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String exportType = ExchangeSupport.normalizeRequired(request.getExportType(),
                ExchangeConstants.EXPORT_TYPES, "导出类型");
        String querySnapshot = ExchangeSupport.requireJson(request.getQuerySnapshot(), "查询条件快照");
        String fieldConfig = ExchangeSupport.requireJson(request.getFieldConfig(), "导出字段配置");
        String permissionSnapshot = ExchangeSupport.requireJson(request.getPermissionSnapshot(), "授权范围快照");
        String maskConfig = ExchangeSupport.normalizeJsonOrNull(request.getMaskConfig(), "脱敏配置");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExchangeConstants.ACTION_CREATE,
                ExchangeSupport.str(companyId), exportType, querySnapshot, fieldConfig,
                permissionSnapshot, maskConfig));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        String exportNo = numberGenerator.next(ExchangeConstants.NUMBER_EXPORT, null);
        if (!StringUtils.hasText(exportNo)) {
            throw new ServiceException("导出任务编号生成失败");
        }
        ResourceExportTask task = new ResourceExportTask();
        task.setCompanyId(companyId);
        task.setExportNo(exportNo);
        task.setExportType(exportType);
        task.setQuerySnapshot(querySnapshot);
        task.setFieldConfig(fieldConfig);
        task.setPermissionSnapshot(permissionSnapshot);
        task.setMaskConfig(maskConfig);
        task.setStatus(ExchangeConstants.EXPORT_STATUS_PENDING);
        task.setOperatorId(operator.getOperatorId());
        task.setRequestedAt(LocalDateTime.now());
        return String.valueOf(txService.create(task, operator, key, fingerprint));
    }

    // ------------------------------------------------------------ 完成 / 失败 / 过期

    @Override
    public void complete(Long companyId, Long id, ResourceExportCompleteRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExchangeSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long taskId = ValueFormats.requireId(id, "导出任务ID");
        Integer totalRows = request.getTotalRows();
        if (totalRows == null) {
            throw new ServiceException("导出记录数不能为空");
        }
        if (totalRows < 0) {
            throw new ServiceException("导出记录数不能小于 0");
        }
        Long fileRelationId = ValueFormats.requireId(request.getFileRelationId(), "导出文件附件关系ID");
        LocalDateTime expireAt = request.getExpireAt();
        if (expireAt == null) {
            throw new ServiceException("下载有效期不能为空");
        }
        if (!expireAt.isAfter(LocalDateTime.now())) {
            throw new ServiceException("下载有效期必须晚于当前时间");
        }
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExchangeConstants.ACTION_COMPLETE,
                ExchangeSupport.str(resolvedCompanyId), ExchangeSupport.str(taskId),
                ExchangeSupport.str(totalRows), ExchangeSupport.str(fileRelationId),
                ExchangeSupport.str(expireAt)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceExportTask current = requireAccessible(resolvedCompanyId, taskId, true);
        if (!ExchangeConstants.EXPORT_COMPLETABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("仅待处理或处理中的导出任务允许完成，当前状态：" + current.getStatus());
        }
        txService.complete(current, totalRows, fileRelationId, expireAt, operator, key, fingerprint);
    }

    @Override
    public void fail(Long companyId, Long id, ResourceExportFailRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExchangeSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long taskId = ValueFormats.requireId(id, "导出任务ID");
        String errorMessage = ValueFormats.requireText(request.getErrorMessage(), "失败原因",
                ExchangeConstants.ERROR_MESSAGE_MAX_LEN);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExchangeConstants.ACTION_FAIL,
                ExchangeSupport.str(resolvedCompanyId), ExchangeSupport.str(taskId), errorMessage));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceExportTask current = requireAccessible(resolvedCompanyId, taskId, true);
        if (!ExchangeConstants.EXPORT_FAILABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("仅待处理或处理中的导出任务允许标记失败，当前状态：" + current.getStatus());
        }
        txService.fail(current, errorMessage, operator, key, fingerprint);
    }

    @Override
    public void expire(Long companyId, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExchangeSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long taskId = ValueFormats.requireId(id, "导出任务ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, ExchangeConstants.ACTION_EXPIRE,
                ExchangeSupport.str(resolvedCompanyId), ExchangeSupport.str(taskId)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ResourceExportTask current = requireAccessible(resolvedCompanyId, taskId, true);
        if (!ExchangeConstants.EXPORT_EXPIRABLE_STATUSES.contains(current.getStatus())) {
            throw new ServiceException("当前状态不允许过期导出任务：" + current.getStatus());
        }
        txService.expire(current, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 校验与装配

    private ResourceExportTask requireAccessible(Long companyId, Long id, boolean write) {
        Long resolvedCompanyId = ExchangeSupport.requireCompany(companyId);
        Long taskId = ValueFormats.requireId(id, "导出任务ID");
        ResourceExportTask task = exportTaskMapper.selectById(taskId);
        if (task == null || !resolvedCompanyId.equals(task.getCompanyId())) {
            throw new ServiceException("导出任务不存在或无权访问");
        }
        if (write) {
            companyScopeResolver.assertWritable(OperatorContext.current().getOperatorId(), resolvedCompanyId);
        }
        return task;
    }

    private ResourceExportTaskVO toVO(ResourceExportTask task) {
        ResourceExportTaskVO vo = new ResourceExportTaskVO();
        vo.setId(ValueFormats.id(task.getId()));
        vo.setCompanyId(ValueFormats.id(task.getCompanyId()));
        vo.setExportNo(task.getExportNo());
        vo.setExportType(task.getExportType());
        vo.setQuerySnapshot(task.getQuerySnapshot());
        vo.setFieldConfig(task.getFieldConfig());
        vo.setPermissionSnapshot(task.getPermissionSnapshot());
        vo.setMaskConfig(task.getMaskConfig());
        vo.setStatus(task.getStatus());
        vo.setOperatorId(ValueFormats.id(task.getOperatorId()));
        vo.setRequestedAt(ValueFormats.dateTime(task.getRequestedAt()));
        vo.setCompletedAt(ValueFormats.dateTime(task.getCompletedAt()));
        vo.setFileRelationId(ValueFormats.id(task.getFileRelationId()));
        vo.setExpireAt(ValueFormats.dateTime(task.getExpireAt()));
        vo.setTotalRows(task.getTotalRows());
        vo.setErrorMessage(task.getErrorMessage());
        vo.setCreatedAt(ValueFormats.dateTime(task.getCreatedAt()));
        return vo;
    }
}
