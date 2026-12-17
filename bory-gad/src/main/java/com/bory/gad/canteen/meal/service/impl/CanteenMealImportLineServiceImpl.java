package com.bory.gad.canteen.meal.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealImportBatch;
import com.bory.gad.canteen.meal.domain.CanteenMealImportLine;
import com.bory.gad.canteen.meal.dto.CanteenMealImportLineQuery;
import com.bory.gad.canteen.meal.dto.CanteenMealImportLineUpsertRequest;
import com.bory.gad.canteen.meal.mapper.CanteenMealImportBatchMapper;
import com.bory.gad.canteen.meal.mapper.CanteenMealImportLineMapper;
import com.bory.gad.canteen.meal.service.ICanteenMealImportLineService;
import com.bory.gad.canteen.meal.vo.CanteenMealImportLineVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 就餐导入明细编排：仅 UPLOADED 批次可维护，仅 PENDING 明细可修改；
 * (batch_id, line_no) 批次内唯一，idempotency_key 全局唯一（同批次重复提交幂等返回已有明细）。
 */
@Service
public class CanteenMealImportLineServiceImpl implements ICanteenMealImportLineService {

    private static final String BIZ = CanteenMealConstants.BIZ_MEAL_IMPORT_LINE;

    private final CanteenMealImportLineTxService txService;

    private final CanteenMealImportLineMapper lineMapper;

    private final CanteenMealImportBatchMapper batchMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public CanteenMealImportLineServiceImpl(CanteenMealImportLineTxService txService,
                                            CanteenMealImportLineMapper lineMapper,
                                            CanteenMealImportBatchMapper batchMapper,
                                            IdempotencyGuard idempotencyGuard,
                                            CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.lineMapper = lineMapper;
        this.batchMapper = batchMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<CanteenMealImportLineVO> page(CanteenMealImportLineQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = CanteenMealSupport.requireCompany(query.getCompanyId());
        Long batchId = ValueFormats.requireId(query.getBatchId(), "导入批次ID");
        requireAccessibleBatch(companyId, batchId);
        long pageNum = CanteenMealSupport.pageNum(query.getPageNum());
        long pageSize = CanteenMealSupport.pageSize(query.getPageSize());
        String lineStatus = CanteenMealSupport.normalizeOptionalOrNull(query.getLineStatus(),
                CanteenMealConstants.IMPORT_LINE_STATUSES, "导入明细状态");
        var wrapper = Wrappers.<CanteenMealImportLine>lambdaQuery()
                .eq(CanteenMealImportLine::getBatchId, batchId)
                .eq(lineStatus != null, CanteenMealImportLine::getLineStatus, lineStatus)
                .orderByAsc(CanteenMealImportLine::getLineNo)
                .orderByAsc(CanteenMealImportLine::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(CanteenMealImportLine::getSourceRecordNo, keyword)
                    .or().like(CanteenMealImportLine::getIdempotencyKey, keyword));
        }
        IPage<CanteenMealImportLine> source = lineMapper.selectPage(new Page<>(pageNum, pageSize),
                wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<CanteenMealImportLineVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<CanteenMealImportLine> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public CanteenMealImportLineVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = CanteenMealSupport.requireCompany(companyId);
        Long lineId = ValueFormats.requireId(id, "导入明细ID");
        CanteenMealImportLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("导入明细不存在或无权访问");
        }
        CanteenMealImportBatch batch = batchMapper.selectById(line.getBatchId());
        if (batch == null || !resolvedCompanyId.equals(batch.getCompanyId())) {
            throw new ServiceException("导入明细不存在或无权访问");
        }
        return toVO(line);
    }

    @Override
    public String add(CanteenMealImportLineUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenMealSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long batchId = ValueFormats.requireId(request.getBatchId(), "导入批次ID");
        Fields fields = normalizeFields(request);
        String reason = CanteenMealSupport.reasonOrDefault(request.getChangeReason(),
                CanteenMealConstants.DEFAULT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                CanteenMealConstants.ACTION_CREATE, CanteenMealSupport.str(companyId),
                CanteenMealSupport.str(batchId), CanteenMealSupport.str(fields.lineNo),
                CanteenMealSupport.str(fields.sourceRecordNo), fields.sourceSnapshot,
                fields.idempotencyKey, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        CanteenMealImportBatch batch = requireAccessibleBatch(companyId, batchId);
        if (!CanteenMealConstants.IMPORT_BATCH_UPLOADED.equals(batch.getBatchStatus())) {
            throw new ServiceException("仅已上传状态的导入批次允许维护明细");
        }
        List<CanteenMealImportLine> sameKey = lineMapper.selectList(
                Wrappers.<CanteenMealImportLine>lambdaQuery()
                        .eq(CanteenMealImportLine::getIdempotencyKey, fields.idempotencyKey));
        if (sameKey != null && !sameKey.isEmpty()) {
            CanteenMealImportLine existing = sameKey.get(0);
            if (batchId.equals(existing.getBatchId())) {
                return String.valueOf(existing.getId());
            }
            throw new ServiceException("幂等键已被其他导入明细占用");
        }
        long duplicates = lineMapper.selectCount(Wrappers.<CanteenMealImportLine>lambdaQuery()
                .eq(CanteenMealImportLine::getBatchId, batchId)
                .eq(CanteenMealImportLine::getLineNo, fields.lineNo));
        if (duplicates > 0) {
            throw new ServiceException("明细行号已存在");
        }
        CanteenMealImportLine line = new CanteenMealImportLine();
        line.setBatchId(batchId);
        line.setLineNo(fields.lineNo);
        line.setSourceRecordNo(fields.sourceRecordNo);
        line.setSourceSnapshot(fields.sourceSnapshot);
        line.setIdempotencyKey(fields.idempotencyKey);
        line.setLineStatus(CanteenMealConstants.IMPORT_LINE_PENDING);
        return String.valueOf(txService.add(batch, line, reason, operator, key, fingerprint));
    }

    @Override
    public void update(CanteenMealImportLineUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = CanteenMealSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long lineId = ValueFormats.requireId(request.getId(), "导入明细ID");
        Long batchId = ValueFormats.requireId(request.getBatchId(), "导入批次ID");
        Fields fields = normalizeFields(request);
        String reason = CanteenMealSupport.reasonOrDefault(request.getChangeReason(),
                CanteenMealConstants.DEFAULT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                CanteenMealConstants.ACTION_UPDATE, CanteenMealSupport.str(companyId),
                CanteenMealSupport.str(lineId), CanteenMealSupport.str(batchId),
                CanteenMealSupport.str(fields.lineNo), CanteenMealSupport.str(fields.sourceRecordNo),
                fields.sourceSnapshot, fields.idempotencyKey, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        CanteenMealImportLine currentLine = lineMapper.selectById(lineId);
        if (currentLine == null) {
            throw new ServiceException("导入明细不存在或无权访问");
        }
        CanteenMealImportBatch batch = batchMapper.selectById(currentLine.getBatchId());
        if (batch == null || !companyId.equals(batch.getCompanyId())) {
            throw new ServiceException("导入明细不存在或无权访问");
        }
        if (!batchId.equals(currentLine.getBatchId())) {
            throw new ServiceException("导入明细所属批次不允许修改");
        }
        if (!CanteenMealConstants.IMPORT_BATCH_UPLOADED.equals(batch.getBatchStatus())) {
            throw new ServiceException("仅已上传状态的导入批次允许维护明细");
        }
        if (!CanteenMealConstants.IMPORT_LINE_PENDING.equals(currentLine.getLineStatus())) {
            throw new ServiceException("仅待预检的导入明细允许修改");
        }
        long lineNoDuplicates = lineMapper.selectCount(Wrappers.<CanteenMealImportLine>lambdaQuery()
                .eq(CanteenMealImportLine::getBatchId, batchId)
                .eq(CanteenMealImportLine::getLineNo, fields.lineNo)
                .ne(CanteenMealImportLine::getId, lineId));
        if (lineNoDuplicates > 0) {
            throw new ServiceException("明细行号已存在");
        }
        List<CanteenMealImportLine> sameKey = lineMapper.selectList(
                Wrappers.<CanteenMealImportLine>lambdaQuery()
                        .eq(CanteenMealImportLine::getIdempotencyKey, fields.idempotencyKey));
        if (sameKey != null) {
            for (CanteenMealImportLine other : sameKey) {
                if (!other.getId().equals(lineId)) {
                    throw new ServiceException("幂等键已被其他导入明细占用");
                }
            }
        }
        CanteenMealImportLine patch = CanteenMealSupport.copyImportLine(currentLine);
        patch.setLineNo(fields.lineNo);
        patch.setSourceRecordNo(fields.sourceRecordNo);
        patch.setSourceSnapshot(fields.sourceSnapshot);
        patch.setIdempotencyKey(fields.idempotencyKey);
        txService.update(batch, currentLine, patch, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部

    private CanteenMealImportBatch requireAccessibleBatch(Long companyId, Long batchId) {
        CanteenMealImportBatch batch = batchMapper.selectById(batchId);
        if (batch == null || !companyId.equals(batch.getCompanyId())) {
            throw new ServiceException("导入批次不存在或无权访问");
        }
        return batch;
    }

    private static Fields normalizeFields(CanteenMealImportLineUpsertRequest request) {
        Fields fields = new Fields();
        fields.lineNo = CanteenMealSupport.requireLineNo(request.getLineNo(), "明细行号");
        fields.sourceRecordNo = ValueFormats.trimToNull(request.getSourceRecordNo(),
                CanteenMealConstants.SOURCE_RECORD_NO_MAX_LEN, "来源记录号");
        fields.sourceSnapshot = CanteenMealSupport.requireJsonObjectText(request.getSourceSnapshot(),
                "来源快照");
        fields.idempotencyKey = ValueFormats.requireText(request.getIdempotencyKey(), "幂等键",
                CanteenMealConstants.IDEMPOTENCY_KEY_MAX_LEN);
        return fields;
    }

    private CanteenMealImportLineVO toVO(CanteenMealImportLine line) {
        CanteenMealImportLineVO vo = new CanteenMealImportLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setBatchId(ValueFormats.id(line.getBatchId()));
        vo.setLineNo(line.getLineNo() == null ? null : String.valueOf(line.getLineNo()));
        vo.setSourceRecordNo(line.getSourceRecordNo());
        vo.setSourceSnapshot(line.getSourceSnapshot());
        vo.setNormalizedSnapshot(line.getNormalizedSnapshot());
        vo.setTargetMealRecordId(ValueFormats.id(line.getTargetMealRecordId()));
        vo.setLineStatus(line.getLineStatus());
        vo.setErrorMessage(line.getErrorMessage());
        vo.setIdempotencyKey(line.getIdempotencyKey());
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(line.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private Integer lineNo;
        private String sourceRecordNo;
        private String sourceSnapshot;
        private String idempotencyKey;
    }
}
