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
import com.bory.gad.report.snapshot.domain.ReportGroupSummaryBatch;
import com.bory.gad.report.snapshot.domain.ReportGroupSummaryLine;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryLineAppendRequest;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryLineItemRequest;
import com.bory.gad.report.snapshot.dto.ReportGroupSummaryLineQuery;
import com.bory.gad.report.snapshot.mapper.ReportGroupSummaryBatchMapper;
import com.bory.gad.report.snapshot.mapper.ReportGroupSummaryLineMapper;
import com.bory.gad.report.snapshot.service.IReportGroupSummaryLineService;
import com.bory.gad.report.snapshot.vo.ReportGroupSummaryLineVO;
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
 * 集团汇总明细编排（gad_report_group_summary_line）：
 * 仅所属汇总批次 GENERATING 时可批量追加；每行校验公司可写范围；
 * ORIGINAL_CURRENCY 按币种分列（currency_code 为原币，清空本位币字段）；
 * BASE_CURRENCY 必填与批次一致的 base_currency_code、base_amount 与大于 0 的财务汇率；
 * 唯一键 (summary_batch_id, company_id, currency_code) 预先查重 + 请求内查重 + DB 兜底；只追加不修改/删除。
 */
@Service
public class ReportGroupSummaryLineServiceImpl implements IReportGroupSummaryLineService {

    private static final String BIZ = ReportSnapshotConstants.BIZ_GROUP_SUMMARY_LINE;

    private final ReportGroupSummaryLineTxService txService;

    private final ReportGroupSummaryLineMapper lineMapper;

    private final ReportGroupSummaryBatchMapper batchMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ReportGroupSummaryLineServiceImpl(ReportGroupSummaryLineTxService txService,
                                             ReportGroupSummaryLineMapper lineMapper,
                                             ReportGroupSummaryBatchMapper batchMapper,
                                             IdempotencyGuard idempotencyGuard,
                                             CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.lineMapper = lineMapper;
        this.batchMapper = batchMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<ReportGroupSummaryLineVO> page(ReportGroupSummaryLineQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ReportSnapshotSupport.requireCompany(query.getCompanyId());
        ReportSnapshotSupport.checkOptionalId(query.getSummaryBatchId(), "集团汇总批次ID");
        String currencyCode = ReportSnapshotSupport.normalizeCurrencyOrNull(
                query.getCurrencyCode(), "币种");
        long pageNum = ReportSnapshotSupport.pageNum(query.getPageNum());
        long pageSize = ReportSnapshotSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ReportGroupSummaryLine>lambdaQuery()
                .eq(ReportGroupSummaryLine::getCompanyId, companyId)
                .eq(query.getSummaryBatchId() != null,
                        ReportGroupSummaryLine::getSummaryBatchId, query.getSummaryBatchId())
                .eq(currencyCode != null, ReportGroupSummaryLine::getCurrencyCode, currencyCode)
                .orderByDesc(ReportGroupSummaryLine::getCreatedAt)
                .orderByDesc(ReportGroupSummaryLine::getId);
        Page<ReportGroupSummaryLine> page = new Page<>(pageNum, pageSize);
        IPage<ReportGroupSummaryLine> source = lineMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ReportGroupSummaryLineVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ReportGroupSummaryLine> records = source.getRecords() == null ? List.of()
                : source.getRecords();
        result.setRecords(records.stream().map(ReportGroupSummaryLineServiceImpl::toVO)
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public ReportGroupSummaryLineVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ReportSnapshotSupport.requireCompany(companyId);
        Long lineId = ValueFormats.requireId(id, "集团汇总明细ID");
        ReportGroupSummaryLine line = lineMapper.selectById(lineId);
        if (line == null || line.getCompanyId() == null
                || !line.getCompanyId().equals(resolvedCompanyId)) {
            throw new ServiceException("集团汇总明细不存在或无权访问");
        }
        return toVO(line);
    }

    // ------------------------------------------------------------ 追加

    @Override
    public List<String> append(ReportGroupSummaryLineAppendRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long batchId = ValueFormats.requireId(request.getSummaryBatchId(), "集团汇总批次ID");
        List<ReportGroupSummaryLineItemRequest> items = request.getItems();
        if (items == null || items.isEmpty()) {
            throw new ServiceException("集团汇总明细项不能为空");
        }
        if (items.size() > ReportSnapshotConstants.MAX_APPEND_ITEMS) {
            throw new ServiceException("单次最多追加 "
                    + ReportSnapshotConstants.MAX_APPEND_ITEMS + " 条集团汇总明细");
        }
        String reason = ReportSnapshotSupport.reasonOrDefault(request.getReason(),
                ReportSnapshotConstants.DEFAULT_GROUP_SUMMARY_LINE_APPEND_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ReportSnapshotConstants.ACTION_APPEND, ReportSnapshotSupport.str(batchId), reason,
                String.valueOf(items.size()), itemsFingerprint(items)));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return List.of(String.valueOf(replayed));
        }
        ReportGroupSummaryBatch batch = batchMapper.selectById(batchId);
        if (batch == null) {
            throw new ServiceException("集团汇总批次不存在或无权访问");
        }
        if (!ReportSnapshotConstants.SUMMARY_STATUS_GENERATING.equals(
                batch.getSummaryStatus())) {
            throw new ServiceException("仅生成中(GENERATING)的集团汇总批次可追加明细，当前状态："
                    + batch.getSummaryStatus());
        }
        boolean baseMode = ReportSnapshotConstants.SUMMARY_MODE_BASE_CURRENCY.equals(
                batch.getSummaryMode());
        List<ReportGroupSummaryLine> rows = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ReportGroupSummaryLineItemRequest item : items) {
            if (item == null) {
                throw new ServiceException("集团汇总明细项不能为空");
            }
            Long companyId = ValueFormats.requireId(item.getCompanyId(), "公司ID");
            companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
            String currencyCode = ReportSnapshotSupport.requireCurrencyCode(
                    item.getCurrencyCode(), "币种");
            String metricSnapshot = ReportSnapshotSupport.normalizeJsonRequired(
                    item.getMetricSnapshot(), ReportSnapshotConstants.JSON_MAX_LEN, "指标快照");
            BigDecimal originalAmount = item.getOriginalAmount();
            String baseCurrencyCode = null;
            BigDecimal baseAmount = null;
            BigDecimal exchangeRate = null;
            if (baseMode) {
                baseCurrencyCode = ReportSnapshotSupport.requireCurrencyCode(
                        item.getBaseCurrencyCode(), "本位币");
                if (!Objects.equals(batch.getBaseCurrencyCode(), baseCurrencyCode)) {
                    throw new ServiceException("本位币必须与汇总批次本位币一致："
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
            String duplicateKey = companyId + "|" + currencyCode;
            if (!seen.add(duplicateKey)) {
                throw new ServiceException("请求中存在重复的集团汇总明细：" + currencyCode);
            }
            ReportGroupSummaryLine line = new ReportGroupSummaryLine();
            line.setCompanyId(companyId);
            line.setCurrencyCode(currencyCode);
            line.setMetricSnapshot(metricSnapshot);
            line.setOriginalAmount(originalAmount);
            line.setBaseCurrencyCode(baseCurrencyCode);
            line.setBaseAmount(baseAmount);
            line.setExchangeRate(exchangeRate);
            rows.add(line);
        }
        List<Long> ids = txService.append(batchId, rows, reason, operator, key, fingerprint);
        return ids.stream().map(String::valueOf).collect(Collectors.toList());
    }

    // ------------------------------------------------------------ 内部

    private static String itemsFingerprint(List<ReportGroupSummaryLineItemRequest> items) {
        StringBuilder builder = new StringBuilder();
        for (ReportGroupSummaryLineItemRequest item : items) {
            if (item == null) {
                builder.append("null|");
                continue;
            }
            builder.append(ReportSnapshotSupport.str(item.getCompanyId())).append('|')
                    .append(ReportSnapshotSupport.str(item.getCurrencyCode())).append('|')
                    .append(ReportSnapshotSupport.str(item.getMetricSnapshot())).append('|')
                    .append(ReportSnapshotSupport.str(item.getOriginalAmount())).append('|')
                    .append(ReportSnapshotSupport.str(item.getBaseCurrencyCode())).append('|')
                    .append(ReportSnapshotSupport.str(item.getBaseAmount())).append('|')
                    .append(ReportSnapshotSupport.str(item.getExchangeRate())).append(';');
        }
        return builder.toString();
    }

    private static ReportGroupSummaryLineVO toVO(ReportGroupSummaryLine line) {
        ReportGroupSummaryLineVO vo = new ReportGroupSummaryLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setSummaryBatchId(ValueFormats.id(line.getSummaryBatchId()));
        vo.setCompanyId(ValueFormats.id(line.getCompanyId()));
        vo.setCurrencyCode(line.getCurrencyCode());
        vo.setMetricSnapshot(line.getMetricSnapshot());
        vo.setOriginalAmount(ValueFormats.decimal(line.getOriginalAmount()));
        vo.setBaseCurrencyCode(line.getBaseCurrencyCode());
        vo.setBaseAmount(ValueFormats.decimal(line.getBaseAmount()));
        vo.setExchangeRate(ValueFormats.decimal(line.getExchangeRate()));
        vo.setCreatedAt(ReportSnapshotSupport.dateTime(line.getCreatedAt()));
        return vo;
    }
}
