package com.bory.gad.report.snapshot.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.report.snapshot.constants.ReportSnapshotConstants;
import com.bory.gad.report.snapshot.domain.ReportSnapshotBatch;
import com.bory.gad.report.snapshot.domain.ReportSnapshotData;
import com.bory.gad.report.snapshot.dto.ReportSnapshotDataAppendRequest;
import com.bory.gad.report.snapshot.dto.ReportSnapshotDataItemRequest;
import com.bory.gad.report.snapshot.dto.ReportSnapshotDataQuery;
import com.bory.gad.report.snapshot.mapper.ReportSnapshotBatchMapper;
import com.bory.gad.report.snapshot.mapper.ReportSnapshotDataMapper;
import com.bory.gad.report.snapshot.service.IReportSnapshotDataService;
import com.bory.gad.report.snapshot.vo.ReportSnapshotDataVO;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 统计快照明细编排（gad_report_snapshot_data）：
 * 仅所属批次 GENERATING 时可批量追加；明细公司默认批次公司（集团批次允许多公司行并逐行校验可写范围）；
 * BASE 视图快照须携带与批次一致的本位币、折算金额与大于 0 的财务汇率，ORIGINAL 视图清空本位币字段；
 * 唯一键 (snapshot_batch_id, company_id, dimension_key) 预先查重 + 请求内查重 + DB 兜底；只追加不修改/删除。
 */
@Service
public class ReportSnapshotDataServiceImpl implements IReportSnapshotDataService {

    private static final String BIZ = ReportSnapshotConstants.BIZ_SNAPSHOT_DATA;

    private final ReportSnapshotDataTxService txService;

    private final ReportSnapshotDataMapper dataMapper;

    private final ReportSnapshotBatchMapper batchMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportSnapshotDataServiceImpl(ReportSnapshotDataTxService txService,
                                         ReportSnapshotDataMapper dataMapper,
                                         ReportSnapshotBatchMapper batchMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.dataMapper = dataMapper;
        this.batchMapper = batchMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportSnapshotDataVO> page(ReportSnapshotDataQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportSnapshotSupport.requireCompany(query.getCompanyId());
        ReportSnapshotSupport.checkOptionalId(query.getSnapshotBatchId(), "快照批次ID");
        String dimensionKey = ReportSnapshotSupport.trimToNull(query.getDimensionKey());
        String currencyCode = ReportSnapshotSupport.normalizeCurrencyOrNull(
                query.getCurrencyCode(), "币种");
        long pageNum = ReportSnapshotSupport.pageNum(query.getPageNum());
        long pageSize = ReportSnapshotSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ReportSnapshotData>lambdaQuery()
                .eq(ReportSnapshotData::getCompanyId, companyId)
                .eq(query.getSnapshotBatchId() != null, ReportSnapshotData::getSnapshotBatchId,
                        query.getSnapshotBatchId())
                .eq(currencyCode != null, ReportSnapshotData::getCurrencyCode, currencyCode)
                .like(dimensionKey != null, ReportSnapshotData::getDimensionKey, dimensionKey)
                .orderByDesc(ReportSnapshotData::getCreatedAt)
                .orderByDesc(ReportSnapshotData::getId);
        Page<ReportSnapshotData> page = new Page<>(pageNum, pageSize);
        IPage<ReportSnapshotData> source = dataMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportSnapshotDataVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportSnapshotData> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(ReportSnapshotDataServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportSnapshotDataVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportSnapshotSupport.requireCompany(companyId);
        Long dataId = ValueFormats.requireId(id, "快照明细ID");
        ReportSnapshotData data = dataMapper.selectById(dataId);
        if (data == null || data.getCompanyId() == null
                || !data.getCompanyId().equals(resolvedCompanyId)) {
            throw new ServiceException("快照明细不存在或无权访问");
        }
        return toVO(data);
    }

    // ------------------------------------------------------------ 追加

    @Override
    public List<String> append(ReportSnapshotDataAppendRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long batchId = ValueFormats.requireId(request.getSnapshotBatchId(), "快照批次ID");
        List<ReportSnapshotDataItemRequest> items = request.getItems();
        if (items == null || items.isEmpty()) {
            throw new ServiceException("快照明细项不能为空");
        }
        if (items.size() > ReportSnapshotConstants.MAX_APPEND_ITEMS) {
            throw new ServiceException("单次最多追加 "
                    + ReportSnapshotConstants.MAX_APPEND_ITEMS + " 条快照明细");
        }
        String reason = ReportSnapshotSupport.reasonOrDefault(request.getReason(),
                ReportSnapshotConstants.DEFAULT_SNAPSHOT_DATA_APPEND_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSnapshotConstants.ACTION_APPEND, ReportSnapshotSupport.str(batchId), reason,
                String.valueOf(items.size()), itemsFingerprint(items)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return List.of(String.valueOf(replayed));
        }
        ReportSnapshotBatch batch = batchMapper.selectById(batchId);
        if (batch == null) {
            throw new ServiceException("快照批次不存在或无权访问");
        }
        if (!ReportSnapshotConstants.SNAPSHOT_STATUS_GENERATING.equals(batch.getSnapshotStatus())) {
            throw new ServiceException("仅生成中(GENERATING)的快照批次可追加明细，当前状态："
                    + batch.getSnapshotStatus());
        }
        Long batchCompanyId = batch.getCompanyId();
        if (batchCompanyId != null) {
            companyScopeResolver.assertWritable(operator.getOperatorId(), batchCompanyId);
        }
        boolean baseView = ReportSnapshotConstants.CURRENCY_VIEW_BASE.equals(
                batch.getCurrencyView());
        List<ReportSnapshotData> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ReportSnapshotDataItemRequest item : items) {
            if (item == null) {
                throw new ServiceException("快照明细项不能为空");
            }
            Long itemCompanyId;
            if (batchCompanyId != null) {
                if (item.getCompanyId() != null
                        && !batchCompanyId.equals(item.getCompanyId())) {
                    throw new ServiceException("快照明细公司ID与批次公司不一致");
                }
                itemCompanyId = batchCompanyId;
            } else {
                itemCompanyId = ValueFormats.requireId(item.getCompanyId(), "公司ID");
                companyScopeResolver.assertWritable(operator.getOperatorId(), itemCompanyId);
            }
            String dimensionKey = ValueFormats.requireText(item.getDimensionKey(), "维度键",
                    ReportSnapshotConstants.DIMENSION_KEY_MAX_LEN);
            String dimensionSnapshot = ReportSnapshotSupport.normalizeJsonRequired(
                    item.getDimensionSnapshot(), ReportSnapshotConstants.JSON_MAX_LEN, "维度快照");
            String metricSnapshot = ReportSnapshotSupport.normalizeJsonRequired(
                    item.getMetricSnapshot(), ReportSnapshotConstants.JSON_MAX_LEN, "指标快照");
            String currencyCode = ReportSnapshotSupport.normalizeCurrencyOrNull(
                    item.getCurrencyCode(), "币种");
            BigDecimal originalAmount = item.getOriginalAmount();
            String baseCurrencyCode = null;
            BigDecimal baseAmount = null;
            BigDecimal exchangeRate = null;
            if (baseView) {
                baseCurrencyCode = ReportSnapshotSupport.requireCurrencyCode(
                        item.getBaseCurrencyCode(), "本位币");
                if (!Objects.equals(batch.getBaseCurrencyCode(), baseCurrencyCode)) {
                    throw new ServiceException("本位币必须与快照批次本位币一致："
                            + batch.getBaseCurrencyCode());
                }
                baseAmount = item.getBaseAmount();
                if (baseAmount == null) {
                    throw new ServiceException("折算金额不能为空");
                }
                exchangeRate = ReportSnapshotSupport.optionalExchangeRate(item.getExchangeRate(),
                        "汇率");
                if (exchangeRate == null) {
                    throw new ServiceException("汇率不能为空");
                }
            }
            String duplicateKey = itemCompanyId + "|" + dimensionKey;
            if (!seen.add(duplicateKey)) {
                throw new ServiceException("请求中存在重复的快照明细：" + dimensionKey);
            }
            ReportSnapshotData row = new ReportSnapshotData();
            row.setCompanyId(itemCompanyId);
            row.setDimensionKey(dimensionKey);
            row.setDimensionSnapshot(dimensionSnapshot);
            row.setMetricSnapshot(metricSnapshot);
            row.setCurrencyCode(currencyCode);
            row.setOriginalAmount(originalAmount);
            row.setBaseCurrencyCode(baseCurrencyCode);
            row.setBaseAmount(baseAmount);
            row.setExchangeRate(exchangeRate);
            rows.add(row);
        }
        List<Long> ids = txService.append(batchId, rows, reason, operator, key, fingerprint);
        return ids.stream().map(String::valueOf).collect(Collectors.toList());
    }

    // ------------------------------------------------------------ 内部

    private static String itemsFingerprint(List<ReportSnapshotDataItemRequest> items) {
        StringBuilder builder = new StringBuilder();
        for (ReportSnapshotDataItemRequest item : items) {
            if (item == null) {
                builder.append("null|");
                continue;
            }
            builder.append(ReportSnapshotSupport.str(item.getCompanyId())).append('|')
                    .append(ReportSnapshotSupport.str(item.getDimensionKey())).append('|')
                    .append(ReportSnapshotSupport.str(item.getDimensionSnapshot())).append('|')
                    .append(ReportSnapshotSupport.str(item.getMetricSnapshot())).append('|')
                    .append(ReportSnapshotSupport.str(item.getCurrencyCode())).append('|')
                    .append(ReportSnapshotSupport.str(item.getOriginalAmount())).append('|')
                    .append(ReportSnapshotSupport.str(item.getBaseCurrencyCode())).append('|')
                    .append(ReportSnapshotSupport.str(item.getBaseAmount())).append('|')
                    .append(ReportSnapshotSupport.str(item.getExchangeRate())).append(';');
        }
        return builder.toString();
    }

    private static ReportSnapshotDataVO toVO(ReportSnapshotData data) {
        ReportSnapshotDataVO vo = new ReportSnapshotDataVO();
        vo.setId(ValueFormats.id(data.getId()));
        vo.setSnapshotBatchId(ValueFormats.id(data.getSnapshotBatchId()));
        vo.setCompanyId(ValueFormats.id(data.getCompanyId()));
        vo.setDimensionKey(data.getDimensionKey());
        vo.setDimensionSnapshot(data.getDimensionSnapshot());
        vo.setMetricSnapshot(data.getMetricSnapshot());
        vo.setCurrencyCode(data.getCurrencyCode());
        vo.setOriginalAmount(ValueFormats.decimal(data.getOriginalAmount()));
        vo.setBaseCurrencyCode(data.getBaseCurrencyCode());
        vo.setBaseAmount(ValueFormats.decimal(data.getBaseAmount()));
        vo.setExchangeRate(ValueFormats.decimal(data.getExchangeRate()));
        vo.setCreatedAt(ReportSnapshotSupport.dateTime(data.getCreatedAt()));
        return vo;
    }
}
