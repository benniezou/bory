package com.bory.gad.visitor.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.visitor.mapper.VisitorStatsMapper;
import com.bory.gad.visitor.service.VisitorStatsService;
import com.bory.gad.visitor.support.VisitorDateTimes;
import com.bory.gad.visitor.vo.VisitorStatsVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 访客统计概览（05.12）。
 *
 * <p>纯读侧：实时 COUNT，不建汇总表。默认统计窗口为最近 30 天（dateFrom 为空时取
 * now - 30 天的零点，dateTo 为空时取当前时刻）；dateTo 仅传日期（长度 ≤ 10）时按「含当日」
 * 上取整到下一天零点（SQL 用 &lt; 上界），传具体时刻时按 &lt;= 该时刻处理。
 */
@Service
public class VisitorStatsServiceImpl implements VisitorStatsService {

    /** 超时未离访判定阈值：预计离开时间早于 now - 2 小时 */
    private static final int OVERDUE_HOURS = 2;

    private static final int DEFAULT_RANGE_DAYS = 30;

    private final VisitorStatsMapper statsMapper;

    private final CompanyScopeResolver companyScopeResolver;

    public VisitorStatsServiceImpl(VisitorStatsMapper statsMapper, CompanyScopeResolver companyScopeResolver) {
        this.statsMapper = statsMapper;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public VisitorStatsVO overview(Long companyId, String dateFrom, String dateTo) {
        if (companyId == null) {
            throw new ServiceException("缺少公司ID");
        }
        companyScopeResolver.resolve(OperatorContext.current().getOperatorId(), companyId);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from = resolveFrom(dateFrom, now);
        // SQL 统一用 [from, toExclusive) 半开区间：日期入参上取整到次日零点即等价于 <= 当日
        LocalDateTime toExclusive;
        String toText;
        if (!StringUtils.hasText(dateTo)) {
            toExclusive = now;
            toText = ValueFormats.dateTime(now);
        } else if (dateTo.trim().length() <= 10) {
            LocalDateTime dayStart = VisitorDateTimes.require(dateTo, "结束日期");
            toExclusive = dayStart.plusDays(1);
            toText = ValueFormats.dateTime(toExclusive.minusSeconds(1));
        } else {
            LocalDateTime end = VisitorDateTimes.require(dateTo, "结束日期");
            // 列精度为秒：< (end + 1s) 与 <= end 等价
            toExclusive = end.plusSeconds(1);
            toText = ValueFormats.dateTime(end);
        }
        VisitorStatsVO vo = new VisitorStatsVO();
        vo.setTotalVisitors(String.valueOf(statsMapper.countActiveVisitors(companyId)));
        vo.setAppointmentCount(String.valueOf(statsMapper.countAppointments(companyId, from, toExclusive)));
        vo.setCheckinCount(String.valueOf(statsMapper.countCheckins(companyId, from, toExclusive)));
        vo.setOnSiteCount(String.valueOf(statsMapper.countOnSite(companyId)));
        vo.setPendingReviewCount(String.valueOf(statsMapper.countPendingReview(companyId)));
        vo.setOverdueCount(String.valueOf(statsMapper.countOverdue(companyId, now.minusHours(OVERDUE_HOURS))));
        vo.setActiveRestrictionCount(String.valueOf(statsMapper.countActiveRestrictions(companyId)));
        vo.setOpenExceptionCount(String.valueOf(statsMapper.countOpenExceptions(companyId)));
        vo.setActivePassCount(String.valueOf(statsMapper.countActivePasses(companyId)));
        vo.setAppointmentStatusCounts(toCountMap(statsMapper.countAppointmentByStatus(companyId), "status"));
        vo.setVisitorCategoryCounts(toCountMap(statsMapper.countVisitorByCategory(companyId), "category"));
        vo.setDateFrom(ValueFormats.dateTime(from));
        vo.setDateTo(toText);
        return vo;
    }

    private static LocalDateTime resolveFrom(String dateFrom, LocalDateTime now) {
        if (!StringUtils.hasText(dateFrom)) {
            return now.minusDays(DEFAULT_RANGE_DAYS).toLocalDate().atStartOfDay();
        }
        return VisitorDateTimes.require(dateFrom, "开始日期");
    }

    private static Map<String, String> toCountMap(List<Map<String, Object>> rows, String keyColumn) {
        Map<String, String> result = new LinkedHashMap<>();
        if (rows == null) {
            return result;
        }
        for (Map<String, Object> row : rows) {
            if (row == null) {
                continue;
            }
            Object key = row.get(keyColumn);
            if (key == null) {
                continue;
            }
            Object count = row.get("cnt");
            result.put(String.valueOf(key), count == null ? "0" : String.valueOf(count));
        }
        return result;
    }
}
