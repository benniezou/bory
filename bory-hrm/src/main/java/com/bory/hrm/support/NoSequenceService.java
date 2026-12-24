package com.bory.hrm.support;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.EmployeeNoSequence;
import com.bory.hrm.person.mapper.EmployeeNoSequenceMapper;

/**
 * 分类工号序列取号服务（按 number_type + number_period 唯一）。
 * <p>
 * 员工类别工号：正式工无前缀、劳务工 L、合约工 H、宝妈 X，编号规则为
 * 「类别前缀 + yyyyMM + 3 位月流水」，流水按类别按月重置（如 202612001、L202612001）。
 * 用工关系编号 EMPLOYMENT 保持 EM + 6 位流水、不分期（number_period 为空串）。
 * 取号在同一事务内 SELECT ... FOR UPDATE 锁行 → current_value+1 → bumpValue，按序列行串行；
 * 首次取号行不存在时 INSERT IGNORE 惰性建行（唯一键兜底并发），随后二次加锁重读。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class NoSequenceService
{
    private static final String EMPLOYMENT_TYPE = "EMPLOYMENT";

    private static final String EMPLOYMENT_PREFIX = "EM";

    private static final String NO_PERIOD = "";

    /** 员工类别默认流水宽度：3 位月流水 */
    private static final int EMPLOYEE_WIDTH = 3;

    /** 用工关系默认流水宽度：6 位流水 */
    private static final int EMPLOYMENT_WIDTH = 6;

    private static final DateTimeFormatter PERIOD_FORMATTER = DateTimeFormatter.ofPattern("yyyyMM");

    private final EmployeeNoSequenceMapper sequenceMapper;

    public NoSequenceService(EmployeeNoSequenceMapper sequenceMapper)
    {
        this.sequenceMapper = sequenceMapper;
    }

    /**
     * 取下一个工号（如 202612042、L202612001、EM000001），并推进对应序列当前值。
     *
     * @param numberType EMPLOYEE/LABOR/CONTRACT/MOM/EMPLOYMENT
     * @return 类别前缀（正式工为空）+ yyyyMM + 补零流水；EMPLOYMENT 为 EM + 补零流水
     */
    @Transactional(rollbackFor = Exception.class)
    public String nextNo(String numberType)
    {
        return nextNoAt(numberType, YearMonth.now());
    }

    /**
     * 指定月份取号（同一事务语义；包级可见供单测固定年月，业务统一走 {@link #nextNo(String)}）。
     */
    String nextNoAt(String numberType, YearMonth period)
    {
        String defaultPrefix;
        String numberPeriod;
        int defaultWidth;
        if (EMPLOYMENT_TYPE.equals(numberType))
        {
            defaultPrefix = EMPLOYMENT_PREFIX;
            numberPeriod = NO_PERIOD;
            defaultWidth = EMPLOYMENT_WIDTH;
        }
        else
        {
            EmployeeCategory category = EmployeeCategory.fromCode(numberType);
            if (category == null)
            {
                throw new ServiceException("非法工号类型: " + numberType);
            }
            if (period == null)
            {
                throw new ServiceException("工号流水期间不能为空");
            }
            defaultPrefix = category.getPrefix();
            numberPeriod = period.format(PERIOD_FORMATTER);
            defaultWidth = EMPLOYEE_WIDTH;
        }
        EmployeeNoSequence row = sequenceMapper.lockByTypeAndPeriod(numberType, numberPeriod);
        if (row == null)
        {
            // 惰性建行（并发首建由唯一键 + INSERT IGNORE 兜底），随后二次加锁读取
            sequenceMapper.insertDefault(IdWorker.getId(), numberType, numberPeriod, defaultPrefix, defaultWidth);
            row = sequenceMapper.lockByTypeAndPeriod(numberType, numberPeriod);
            if (row == null)
            {
                throw new ServiceException("工号序列初始化失败: " + numberType + "/" + numberPeriod);
            }
        }
        // 行锁内推进必然命中 1 行；否则说明锁读与推进之间序列行被删/被改，宁可失败也不发旧号
        if (sequenceMapper.bumpValue(numberType, numberPeriod) != 1)
        {
            throw new ServiceException("工号序列推进失败: " + numberType + "/" + numberPeriod);
        }
        long next = (row.getCurrentValue() == null ? 0L : row.getCurrentValue()) + 1;
        int width = row.getNumberWidth() == null ? defaultWidth : row.getNumberWidth();
        String prefix = row.getNumberPrefix() == null ? "" : row.getNumberPrefix();
        String serial = String.format("%0" + width + "d", next);
        return prefix + (numberPeriod.isEmpty() ? "" : numberPeriod) + serial;
    }
}
