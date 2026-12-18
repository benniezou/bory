package com.bory.gad.canteen.meal.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealImportBatch;
import com.bory.gad.canteen.meal.domain.CanteenMealImportLine;
import com.bory.gad.canteen.meal.dto.CanteenMealImportBatchCreateRequest;
import com.bory.gad.canteen.meal.dto.CanteenMealImportBatchQuery;
import com.bory.gad.canteen.meal.mapper.CanteenMealImportBatchMapper;
import com.bory.gad.canteen.meal.mapper.CanteenMealImportLineMapper;
import com.bory.gad.canteen.meal.service.ICanteenMealImportBatchService;
import com.bory.gad.canteen.meal.vo.CanteenMealImportBatchVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 就餐导入批次编排：批次号由规则 GAD_CANTEEN_MEAL_IMPORT 生成；新建固定 UPLOADED；
 * 状态矩阵 UPLOADED→PRECHECKED→CONFIRMED→PROCESSING→COMPLETED/FAILED，UPLOADED/PRECHECKED→CANCELLED；
 * 确认人不得为上传人；预检逐行校验产出 VALID/INVALID 与错误信息并回写计数；执行时按外部流水幂等生成就餐记录。
 */
@Service
public class CanteenMealImportBatchServiceImpl implements ICanteenMealImportBatchService {

    private static final Logger log = LoggerFactory.getLogger(CanteenMealImportBatchServiceImpl.class);

    private static final String BIZ = CanteenMealConstants.BIZ_MEAL_IMPORT_BATCH;

    private final CanteenMealImportBatchTxService txService;

    private final CanteenMealImportBatchMapper batchMapper;

    private final CanteenMealImportLineMapper lineMapper;

    private final CanteenMapper canteenMapper;

    private final CanteenMealPeriodMapper mealPeriodMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenMealImportBatchServiceImpl(CanteenMealImportBatchTxService txService,
                                             CanteenMealImportBatchMapper batchMapper,
                                             CanteenMealImportLineMapper lineMapper,
                                             CanteenMapper canteenMapper,
                                             CanteenMealPeriodMapper mealPeriodMapper,
                                             IdempotencyGuard idempotencyGuard,
                                             CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.batchMapper = batchMapper;
        this.lineMapper = lineMapper;
        this.canteenMapper = canteenMapper;
        this.mealPeriodMapper = mealPeriodMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenMealImportBatchVO> page(CanteenMealImportBatchQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenMealSupport.requireCompany(query.getCompanyId());
        long pageNum = CanteenMealSupport.pageNum(query.getPageNum());
        long pageSize = CanteenMealSupport.pageSize(query.getPageSize());
        String batchStatus = CanteenMealSupport.normalizeOptionalOrNull(query.getBatchStatus(),
                CanteenMealConstants.IMPORT_BATCH_STATUSES, "导入批次状态");
        String sourceSystem = CanteenMealSupport.trimToNull(query.getSourceSystem());
        var wrapper = Wrappers.<CanteenMealImportBatch>lambdaQuery()
                .eq(CanteenMealImportBatch::getCompanyId, companyId)
                .eq(query.getCanteenId() != null, CanteenMealImportBatch::getCanteenId,
                        query.getCanteenId())
                .eq(sourceSystem != null, CanteenMealImportBatch::getSourceSystem, sourceSystem)
                .eq(batchStatus != null, CanteenMealImportBatch::getBatchStatus, batchStatus)
                .orderByDesc(CanteenMealImportBatch::getCreatedAt)
                .orderByDesc(CanteenMealImportBatch::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenMealImportBatch::getBatchNo, keyword)
                    .or().like(CanteenMealImportBatch::getSourceSystem, keyword));
        }
        IPage<CanteenMealImportBatch> source = batchMapper.selectPage(new Page<>(pageNum, pageSize),
                wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenMealImportBatchVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenMealImportBatch> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenMealImportBatchVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        Long batchId = ValueFormats.requireId(id, "导入批次ID");
        return toVO(requireAccessible(resolvedCompanyId, batchId));
    }

    @Override
    public String create(CanteenMealImportBatchCreateRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenMealSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long canteenId = ValueFormats.requireId(request.getCanteenId(), "餐厅ID");
        String sourceSystem = ValueFormats.requireText(request.getSourceSystem(), "来源系统",
                CanteenMealConstants.SOURCE_SYSTEM_MAX_LEN);
        CanteenMealSupport.checkOptionalId(request.getFileRelationId(), "文件关联ID");
        Long fileRelationId = request.getFileRelationId();
        String reason = CanteenMealSupport.reasonOrDefault(request.getChangeReason(),
                CanteenMealConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                CanteenMealConstants.ACTION_CREATE, CanteenMealSupport.str(companyId),
                CanteenMealSupport.str(canteenId), sourceSystem,
                CanteenMealSupport.str(fileRelationId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        Canteen canteen = canteenMapper.selectById(canteenId);
        if (canteen == null || !companyId.equals(canteen.getCompanyId())) {
            throw new ServiceException("餐厅不存在或无权访问");
        }
        CanteenMealImportBatch batch = new CanteenMealImportBatch();
        batch.setCompanyId(companyId);
        batch.setCanteenId(canteenId);
        batch.setSourceSystem(sourceSystem);
        batch.setFileRelationId(fileRelationId);
        batch.setTotalCount(0);
        batch.setSuccessCount(0);
        batch.setFailureCount(0);
        batch.setBatchStatus(CanteenMealConstants.IMPORT_BATCH_UPLOADED);
        batch.setUploadedBy(operator.getOperatorId());
        batch.setUploadedAt(LocalDateTime.now());
        return String.valueOf(txService.create(batch, reason, operator, key, fingerprint));
    }

    @Override
    public void precheck(Long companyId, Long id, CanteenActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long batchId = ValueFormats.requireId(id, "导入批次ID");
        String reason = CanteenMealSupport.reasonOrDefault(actionReason(request),
                CanteenMealConstants.DEFAULT_PRECHECK_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                CanteenMealConstants.ACTION_PRECHECK, CanteenMealSupport.str(resolvedCompanyId),
                CanteenMealSupport.str(batchId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenMealImportBatch batch = requireAccessible(resolvedCompanyId, batchId);
        if (!CanteenMealConstants.IMPORT_BATCH_UPLOADED.equals(batch.getBatchStatus())) {
            throw new ServiceException("仅已上传状态的导入批次允许预检");
        }
        List<CanteenMealImportLine> lines = loadLines(batchId);
        if (lines.isEmpty()) {
            throw new ServiceException("导入批次没有可预检的明细");
        }
        List<CanteenMealImportBatchTxService.PrecheckOutcome> outcomes = new ArrayList<>();
        for (CanteenMealImportLine line : lines) {
            outcomes.add(evaluateLine(resolvedCompanyId, batch, line));
        }
        txService.precheck(batch, outcomes, reason, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, CanteenActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long batchId = ValueFormats.requireId(id, "导入批次ID");
        String reason = CanteenMealSupport.reasonOrDefault(actionReason(request),
                CanteenMealConstants.DEFAULT_CONFIRM_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                CanteenMealConstants.ACTION_CONFIRM, CanteenMealSupport.str(resolvedCompanyId),
                CanteenMealSupport.str(batchId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenMealImportBatch batch = requireAccessible(resolvedCompanyId, batchId);
        if (!CanteenMealConstants.IMPORT_BATCH_PRECHECKED.equals(batch.getBatchStatus())) {
            throw new ServiceException("仅预检通过的导入批次允许确认");
        }
        if (batch.getUploadedBy() != null
                && batch.getUploadedBy().equals(operator.getOperatorId())) {
            throw new ServiceException("确认人不得为上传人本人");
        }
        txService.confirm(batch, reason, operator, key, fingerprint);
    }

    @Override
    public void process(Long companyId, Long id, CanteenActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long batchId = ValueFormats.requireId(id, "导入批次ID");
        String reason = CanteenMealSupport.reasonOrDefault(actionReason(request),
                CanteenMealConstants.DEFAULT_PROCESS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                CanteenMealConstants.ACTION_PROCESS, CanteenMealSupport.str(resolvedCompanyId),
                CanteenMealSupport.str(batchId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenMealImportBatch batch = requireAccessible(resolvedCompanyId, batchId);
        if (!CanteenMealConstants.IMPORT_BATCH_CONFIRMED.equals(batch.getBatchStatus())) {
            throw new ServiceException("仅已确认的导入批次允许执行");
        }
        List<CanteenMealImportLine> lines = loadLines(batchId);
        if (lines.isEmpty()) {
            throw new ServiceException("导入批次没有可执行导入的明细");
        }
        txService.process(batch, lines, reason, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, CanteenActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long batchId = ValueFormats.requireId(id, "导入批次ID");
        String reason = CanteenMealSupport.requireReason(actionReason(request), "取消原因");
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                CanteenMealConstants.ACTION_CANCEL, CanteenMealSupport.str(resolvedCompanyId),
                CanteenMealSupport.str(batchId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenMealImportBatch batch = requireAccessible(resolvedCompanyId, batchId);
        if (!CanteenMealConstants.IMPORT_BATCH_UPLOADED.equals(batch.getBatchStatus())
                && !CanteenMealConstants.IMPORT_BATCH_PRECHECKED.equals(batch.getBatchStatus())) {
            throw new ServiceException("仅已上传或预检状态的导入批次允许取消");
        }
        txService.cancel(batch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private static String actionReason(CanteenActionRequest request) {
        if (request == null) {
            return null;
        }
        return CanteenMealSupport.firstNonBlank(request.getReason(), request.getChangeReason());
    }

    private CanteenMealImportBatch requireAccessible(Long companyId, Long batchId) {
        CanteenMealImportBatch batch = batchMapper.selectById(batchId);
        if (batch == null || !companyId.equals(batch.getCompanyId())) {
            throw new ServiceException("导入批次不存在或无权访问");
        }
        return batch;
    }

    private List<CanteenMealImportLine> loadLines(Long batchId) {
        List<CanteenMealImportLine> lines = lineMapper.selectList(
                Wrappers.<CanteenMealImportLine>lambdaQuery()
                        .eq(CanteenMealImportLine::getBatchId, batchId)
                        .orderByAsc(CanteenMealImportLine::getLineNo)
                        .orderByAsc(CanteenMealImportLine::getId));
        return lines == null ? List.of() : lines;
    }

    private CanteenMealImportBatchTxService.PrecheckOutcome evaluateLine(Long companyId,
                                                                         CanteenMealImportBatch batch,
                                                                         CanteenMealImportLine line) {
        try {
            if (!CanteenMealConstants.IMPORT_LINE_PENDING.equals(line.getLineStatus())) {
                throw new ServiceException("导入明细状态不允许预检");
            }
            JsonNode source = CanteenMealSupport.parseJson(line.getSourceSnapshot(), "来源快照");
            if (!source.isObject()) {
                throw new ServiceException("来源快照必须是合法的 JSON 对象");
            }
            CanteenMealSupport.ImportedMeal meal = CanteenMealSupport.parseImportedMeal(source,
                    line.getSourceRecordNo());
            CanteenMealPeriod period = mealPeriodMapper.selectById(meal.mealPeriodId);
            if (period == null || !companyId.equals(period.getCompanyId())) {
                throw new ServiceException("餐次不存在或无权访问");
            }
            if (!batch.getCanteenId().equals(period.getCanteenId())) {
                throw new ServiceException("餐次不属于导入批次餐厅");
            }
            String normalizedJson = CanteenMealSupport.toJson(CanteenMealSupport.importedMealMap(meal));
            return CanteenMealImportBatchTxService.PrecheckOutcome.valid(line.getId(), normalizedJson);
        } catch (ServiceException ex) {
            log.warn("就餐导入明细预检失败: companyId={}, batchId={}, lineId={}",
                    companyId, batch.getId(), line.getId(), ex);
            return CanteenMealImportBatchTxService.PrecheckOutcome.invalid(line.getId(),
                    ex.getMessage() == null ? "预检失败" : ex.getMessage());
        }
    }

    private CanteenMealImportBatchVO toVO(CanteenMealImportBatch batch) {
        CanteenMealImportBatchVO vo = new CanteenMealImportBatchVO();
        vo.setId(ValueFormats.id(batch.getId()));
        vo.setCompanyId(ValueFormats.id(batch.getCompanyId()));
        vo.setBatchNo(batch.getBatchNo());
        vo.setCanteenId(ValueFormats.id(batch.getCanteenId()));
        vo.setSourceSystem(batch.getSourceSystem());
        vo.setFileRelationId(ValueFormats.id(batch.getFileRelationId()));
        vo.setTotalCount(batch.getTotalCount() == null ? null : String.valueOf(batch.getTotalCount()));
        vo.setSuccessCount(batch.getSuccessCount() == null ? null
                : String.valueOf(batch.getSuccessCount()));
        vo.setFailureCount(batch.getFailureCount() == null ? null
                : String.valueOf(batch.getFailureCount()));
        vo.setBatchStatus(batch.getBatchStatus());
        vo.setUploadedBy(ValueFormats.id(batch.getUploadedBy()));
        vo.setUploadedAt(ValueFormats.dateTime(batch.getUploadedAt()));
        vo.setConfirmedBy(ValueFormats.id(batch.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(batch.getConfirmedAt()));
        vo.setCompletedAt(ValueFormats.dateTime(batch.getCompletedAt()));
        vo.setCreatedAt(ValueFormats.dateTime(batch.getCreatedAt()));
        return vo;
    }
}
