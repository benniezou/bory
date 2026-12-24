package com.bory.gad.affair.seal.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.domain.SealApplication;
import com.bory.gad.affair.seal.domain.SealApplicationDetail;
import com.bory.gad.affair.seal.domain.SealUsageRecord;
import com.bory.gad.affair.seal.dto.SealReportQuery;
import com.bory.gad.affair.seal.mapper.SealApplicationDetailMapper;
import com.bory.gad.affair.seal.mapper.SealApplicationMapper;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.affair.seal.mapper.SealUsageRecordMapper;
import com.bory.gad.affair.seal.service.ISealReportService;
import com.bory.gad.affair.seal.support.SealConvertSupport;
import com.bory.gad.affair.seal.support.SealFileSupport;
import com.bory.gad.affair.seal.vo.SealApplicationReportVO;
import com.bory.gad.affair.seal.vo.SealArchiveReportVO;
import com.bory.gad.affair.seal.vo.SealContractReportVO;
import com.bory.gad.affair.seal.vo.SealCounterpartyReportVO;
import com.bory.gad.affair.seal.vo.SealExpiryWarningVO;
import com.bory.gad.affair.seal.vo.SealFileVO;
import com.bory.gad.affair.seal.vo.SealUsageRecordVO;
import com.bory.gad.affair.seal.vo.SealUsageReportVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * 印章统计报表（SEAL-01..07）。
 *
 * <p>GAD 已单公司化，公司维度统一输出 CURRENT/当前公司；金额按币种分组汇总，绝不跨币种直接求和；
 * 合同类统计仅纳入未取消且已登记的申请（PENDING_USE/IN_USE/COMPLETED）。
 */
@Service
public class SealReportServiceImpl implements ISealReportService {

    private static final String COMPANY_KEY = SealApplicationConstants.COMPANY_KEY_CURRENT;

    private static final String COMPANY_NAME = SealApplicationConstants.COMPANY_NAME_CURRENT;

    private static final List<String> ACTIVE_CONTRACT_STATUSES = Arrays.asList(
            SealApplicationConstants.APP_PENDING_USE,
            SealApplicationConstants.APP_IN_USE,
            SealApplicationConstants.APP_COMPLETED);

    private static final List<String> USED_STATUSES = Arrays.asList(
            SealApplicationConstants.USAGE_IN_PROGRESS,
            SealApplicationConstants.USAGE_COMPLETED);

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final SealMapper sealMapper;

    private final SealApplicationMapper applicationMapper;

    private final SealApplicationDetailMapper detailMapper;

    private final SealUsageRecordMapper usageMapper;

    private final SealFileSupport fileSupport;

    public SealReportServiceImpl(SealMapper sealMapper, SealApplicationMapper applicationMapper,
                                 SealApplicationDetailMapper detailMapper, SealUsageRecordMapper usageMapper,
                                 SealFileSupport fileSupport) {
        this.sealMapper = sealMapper;
        this.applicationMapper = applicationMapper;
        this.detailMapper = detailMapper;
        this.usageMapper = usageMapper;
        this.fileSupport = fileSupport;
    }

    // ------------------------------------------------------------ SEAL-01

    @Override
    public List<SealArchiveReportVO> archiveReport(SealReportQuery query) {
        SealReportQuery q = normalize(query);
        var wrapper = Wrappers.<Seal>lambdaQuery();
        if (q.getSealId() != null) {
            wrapper.eq(Seal::getId, q.getSealId());
        }
        List<Seal> seals = sealMapper.selectList(wrapper);
        Map<String, Long> counts = new TreeMap<>();
        for (Seal seal : seals) {
            String key = nullSafe(seal.getSealType()) + "|" + nullSafe(seal.getSealStatus());
            counts.merge(key, 1L, Long::sum);
        }
        List<SealArchiveReportVO> result = new ArrayList<>();
        for (Map.Entry<String, Long> entry : counts.entrySet()) {
            String[] parts = entry.getKey().split("\\|", -1);
            result.add(new SealArchiveReportVO(COMPANY_KEY, COMPANY_NAME, parts[0], parts[1], entry.getValue()));
        }
        return result;
    }

    // ------------------------------------------------------------ SEAL-02

    @Override
    public List<SealUsageReportVO> usageReport(SealReportQuery query) {
        SealReportQuery q = normalize(query);
        var wrapper = Wrappers.<SealUsageRecord>lambdaQuery()
                .in(SealUsageRecord::getUsageStatus, USED_STATUSES)
                .eq(q.getSealId() != null, SealUsageRecord::getSealId, q.getSealId());
        applyUsageTimeRange(wrapper, q);
        List<SealUsageRecord> usages = usageMapper.selectList(wrapper);
        if (usages.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, SealApplication> appMap = loadApplicationMap(usages.stream()
                .map(SealUsageRecord::getApplicationId).collect(Collectors.toList()));
        Map<Long, Seal> sealMap = loadSealMap(usages.stream().map(SealUsageRecord::getSealId)
                .filter(Objects::nonNull).collect(Collectors.toList()));
        Map<String, UsageGroup> groups = new LinkedHashMap<>();
        for (SealUsageRecord usage : usages) {
            SealApplication app = appMap.get(usage.getApplicationId());
            Long departmentId = app == null ? null : app.getDepartmentId();
            if (q.getDepartmentId() != null && !q.getDepartmentId().equals(departmentId)) {
                continue;
            }
            String month = usage.getUsageTime() == null ? "UNKNOWN" : MONTH_FORMAT.format(usage.getUsageTime());
            String key = usage.getSealId() + "|" + month + "|" + (departmentId == null ? "" : departmentId);
            UsageGroup group = groups.get(key);
            if (group == null) {
                group = new UsageGroup(usage.getSealId(), month, departmentId);
                groups.put(key, group);
            }
            group.usageCount += 1L;
            group.totalDocumentCount += usage.getActualDocumentCount() == null ? 0L
                    : usage.getActualDocumentCount();
        }
        List<SealUsageReportVO> result = new ArrayList<>();
        for (UsageGroup group : groups.values()) {
            Seal seal = sealMap.get(group.sealId);
            result.add(new SealUsageReportVO(COMPANY_KEY, COMPANY_NAME, idStr(group.sealId),
                    seal == null ? null : seal.getSealCode(), seal == null ? null : seal.getSealName(),
                    group.month, idStr(group.departmentId), group.usageCount, group.totalDocumentCount));
        }
        result.sort(Comparator.comparing((SealUsageReportVO vo) -> vo.getMonth() == null ? "" : vo.getMonth())
                .thenComparing(vo -> vo.getSealId() == null ? "" : vo.getSealId())
                .thenComparing(vo -> vo.getDepartmentId() == null ? "" : vo.getDepartmentId()));
        return result;
    }

    // ------------------------------------------------------------ SEAL-03

    @Override
    public List<SealApplicationReportVO> applicationReport(SealReportQuery query) {
        SealReportQuery q = normalize(query);
        var wrapper = Wrappers.<SealApplication>lambdaQuery()
                .eq(q.getSealId() != null, SealApplication::getSealId, q.getSealId())
                .eq(q.getDepartmentId() != null, SealApplication::getDepartmentId, q.getDepartmentId());
        applyApplicationTimeRange(wrapper, q);
        List<SealApplication> apps = applicationMapper.selectList(wrapper);
        Map<String, Long> counts = new HashMap<>();
        for (SealApplication app : apps) {
            counts.merge(app.getApplicationStatus(), 1L, Long::sum);
        }
        List<SealApplicationReportVO> result = new ArrayList<>();
        for (String status : SealApplicationConstants.APP_STATUSES) {
            result.add(new SealApplicationReportVO(COMPANY_KEY, COMPANY_NAME, status,
                    counts.getOrDefault(status, 0L)));
        }
        return result;
    }

    // ------------------------------------------------------------ SEAL-04

    @Override
    public List<SealContractReportVO> contractReport(SealReportQuery query) {
        SealReportQuery q = normalize(query);
        Map<Long, SealApplication> appMap = loadActiveContractApplications(q);
        Map<Long, Seal> sealMap = loadSealMap(appMap.values().stream().map(SealApplication::getSealId)
                .filter(Objects::nonNull).collect(Collectors.toList()));
        if (appMap.isEmpty()) {
            return Collections.emptyList();
        }
        var wrapper = Wrappers.<SealApplicationDetail>lambdaQuery()
                .in(SealApplicationDetail::getApplicationId, appMap.keySet())
                .eq(StringUtils.hasText(q.getCurrencyCode()), SealApplicationDetail::getCurrencyCode,
                        q.getCurrencyCode());
        List<SealApplicationDetail> details = detailMapper.selectList(wrapper);
        Map<String, AmountGroup> groups = new LinkedHashMap<>();
        for (SealApplicationDetail detail : details) {
            String key = nullSafe(detail.getCurrencyCode()) + "|" + nullSafe(detail.getDocumentType());
            AmountGroup group = groups.computeIfAbsent(key,
                    k -> new AmountGroup(detail.getCurrencyCode(), detail.getDocumentType()));
            group.contractCount += 1L;
            group.totalAmount = group.totalAmount.add(detail.getDocumentAmount() == null
                    ? BigDecimal.ZERO : detail.getDocumentAmount());
        }
        List<SealContractReportVO> result = new ArrayList<>();
        for (AmountGroup group : groups.values()) {
            result.add(new SealContractReportVO(COMPANY_KEY, COMPANY_NAME, group.currencyCode,
                    group.documentType, group.contractCount, amountText(group.totalAmount)));
        }
        result.sort(Comparator.comparing((SealContractReportVO vo) -> nullSafe(vo.getCurrencyCode()))
                .thenComparing(vo -> nullSafe(vo.getDocumentType())));
        return result;
    }

    // ------------------------------------------------------------ SEAL-05

    @Override
    public List<SealExpiryWarningVO> expiryWarningReport(SealReportQuery query) {
        SealReportQuery q = normalize(query);
        int warningDays = q.getWarningDays() == null ? 30 : q.getWarningDays();
        if (warningDays < 1 || warningDays > 365) {
            throw new ServiceException("到期预警天数需在 1~365 之间");
        }
        LocalDate asOfDate = q.getAsOfDate() == null ? LocalDate.now() : q.getAsOfDate();
        LocalDate warningEnd = asOfDate.plusDays(warningDays);
        Map<Long, SealApplication> appMap = loadActiveContractApplications(q);
        if (appMap.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, Seal> sealMap = loadSealMap(appMap.values().stream().map(SealApplication::getSealId)
                .filter(Objects::nonNull).collect(Collectors.toList()));
        var wrapper = Wrappers.<SealApplicationDetail>lambdaQuery()
                .in(SealApplicationDetail::getApplicationId, appMap.keySet())
                .isNotNull(SealApplicationDetail::getExpiryDate)
                .eq(StringUtils.hasText(q.getCurrencyCode()), SealApplicationDetail::getCurrencyCode,
                        q.getCurrencyCode());
        List<SealApplicationDetail> details = detailMapper.selectList(wrapper);
        List<SealExpiryWarningVO> result = new ArrayList<>();
        for (SealApplicationDetail detail : details) {
            LocalDate expiry = detail.getExpiryDate();
            if (expiry == null) {
                continue;
            }
            String state;
            if (expiry.isBefore(asOfDate)) {
                state = "EXPIRED";
            } else if (!expiry.isAfter(warningEnd)) {
                state = "UPCOMING";
            } else {
                continue;
            }
            SealApplication app = appMap.get(detail.getApplicationId());
            Seal seal = app == null || app.getSealId() == null ? null : sealMap.get(app.getSealId());
            SealExpiryWarningVO vo = new SealExpiryWarningVO();
            vo.setApplicationId(idStr(detail.getApplicationId()));
            vo.setApplicationNo(app == null ? null : app.getApplicationNo());
            vo.setDetailId(idStr(detail.getId()));
            vo.setSealId(app == null ? null : idStr(app.getSealId()));
            vo.setSealCode(seal == null ? null : seal.getSealCode());
            vo.setSealName(seal == null ? null : seal.getSealName());
            vo.setCounterpartyName(detail.getCounterpartyName());
            vo.setDocumentType(detail.getDocumentType());
            vo.setDocumentAmount(detail.getDocumentAmount() == null ? null
                    : amountText(detail.getDocumentAmount()));
            vo.setCurrencyCode(detail.getCurrencyCode());
            vo.setExpiryDate(SealConvertSupport.formatDate(expiry));
            vo.setExpiryState(state);
            vo.setDaysToExpiry(ChronoUnit.DAYS.between(asOfDate, expiry));
            vo.setContractTerm(detail.getContractTerm());
            vo.setContractTermUnit(detail.getContractTermUnit());
            vo.setExpiryManualFlag(detail.getExpiryManualFlag() == null ? 0 : detail.getExpiryManualFlag());
            result.add(vo);
        }
        result.sort(Comparator.comparing((SealExpiryWarningVO vo) -> vo.getExpiryDate() == null ? "" : vo.getExpiryDate())
                .thenComparing(vo -> vo.getDetailId() == null ? "" : vo.getDetailId()));
        return result;
    }

    // ------------------------------------------------------------ SEAL-06

    @Override
    public List<SealCounterpartyReportVO> counterpartyReport(SealReportQuery query) {
        SealReportQuery q = normalize(query);
        Map<Long, SealApplication> appMap = loadActiveContractApplications(q);
        if (appMap.isEmpty()) {
            return Collections.emptyList();
        }
        var wrapper = Wrappers.<SealApplicationDetail>lambdaQuery()
                .in(SealApplicationDetail::getApplicationId, appMap.keySet())
                .eq(StringUtils.hasText(q.getCurrencyCode()), SealApplicationDetail::getCurrencyCode,
                        q.getCurrencyCode());
        List<SealApplicationDetail> details = detailMapper.selectList(wrapper);
        Map<String, CounterpartyGroup> groups = new LinkedHashMap<>();
        for (SealApplicationDetail detail : details) {
            String key = nullSafe(detail.getCounterpartyName()) + "|" + nullSafe(detail.getCurrencyCode());
            CounterpartyGroup group = groups.computeIfAbsent(key,
                    k -> new CounterpartyGroup(detail.getCounterpartyName(), detail.getCurrencyCode()));
            group.contractCount += 1L;
            group.totalAmount = group.totalAmount.add(detail.getDocumentAmount() == null
                    ? BigDecimal.ZERO : detail.getDocumentAmount());
        }
        List<SealCounterpartyReportVO> result = new ArrayList<>();
        for (CounterpartyGroup group : groups.values()) {
            result.add(new SealCounterpartyReportVO(COMPANY_KEY, COMPANY_NAME, group.counterpartyName,
                    group.currencyCode, group.contractCount, amountText(group.totalAmount)));
        }
        result.sort(Comparator.comparing((SealCounterpartyReportVO vo) -> nullSafe(vo.getCounterpartyName()))
                .thenComparing(vo -> nullSafe(vo.getCurrencyCode())));
        return result;
    }

    // ------------------------------------------------------------ SEAL-07

    @Override
    public List<SealUsageRecordVO> usageDetailReport(SealReportQuery query) {
        SealReportQuery q = normalize(query);
        var wrapper = Wrappers.<SealUsageRecord>lambdaQuery()
                .eq(q.getSealId() != null, SealUsageRecord::getSealId, q.getSealId())
                .orderByDesc(SealUsageRecord::getUsageTime)
                .orderByDesc(SealUsageRecord::getId);
        applyUsageTimeRange(wrapper, q);
        List<SealUsageRecord> usages = usageMapper.selectList(wrapper);
        Map<Long, SealApplication> appMap = loadApplicationMap(usages.stream()
                .map(SealUsageRecord::getApplicationId).collect(Collectors.toList()));
        List<SealUsageRecord> filtered = new ArrayList<>();
        for (SealUsageRecord usage : usages) {
            if (q.getDepartmentId() != null) {
                SealApplication app = appMap.get(usage.getApplicationId());
                if (app == null || !q.getDepartmentId().equals(app.getDepartmentId())) {
                    continue;
                }
            }
            filtered.add(usage);
        }
        Map<Long, Seal> sealMap = loadSealMap(filtered.stream().map(SealUsageRecord::getSealId)
                .filter(Objects::nonNull).collect(Collectors.toList()));
        Set<Long> relationIds = filtered.stream().map(SealUsageRecord::getUsageFileRelationId)
                .filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        Map<Long, SealFileVO> fileMap = fileSupport.toVOMapByIds(relationIds);
        return filtered.stream()
                .map(u -> SealConvertSupport.toUsageVO(u, appMap.get(u.getApplicationId()),
                        sealMap.get(u.getSealId()), fileMap.get(u.getUsageFileRelationId())))
                .collect(Collectors.toList());
    }

    // ------------------------------------------------------------ 内部

    private SealReportQuery normalize(SealReportQuery query) {
        SealReportQuery q = query == null ? new SealReportQuery() : query;
        if (q.getFromDate() != null && q.getToDate() != null && q.getFromDate().isAfter(q.getToDate())) {
            throw new ServiceException("统计起始日期不能晚于结束日期");
        }
        if (q.getSealId() != null) {
            com.bory.gad.common.support.ValueFormats.requireId(q.getSealId(), "印章档案ID");
        }
        if (q.getDepartmentId() != null) {
            com.bory.gad.common.support.ValueFormats.requireId(q.getDepartmentId(), "部门ID");
        }
        if (StringUtils.hasText(q.getCurrencyCode())) {
            String code = q.getCurrencyCode().trim().toUpperCase();
            if (code.length() > 16) {
                throw new ServiceException("币种编码超长");
            }
            q.setCurrencyCode(code);
        } else {
            q.setCurrencyCode(null);
        }
        return q;
    }

    private void applyUsageTimeRange(com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SealUsageRecord> wrapper,
                                     SealReportQuery q) {
        if (q.getFromDate() != null) {
            wrapper.ge(SealUsageRecord::getUsageTime, q.getFromDate().atStartOfDay());
        }
        if (q.getToDate() != null) {
            wrapper.lt(SealUsageRecord::getUsageTime, q.getToDate().plusDays(1).atStartOfDay());
        }
    }

    private void applyApplicationTimeRange(
            com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SealApplication> wrapper,
            SealReportQuery q) {
        if (q.getFromDate() != null) {
            wrapper.ge(SealApplication::getUseTime, q.getFromDate().atStartOfDay());
        }
        if (q.getToDate() != null) {
            wrapper.lt(SealApplication::getUseTime, q.getToDate().plusDays(1).atStartOfDay());
        }
    }

    private Map<Long, SealApplication> loadActiveContractApplications(SealReportQuery q) {
        var wrapper = Wrappers.<SealApplication>lambdaQuery()
                .in(SealApplication::getApplicationStatus, ACTIVE_CONTRACT_STATUSES)
                .eq(q.getSealId() != null, SealApplication::getSealId, q.getSealId())
                .eq(q.getDepartmentId() != null, SealApplication::getDepartmentId, q.getDepartmentId());
        applyApplicationTimeRange(wrapper, q);
        List<SealApplication> apps = applicationMapper.selectList(wrapper);
        Map<Long, SealApplication> map = new LinkedHashMap<>();
        for (SealApplication app : apps) {
            map.put(app.getId(), app);
        }
        return map;
    }

    private Map<Long, SealApplication> loadApplicationMap(Collection<Long> appIds) {
        List<Long> ids = appIds == null ? Collections.emptyList()
                : appIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        List<SealApplication> apps = applicationMapper.selectBatchIds(ids);
        Map<Long, SealApplication> map = new HashMap<>();
        for (SealApplication app : apps) {
            map.put(app.getId(), app);
        }
        return map;
    }

    private Map<Long, Seal> loadSealMap(Collection<Long> sealIds) {
        List<Long> ids = sealIds == null ? Collections.emptyList()
                : sealIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Seal> seals = sealMapper.selectBatchIds(ids);
        Map<Long, Seal> map = new HashMap<>();
        for (Seal seal : seals) {
            map.put(seal.getId(), seal);
        }
        return map;
    }

    private static String amountText(BigDecimal amount) {
        if (amount == null) {
            return null;
        }
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String nullSafe(String value) {
        return value == null ? "" : value;
    }

    private static String idStr(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    private static final class UsageGroup {
        private final Long sealId;
        private final String month;
        private final Long departmentId;
        private long usageCount;
        private long totalDocumentCount;

        private UsageGroup(Long sealId, String month, Long departmentId) {
            this.sealId = sealId;
            this.month = month;
            this.departmentId = departmentId;
        }
    }

    private static final class AmountGroup {
        private final String currencyCode;
        private final String documentType;
        private long contractCount;
        private BigDecimal totalAmount = BigDecimal.ZERO;

        private AmountGroup(String currencyCode, String documentType) {
            this.currencyCode = currencyCode;
            this.documentType = documentType;
        }
    }

    private static final class CounterpartyGroup {
        private final String counterpartyName;
        private final String currencyCode;
        private long contractCount;
        private BigDecimal totalAmount = BigDecimal.ZERO;

        private CounterpartyGroup(String counterpartyName, String currencyCode) {
            this.counterpartyName = counterpartyName;
            this.currencyCode = currencyCode;
        }
    }
}
