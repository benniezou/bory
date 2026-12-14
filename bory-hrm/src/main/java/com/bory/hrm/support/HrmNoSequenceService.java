package com.bory.hrm.support;

import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bory.common.exception.ServiceException;
import com.bory.hrm.person.domain.HrEmployeeNoSequence;
import com.bory.hrm.person.mapper.HrEmployeeNoSequenceMapper;

/**
 * 分类工号序列取号服务（spec §4.3）。
 * <p>
 * 三类工号：EMPLOYEE→E、LABOR→L、EMPLOYMENT→EM。取号在同一事务内
 * SELECT ... FOR UPDATE 锁行 → current_value+1 → bumpValue，按行串行；
 * 首次取号行不存在时 INSERT IGNORE 惰性建行（唯一键兜底并发），随后二次加锁重读。
 * 供员工建档（Task 6）与用工关系编号（Task 8）消费。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Service
public class HrmNoSequenceService
{
    /** 工号类型 → 默认前缀；同时充当类型白名单 */
    private static final Map<String, String> DEFAULT_PREFIX = Map.of(
            "EMPLOYEE", "E", "LABOR", "L", "EMPLOYMENT", "EM");

    /** 默认流水宽度（与 DDL number_width 默认值一致） */
    private static final int DEFAULT_WIDTH = 6;

    private final HrEmployeeNoSequenceMapper sequenceMapper;

    private final HrmCompanyContext companyContext;

    public HrmNoSequenceService(HrEmployeeNoSequenceMapper sequenceMapper, HrmCompanyContext companyContext)
    {
        this.sequenceMapper = sequenceMapper;
        this.companyContext = companyContext;
    }

    /**
     * 取下一个工号（如 E000042），并推进序列当前值。
     *
     * @param numberType EMPLOYEE/LABOR/EMPLOYMENT
     * @return 前缀 + 补零流水号
     */
    @Transactional(rollbackFor = Exception.class)
    public String nextNo(String numberType)
    {
        String defaultPrefix = numberType == null ? null : DEFAULT_PREFIX.get(numberType);
        if (defaultPrefix == null)
        {
            throw new ServiceException("非法工号类型: " + numberType);
        }
        Long companyId = companyContext.getCompanyId();
        HrEmployeeNoSequence row = sequenceMapper.lockByCompanyAndType(companyId, numberType);
        if (row == null)
        {
            // 惰性建行（并发首建由唯一键 + INSERT IGNORE 兜底），随后二次加锁读取
            sequenceMapper.insertDefault(IdWorker.getId(), companyId, numberType, defaultPrefix);
            row = sequenceMapper.lockByCompanyAndType(companyId, numberType);
            if (row == null)
            {
                throw new ServiceException("工号序列初始化失败: " + numberType);
            }
        }
        // 行锁内推进必然命中 1 行；否则说明锁读与推进之间序列行被删/被改，宁可失败也不发旧号
        if (sequenceMapper.bumpValue(companyId, numberType) != 1)
        {
            throw new ServiceException("工号序列推进失败: " + numberType);
        }
        long next = (row.getCurrentValue() == null ? 0L : row.getCurrentValue()) + 1;
        int width = row.getNumberWidth() == null ? DEFAULT_WIDTH : row.getNumberWidth();
        return row.getNumberPrefix() + String.format("%0" + width + "d", next);
    }
}
