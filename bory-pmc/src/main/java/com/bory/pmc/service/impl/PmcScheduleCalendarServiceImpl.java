package com.bory.pmc.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.pmc.domain.PmcScheduleCalendar;
import com.bory.pmc.domain.vo.PmcCalendarVO;
import com.bory.pmc.mapper.PmcScheduleCalendarMapper;
import com.bory.pmc.mapper.PmcScheduleSourceMapper;
import com.bory.pmc.service.IPmcScheduleCalendarService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PMC 工作日历服务实现
 * <p>
 * 铺日历口径：一次批量 = siteIds × [startDate, endDate] 的全矩阵，逐日一行（班次固定），
 * 按 uk_pmc_calendar(site_id, calendar_date, shift_code, del_flag) upsert（键名经 SHOW INDEX 实测确认）。
 * dayType 非 WORK 或 capacityQty=0 都表达「该日不排产」，排程引擎据此跳日推期。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Service
public class PmcScheduleCalendarServiceImpl implements IPmcScheduleCalendarService
{
    /** 合法日期类型（字典 erp_pmc_calendar_day_type） */
    private static final List<String> DAY_TYPES = List.of("WORK", "REST", "HOLIDAY");

    /** 默认班次（字典 erp_pmc_shift_code） */
    private static final String SHIFT_DAY = "DAY";

    /** 批量/查询区间上限（天），与负荷矩阵口径一致 */
    private static final int MAX_RANGE_DAYS = 366;

    /** IN / 批量写入分片大小 */
    private static final int CHUNK_SIZE = 500;

    @Autowired
    private PmcScheduleCalendarMapper calendarMapper;

    @Autowired
    private PmcScheduleSourceMapper sourceMapper;

    @Override
    public List<PmcCalendarVO> selectCalendarList(Long siteId, LocalDate startDate, LocalDate endDate)
    {
        if (startDate == null || endDate == null)
        {
            throw new ServiceException("查询起止日期不能为空");
        }
        validateRange(startDate, endDate);
        LambdaQueryWrapper<PmcScheduleCalendar> wrapper = new LambdaQueryWrapper<PmcScheduleCalendar>()
                .eq(siteId != null, PmcScheduleCalendar::getSiteId, siteId)
                .between(PmcScheduleCalendar::getCalendarDate, startDate, endDate)
                .orderByAsc(PmcScheduleCalendar::getCalendarDate)
                .orderByAsc(PmcScheduleCalendar::getSiteId)
                .orderByAsc(PmcScheduleCalendar::getShiftCode);
        return calendarMapper.selectList(wrapper).stream().map(PmcCalendarVO::of).collect(Collectors.toList());
    }

    @Override
    public PmcCalendarVO selectById(Long id)
    {
        return PmcCalendarVO.of(requireRow(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchSave(CalendarBatchRequest request, String operator)
    {
        if (request == null || request.getSiteIds() == null || request.getSiteIds().isEmpty())
        {
            throw new ServiceException("车间不能为空");
        }
        if (request.getStartDate() == null || request.getEndDate() == null)
        {
            throw new ServiceException("起止日期不能为空");
        }
        validateRange(request.getStartDate(), request.getEndDate());
        String dayType = StringUtils.hasText(request.getDayType()) ? request.getDayType().trim().toUpperCase() : "WORK";
        if (!DAY_TYPES.contains(dayType))
        {
            throw new ServiceException("日期类型只能是 WORK/REST/HOLIDAY");
        }
        String shiftCode = StringUtils.hasText(request.getShiftCode()) ? request.getShiftCode().trim().toUpperCase() : SHIFT_DAY;
        BigDecimal capacity = request.getCapacityQty() == null ? BigDecimal.ZERO : request.getCapacityQty();
        if (capacity.signum() < 0)
        {
            throw new ServiceException("标准产能不能为负数（0 表示该日不排产）");
        }
        capacity = capacity.setScale(6, RoundingMode.HALF_UP);

        List<Long> siteIds = request.getSiteIds().stream().filter(java.util.Objects::nonNull).distinct().toList();
        Map<Long, PmcCalendarVO.WorkshopOption> sites = loadSites(siteIds);

        List<PmcScheduleCalendar> rows = new ArrayList<>();
        for (Long siteId : siteIds)
        {
            PmcCalendarVO.WorkshopOption site = sites.get(siteId);
            if (site == null)
            {
                throw new ServiceException("车间不存在或已删除：" + siteId);
            }
            for (LocalDate d = request.getStartDate(); !d.isAfter(request.getEndDate()); d = d.plusDays(1))
            {
                PmcScheduleCalendar row = new PmcScheduleCalendar();
                row.setId(IdWorker.getId());
                row.setSiteId(siteId);
                row.setSiteCode(site.getSiteCode());
                row.setSiteName(site.getSiteName());
                row.setCalendarDate(d);
                row.setShiftCode(shiftCode);
                row.setDayType(dayType);
                row.setCapacityQty(capacity);
                row.setRemark(request.getRemark());
                row.setCreateBy(operator);
                row.setUpdateBy(operator);
                rows.add(row);
            }
        }
        int affected = 0;
        for (List<PmcScheduleCalendar> chunk : partition(rows, CHUNK_SIZE))
        {
            affected += calendarMapper.batchUpsert(chunk);
        }
        return affected;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCalendar(PmcScheduleCalendar calendar, String operator)
    {
        if (calendar == null || calendar.getId() == null)
        {
            throw new ServiceException("日历行ID不能为空");
        }
        PmcScheduleCalendar current = requireRow(calendar.getId());
        PmcScheduleCalendar entity = new PmcScheduleCalendar();
        entity.setId(current.getId());
        entity.setCalendarDate(calendar.getCalendarDate() != null ? calendar.getCalendarDate() : current.getCalendarDate());
        entity.setShiftCode(StringUtils.hasText(calendar.getShiftCode())
                ? calendar.getShiftCode().trim().toUpperCase() : current.getShiftCode());
        if (calendar.getDayType() != null)
        {
            String dayType = calendar.getDayType().trim().toUpperCase();
            if (!DAY_TYPES.contains(dayType))
            {
                throw new ServiceException("日期类型只能是 WORK/REST/HOLIDAY");
            }
            entity.setDayType(dayType);
        }
        if (calendar.getCapacityQty() != null)
        {
            if (calendar.getCapacityQty().signum() < 0)
            {
                throw new ServiceException("标准产能不能为负数（0 表示该日不排产）");
            }
            entity.setCapacityQty(calendar.getCapacityQty().setScale(6, RoundingMode.HALF_UP));
        }
        entity.setRemark(calendar.getRemark());
        // 站点可换行不改：siteId 沿用原行，快照随 site 表刷新
        entity.setSiteId(current.getSiteId());
        PmcCalendarVO.WorkshopOption site = loadSites(List.of(current.getSiteId())).get(current.getSiteId());
        if (site != null)
        {
            entity.setSiteCode(site.getSiteCode());
            entity.setSiteName(site.getSiteName());
        }
        entity.setUpdateBy(operator);
        try
        {
            calendarMapper.updateById(entity);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("该车间该日期班次已存在日历行，请调整日期或班次");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteByIds(Long[] ids, String operator)
    {
        if (ids == null || ids.length == 0)
        {
            throw new ServiceException("请选择要删除的日历行");
        }
        List<PmcScheduleCalendar> rows = calendarMapper.selectBatchIds(List.of(ids));
        if (rows.isEmpty())
        {
            throw new ServiceException("日历行不存在或已删除");
        }
        // 先物理清理同键历史删除行，否则「删除→重建→再删除」会撞 uk_pmc_calendar(del_flag='2')
        calendarMapper.purgeDeletedCalendarKeys(rows);
        return calendarMapper.deleteByIds(List.of(ids));
    }

    @Override
    public List<PmcCalendarVO.WorkshopOption> selectWorkshops()
    {
        return sourceMapper.selectProductionSites();
    }

    /** 按ID批量取站点快照（分片 500） */
    private Map<Long, PmcCalendarVO.WorkshopOption> loadSites(List<Long> siteIds)
    {
        List<PmcCalendarVO.WorkshopOption> all = new ArrayList<>();
        for (List<Long> chunk : partition(siteIds, CHUNK_SIZE))
        {
            all.addAll(sourceMapper.selectSitesByIds(chunk));
        }
        return all.stream().collect(Collectors.toMap(PmcCalendarVO.WorkshopOption::getSiteId, Function.identity(), (a, b) -> a));
    }

    private PmcScheduleCalendar requireRow(Long id)
    {
        PmcScheduleCalendar row = id == null ? null : calendarMapper.selectById(id);
        if (row == null)
        {
            throw new ServiceException("日历行不存在或已删除");
        }
        return row;
    }

    private void validateRange(LocalDate startDate, LocalDate endDate)
    {
        if (startDate.isAfter(endDate))
        {
            throw new ServiceException("起始日期不能晚于结束日期");
        }
        if (ChronoUnit.DAYS.between(startDate, endDate) + 1 > MAX_RANGE_DAYS)
        {
            throw new ServiceException("日期区间不能超过 " + MAX_RANGE_DAYS + " 天");
        }
    }

    private static <T> List<List<T>> partition(List<T> list, int size)
    {
        List<List<T>> parts = new ArrayList<>();
        for (int i = 0; i < list.size(); i += size)
        {
            parts.add(list.subList(i, Math.min(i + size, list.size())));
        }
        return parts;
    }
}
