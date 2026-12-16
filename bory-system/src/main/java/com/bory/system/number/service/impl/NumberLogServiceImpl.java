package com.bory.system.number.service.impl;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.system.number.domain.NumberLog;
import com.bory.system.number.mapper.NumberLogMapper;
import com.bory.system.number.service.INumberLogService;

/**
 * 统一业务编码生成日志 服务实现
 *
 * @author bory
 */
@Service
public class NumberLogServiceImpl implements INumberLogService
{
    @Autowired
    private NumberLogMapper numberLogMapper;

    /**
     * {@inheritDoc}
     */
    @Override
    public IPage<NumberLog> selectLogPage(Page<NumberLog> page, NumberLog log, String beginTime, String endTime)
    {
        page.setRecords(numberLogMapper.selectLogPage(page, log, beginTime, endTime).getRecords());
        return page;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public NumberLog selectLogById(Long id)
    {
        if (id == null)
        {
            throw new ServiceException("日志主键不能为空");
        }
        return numberLogMapper.selectById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<NumberLog> selectByBusiness(String businessType, Long businessId)
    {
        if (StringUtils.isBlank(businessType) || businessId == null)
        {
            throw new ServiceException("业务类型与业务ID不能为空");
        }
        LambdaQueryWrapper<NumberLog> query = new LambdaQueryWrapper<>();
        query.eq(NumberLog::getBusinessType, businessType.trim())
                .eq(NumberLog::getBusinessId, businessId)
                .orderByDesc(NumberLog::getGmtCreate);
        return numberLogMapper.selectList(query);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Map<String, Object>> selectStatistics(String beginTime, String endTime)
    {
        return numberLogMapper.selectStatistics(beginTime, endTime);
    }
}
