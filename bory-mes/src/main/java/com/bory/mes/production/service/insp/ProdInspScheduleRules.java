package com.bory.mes.production.service.insp;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.bory.mes.production.domain.ProdInspPlan;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * 巡检时间规则解析与展开（INTERVAL / FIXED_TIME / SHIFT）
 * <p>
 * 排程引擎与计划保存共用这套规则：保存时 validate 拦住不完整配置，
 * 排程时 expand 按生效区间与首次执行基准时间展开到 [from, to] 窗口。
 * 单次展开上限 {@link #MAX_OCCURRENCES}，避免 1 分钟间隔把 24h 窗口打爆。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public final class ProdInspScheduleRules
{
    /** 时间规则类型（字典 prod_insp_rule_type） */
    public static final String RULE_INTERVAL = "INTERVAL";
    public static final String RULE_FIXED_TIME = "FIXED_TIME";
    public static final String RULE_SHIFT = "SHIFT";

    /** 间隔单位（字典 prod_insp_interval_unit） */
    public static final String UNIT_MINUTE = "MINUTE";
    public static final String UNIT_HOUR = "HOUR";
    public static final String UNIT_DAY = "DAY";

    /** 班次编码 → 触发时刻（与现场交接班时间约定一致） */
    private static final Map<String, String> SHIFT_TIME = new LinkedHashMap<>();

    static
    {
        SHIFT_TIME.put("EARLY", "08:30");
        SHIFT_TIME.put("MIDDLE", "16:30");
        SHIFT_TIME.put("NIGHT", "00:30");
    }

    /** 单次展开的最大时间点数量 */
    public static final int MAX_OCCURRENCES = 500;

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final Logger LOG = LoggerFactory.getLogger(ProdInspScheduleRules.class);

    private ProdInspScheduleRules()
    {
    }

    /**
     * 校验时间规则是否完整；返回 null 表示通过，否则返回可直出的错误提示。
     */
    public static String validate(ProdInspPlan plan)
    {
        String ruleType = plan == null ? null : plan.getRuleType();
        if (!StringUtils.hasText(ruleType))
        {
            return "时间规则类型不能为空";
        }
        switch (ruleType)
        {
            case RULE_INTERVAL:
                if (plan.getIntervalValue() == null || plan.getIntervalValue() <= 0)
                {
                    return "固定间隔必须为正整数";
                }
                if (!UNIT_MINUTE.equals(plan.getIntervalUnit()) && !UNIT_HOUR.equals(plan.getIntervalUnit())
                        && !UNIT_DAY.equals(plan.getIntervalUnit()))
                {
                    return "间隔单位只能是 MINUTE/HOUR/DAY";
                }
                return null;
            case RULE_FIXED_TIME:
            {
                List<String> fixedTimes;
                try
                {
                    fixedTimes = parseFixedTimes(plan.getFixedTimes());
                }
                catch (IllegalArgumentException e)
                {
                    return "每日固定时间点格式非法（应为 HH:mm 字符串数组）";
                }
                if (fixedTimes.isEmpty())
                {
                    return "每日固定时间点不能为空（HH:mm 数组）";
                }
                return null;
            }
            case RULE_SHIFT:
            {
                List<String> codes;
                try
                {
                    codes = parseShiftCodes(plan.getShiftCodes());
                }
                catch (IllegalArgumentException e)
                {
                    return "班次编码格式非法（应为字符串数组）";
                }
                if (codes.isEmpty())
                {
                    return "班次编码不能为空";
                }
                for (String code : codes)
                {
                    if (!SHIFT_TIME.containsKey(code))
                    {
                        return "不支持的班次编码: " + code;
                    }
                }
                return null;
            }
            default:
                return "不支持的时间规则类型: " + ruleType;
        }
    }

    /**
     * 按规则把 [from, to] 窗口展开为执行时间点（升序、去重）。
     * 窗口会被首次执行基准时间与生效日期裁剪；规则不完整时返回空列表。
     */
    public static List<LocalDateTime> expand(ProdInspPlan plan, LocalDateTime from, LocalDateTime to)
    {
        List<LocalDateTime> result = new ArrayList<>();
        if (plan == null || from == null || to == null || !to.isAfter(from))
        {
            return result;
        }
        LocalDateTime windowStart = from;
        LocalDateTime windowEnd = to;
        if (plan.getEffectiveStart() != null)
        {
            LocalDateTime start = plan.getEffectiveStart().atStartOfDay();
            if (start.isAfter(windowStart))
            {
                windowStart = start;
            }
        }
        if (plan.getEffectiveEnd() != null)
        {
            LocalDateTime end = plan.getEffectiveEnd().atTime(LocalTime.of(23, 59, 59));
            if (end.isBefore(windowEnd))
            {
                windowEnd = end;
            }
        }
        if (plan.getFirstExecTime() != null && plan.getFirstExecTime().isAfter(windowStart))
        {
            windowStart = plan.getFirstExecTime();
        }
        if (!windowEnd.isAfter(windowStart))
        {
            return result;
        }

        String ruleType = plan.getRuleType() == null ? "" : plan.getRuleType();
        try
        {
            if (RULE_INTERVAL.equals(ruleType))
            {
                expandInterval(plan, windowStart, windowEnd, result);
            }
            else if (RULE_FIXED_TIME.equals(ruleType))
            {
                expandDaily(parseFixedTimes(plan.getFixedTimes()), windowStart, windowEnd, result);
            }
            else if (RULE_SHIFT.equals(ruleType))
            {
                List<String> times = new ArrayList<>();
                for (String code : parseShiftCodes(plan.getShiftCodes()))
                {
                    String hhmm = SHIFT_TIME.get(code);
                    if (hhmm != null)
                    {
                        times.add(hhmm);
                    }
                }
                expandDaily(times, windowStart, windowEnd, result);
            }
        }
        catch (IllegalArgumentException e)
        {
            LOG.error("巡检计划[{}]时间规则 JSON 解析失败，跳过展开：reason={}",
                    plan.getPlanCode(), e.getMessage(), e);
            return new ArrayList<>();
        }
        return result;
    }

    /**
     * 固定间隔：以首次执行基准时间为锚点按步长推进，窗口起点用向上取整跳步。
     */
    private static void expandInterval(ProdInspPlan plan, LocalDateTime start, LocalDateTime end,
            List<LocalDateTime> out)
    {
        long stepMinutes = intervalMinutes(plan.getIntervalValue(), plan.getIntervalUnit());
        if (stepMinutes <= 0)
        {
            return;
        }
        LocalDateTime base = plan.getFirstExecTime();
        if (base == null)
        {
            base = plan.getEffectiveStart() != null ? plan.getEffectiveStart().atStartOfDay() : start;
        }
        base = base.withSecond(0).withNano(0);
        if (base.isBefore(start))
        {
            long gapMinutes = Duration.between(base, start).toMinutes();
            long steps = (gapMinutes + stepMinutes - 1) / stepMinutes;
            base = base.plusMinutes(steps * stepMinutes);
        }
        while (!base.isAfter(end) && out.size() < MAX_OCCURRENCES)
        {
            out.add(base);
            base = base.plusMinutes(stepMinutes);
        }
    }

    /**
     * 每日定点：逐日叠加时间点，窗口外的候选跳过。
     */
    private static void expandDaily(List<String> times, LocalDateTime start, LocalDateTime end,
            List<LocalDateTime> out)
    {
        if (times == null || times.isEmpty())
        {
            return;
        }
        List<String> sorted = new ArrayList<>(times);
        Collections.sort(sorted);
        for (LocalDate date = start.toLocalDate(); !date.isAfter(end.toLocalDate())
                && out.size() < MAX_OCCURRENCES; date = date.plusDays(1))
        {
            for (String hhmm : sorted)
            {
                LocalTime time = parseTime(hhmm);
                if (time == null)
                {
                    continue;
                }
                LocalDateTime candidate = LocalDateTime.of(date, time);
                if (candidate.isBefore(start) || candidate.isAfter(end))
                {
                    continue;
                }
                out.add(candidate);
                if (out.size() >= MAX_OCCURRENCES)
                {
                    return;
                }
            }
        }
    }

    /**
     * 解析每日固定时间点 JSON 数组，非法项忽略并归一化为 HH:mm。
     */
    public static List<String> parseFixedTimes(String json)
    {
        List<String> raw = parseStringArray(json);
        List<String> result = new ArrayList<>();
        for (String item : raw)
        {
            String normalized = parseTimeText(item);
            if (normalized != null)
            {
                result.add(normalized);
            }
        }
        return result;
    }

    /**
     * 解析班次编码 JSON 数组，去空去重。
     */
    public static List<String> parseShiftCodes(String json)
    {
        List<String> result = new ArrayList<>();
        for (String item : parseStringArray(json))
        {
            if (StringUtils.hasText(item) && !result.contains(item.trim()))
            {
                result.add(item.trim());
            }
        }
        return result;
    }

    private static List<String> parseStringArray(String json)
    {
        if (!StringUtils.hasText(json))
        {
            return Collections.emptyList();
        }
        try
        {
            List<String> values = JSON.readValue(json, new TypeReference<List<String>>()
            {
            });
            return values == null ? Collections.emptyList() : values;
        }
        catch (RuntimeException e)
        {
            throw new IllegalArgumentException("时间规则 JSON 数组解析失败", e);
        }
    }

    private static long intervalMinutes(Integer value, String unit)
    {
        if (value == null || value <= 0)
        {
            return 0;
        }
        if (UNIT_HOUR.equals(unit))
        {
            return value * 60L;
        }
        if (UNIT_DAY.equals(unit))
        {
            return value * 24L * 60L;
        }
        return UNIT_MINUTE.equals(unit) ? value : 0;
    }

    private static LocalTime parseTime(String hhmm)
    {
        String normalized = parseTimeText(hhmm);
        if (normalized == null)
        {
            return null;
        }
        String[] parts = normalized.split(":");
        return LocalTime.of(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
    }

    /**
     * 宽松时间解析：接受 "8:30"/"08:30"，返回 "HH:mm"，非法返回 null。
     */
    private static String parseTimeText(String raw)
    {
        if (!StringUtils.hasText(raw))
        {
            return null;
        }
        String[] parts = raw.trim().split(":");
        if (parts.length != 2)
        {
            return null;
        }
        try
        {
            int hour = Integer.parseInt(parts[0].trim());
            int minute = Integer.parseInt(parts[1].trim());
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59)
            {
                return null;
            }
            return String.format("%02d:%02d", hour, minute);
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }
}
