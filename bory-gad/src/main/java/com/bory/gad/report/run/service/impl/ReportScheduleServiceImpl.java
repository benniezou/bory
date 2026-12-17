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
import com.bory.gad.report.catalog.constants.ReportCatalogConstants;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.mapper.ReportDefinitionMapper;
import com.bory.gad.report.run.constants.ReportRunConstants;
import com.bory.gad.report.run.domain.ReportSchedule;
import com.bory.gad.report.run.dto.ReportScheduleQuery;
import com.bory.gad.report.run.dto.ReportScheduleStatusRequest;
import com.bory.gad.report.run.dto.ReportScheduleUpsertRequest;
import com.bory.gad.report.run.mapper.ReportScheduleMapper;
import com.bory.gad.report.run.service.IReportScheduleService;
import com.bory.gad.report.run.vo.ReportScheduleVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 报表定时运行计划编排（gad_report_schedule）：
 * schedule_code 同公司唯一且创建后不可修改；报表定义须存在且同公司范围，已归档不可引用；
 * schedule_type 取 DAILY/WEEKLY/MONTHLY/QUARTERLY/YEARLY/CRON，CRON 必须给出 5~7 段合法 Cron 表达式；
 * timezone_code 缺省 Asia/Shanghai，非空必须为合法 IANA 时区；
 * 状态机 ACTIVE↔PAUSED、ACTIVE/PAUSED→INACTIVE、INACTIVE→ACTIVE；仅 ACTIVE/PAUSED 可编辑。
 */
@Service
public class ReportScheduleServiceImpl implements IReportScheduleService {

    private static final String BIZ = ReportRunConstants.BIZ_SCHEDULE;

    private final ReportScheduleTxService txService;

    private final ReportScheduleMapper scheduleMapper;

    private final ReportDefinitionMapper definitionMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportScheduleServiceImpl(ReportScheduleTxService txService,
                                     ReportScheduleMapper scheduleMapper,
                                     ReportDefinitionMapper definitionMapper,
                                     IdempotencyGuard idempotencyGuard,
                                     CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.scheduleMapper = scheduleMapper;
        this.definitionMapper = definitionMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportScheduleVO> page(ReportScheduleQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportRunSupport.requireCompany(query.getCompanyId());
        ReportRunSupport.checkOptionalId(query.getReportId(), "报表ID");
        String scheduleType = ReportRunSupport.normalizeOptionalOrNull(query.getScheduleType(),
                ReportRunConstants.SCHEDULE_TYPES, "计划类型");
        String scheduleStatus = ReportRunSupport.normalizeOptionalOrNull(query.getScheduleStatus(),
                ReportRunConstants.SCHEDULE_STATUSES, "计划状态");
        long pageNum = ReportRunSupport.pageNum(query.getPageNum());
        long pageSize = ReportRunSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ReportSchedule>lambdaQuery()
                .eq(ReportSchedule::getCompanyId, companyId)
                .eq(query.getReportId() != null, ReportSchedule::getReportId, query.getReportId())
                .eq(scheduleType != null, ReportSchedule::getScheduleType, scheduleType)
                .eq(scheduleStatus != null, ReportSchedule::getScheduleStatus, scheduleStatus)
                .orderByDesc(ReportSchedule::getUpdatedAt)
                .orderByDesc(ReportSchedule::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ReportSchedule::getScheduleCode, keyword)
                    .or().like(ReportSchedule::getScheduleName, keyword));
        }
        Page<ReportSchedule> page = new Page<>(pageNum, pageSize);
        IPage<ReportSchedule> source = scheduleMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportScheduleVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportSchedule> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(ReportScheduleServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportScheduleVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportRunSupport.requireCompany(companyId);
        Long scheduleId = ValueFormats.requireId(id, "定时计划ID");
        return toVO(requireAccessible(resolvedCompanyId, scheduleId));
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(ReportScheduleUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ReportRunSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        validateReport(companyId, fields.reportId);
        String reason = ReportRunSupport.reasonOrDefault(request.getReason(),
                ReportRunConstants.DEFAULT_SCHEDULE_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_CREATE, ReportRunSupport.str(companyId),
                fields.scheduleCode, fields.scheduleName, ReportRunSupport.str(fields.reportId),
                fields.scheduleType, ReportRunSupport.str(fields.scheduleExpression),
                fields.timezoneCode, ReportRunSupport.str(fields.parameterConfig),
                ReportRunSupport.str(fields.exportFormat), ReportRunSupport.str(fields.nextRunAt),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        requireCodeUnique(companyId, fields.scheduleCode, null);
        ReportSchedule schedule = new ReportSchedule();
        schedule.setCompanyId(companyId);
        schedule.setScheduleCode(fields.scheduleCode);
        applyFields(schedule, fields);
        return String.valueOf(txService.create(schedule, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ReportScheduleUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long scheduleId = ValueFormats.requireId(id, "定时计划ID");
        Long companyId = ReportRunSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        validateReport(companyId, fields.reportId);
        String reason = ReportRunSupport.reasonOrDefault(request.getReason(),
                ReportRunConstants.DEFAULT_SCHEDULE_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_UPDATE, ReportRunSupport.str(companyId),
                ReportRunSupport.str(scheduleId), fields.scheduleCode, fields.scheduleName,
                ReportRunSupport.str(fields.reportId), fields.scheduleType,
                ReportRunSupport.str(fields.scheduleExpression), fields.timezoneCode,
                ReportRunSupport.str(fields.parameterConfig),
                ReportRunSupport.str(fields.exportFormat), ReportRunSupport.str(fields.nextRunAt),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportSchedule current = requireAccessible(companyId, scheduleId);
        if (!fields.scheduleCode.equals(current.getScheduleCode())) {
            throw new ServiceException("计划编码不允许修改");
        }
        if (!ReportRunConstants.SCHEDULE_STATUS_ACTIVE.equals(current.getScheduleStatus())
                && !ReportRunConstants.SCHEDULE_STATUS_PAUSED.equals(current.getScheduleStatus())) {
            throw new ServiceException("已停用(INACTIVE)的计划不允许编辑，请先启用");
        }
        requireCodeUnique(companyId, fields.scheduleCode, scheduleId);
        ReportSchedule patch = new ReportSchedule();
        applyFields(patch, fields);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ReportScheduleStatusRequest request,
                             String rawKey) {
        ReportScheduleStatusRequest req = request == null ? new ReportScheduleStatusRequest()
                : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ReportRunSupport.requireCompany(
                ReportRunSupport.resolveCompany(companyId, req.getCompanyId()));
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long scheduleId = ValueFormats.requireId(id, "定时计划ID");
        String target = ReportRunSupport.normalizeRequired(req.getStatus(),
                ReportRunConstants.SCHEDULE_STATUSES, "目标状态");
        String reason = ReportRunSupport.reasonOrDefault(req.getReason(),
                ReportRunConstants.DEFAULT_SCHEDULE_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportRunConstants.ACTION_STATUS, ReportRunSupport.str(resolvedCompanyId),
                ReportRunSupport.str(scheduleId), target, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ReportSchedule current = requireAccessible(resolvedCompanyId, scheduleId);
        if (target.equals(current.getScheduleStatus())) {
            throw new ServiceException("计划当前已处于 " + target + " 状态，无需重复操作");
        }
        if (!ReportRunConstants.canScheduleTransit(current.getScheduleStatus(), target)) {
            throw new ServiceException("计划状态不允许从 " + current.getScheduleStatus()
                    + " 变更为 " + target);
        }
        txService.changeStatus(current, target, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private ReportSchedule requireAccessible(Long companyId, Long scheduleId) {
        ReportSchedule schedule = scheduleMapper.selectById(scheduleId);
        if (schedule == null || companyId == null || !companyId.equals(schedule.getCompanyId())) {
            throw new ServiceException("报表定时运行计划不存在或无权访问");
        }
        return schedule;
    }

    private void validateReport(Long companyId, Long reportId) {
        ReportDefinition definition = definitionMapper.selectById(reportId);
        if (definition == null) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        if (definition.getCompanyId() != null && !definition.getCompanyId().equals(companyId)) {
            throw new ServiceException("报表定义不存在或无权访问");
        }
        if (ReportCatalogConstants.STATUS_ARCHIVED.equals(definition.getReportStatus())) {
            throw new ServiceException("已归档(ARCHIVED)的报表不允许配置定时计划");
        }
    }

    private void requireCodeUnique(Long companyId, String scheduleCode, Long excludeId) {
        var wrapper = Wrappers.<ReportSchedule>lambdaQuery()
                .eq(ReportSchedule::getCompanyId, companyId)
                .eq(ReportSchedule::getScheduleCode, scheduleCode)
                .ne(excludeId != null, ReportSchedule::getId, excludeId);
        Long count = scheduleMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("计划编码已存在");
        }
    }

    private static Fields normalizeFields(ReportScheduleUpsertRequest request) {
        Fields fields = new Fields();
        fields.scheduleCode = ValueFormats.requireText(request.getScheduleCode(), "计划编码",
                ReportRunConstants.CODE_MAX_LEN);
        fields.scheduleName = ValueFormats.requireText(request.getScheduleName(), "计划名称",
                ReportRunConstants.NAME_MAX_LEN);
        fields.reportId = ValueFormats.requireId(request.getReportId(), "报表ID");
        fields.scheduleType = ReportRunSupport.normalizeRequired(request.getScheduleType(),
                ReportRunConstants.SCHEDULE_TYPES, "计划类型");
        boolean cron = ReportRunConstants.SCHEDULE_TYPE_CRON.equals(fields.scheduleType);
        fields.scheduleExpression = ReportRunSupport.normalizeExpression(
                request.getScheduleExpression(), cron);
        fields.timezoneCode = ReportRunSupport.normalizeTimezone(request.getTimezoneCode());
        fields.parameterConfig = ReportRunSupport.normalizeJsonOrNull(request.getParameterConfig(),
                ReportRunConstants.JSON_MAX_LEN, "运行参数");
        fields.exportFormat = ReportRunSupport.normalizeOptionalOrNull(request.getExportFormat(),
                ReportRunConstants.EXPORT_FORMATS, "导出格式");
        fields.nextRunAt = request.getNextRunAt();
        return fields;
    }

    private static void applyFields(ReportSchedule schedule, Fields fields) {
        schedule.setScheduleName(fields.scheduleName);
        schedule.setReportId(fields.reportId);
        schedule.setScheduleType(fields.scheduleType);
        schedule.setScheduleExpression(fields.scheduleExpression);
        schedule.setTimezoneCode(fields.timezoneCode);
        schedule.setParameterConfig(fields.parameterConfig);
        schedule.setExportFormat(fields.exportFormat);
        schedule.setNextRunAt(fields.nextRunAt);
    }

    private static ReportScheduleVO toVO(ReportSchedule schedule) {
        ReportScheduleVO vo = new ReportScheduleVO();
        vo.setId(ValueFormats.id(schedule.getId()));
        vo.setCompanyId(ValueFormats.id(schedule.getCompanyId()));
        vo.setScheduleCode(schedule.getScheduleCode());
        vo.setScheduleName(schedule.getScheduleName());
        vo.setReportId(ValueFormats.id(schedule.getReportId()));
        vo.setScheduleType(schedule.getScheduleType());
        vo.setScheduleExpression(schedule.getScheduleExpression());
        vo.setTimezoneCode(schedule.getTimezoneCode());
        vo.setParameterConfig(schedule.getParameterConfig());
        vo.setExportFormat(schedule.getExportFormat());
        vo.setScheduleStatus(schedule.getScheduleStatus());
        vo.setNextRunAt(ReportRunSupport.dateTime(schedule.getNextRunAt()));
        vo.setLastRunAt(ReportRunSupport.dateTime(schedule.getLastRunAt()));
        vo.setCreatedBy(ValueFormats.id(schedule.getCreatedBy()));
        vo.setCreatedAt(ReportRunSupport.dateTime(schedule.getCreatedAt()));
        vo.setUpdatedAt(ReportRunSupport.dateTime(schedule.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String scheduleCode;
        private String scheduleName;
        private Long reportId;
        private String scheduleType;
        private String scheduleExpression;
        private String timezoneCode;
        private String parameterConfig;
        private String exportFormat;
        private LocalDateTime nextRunAt;
    }
}
