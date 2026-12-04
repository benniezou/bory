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
import com.bory.system.number.domain.SysNumberLog;
import com.bory.system.number.mapper.SysNumberLogMapper;
import com.bory.system.number.service.ISysNumberLogService;

/**
 * 统一业务编码生成日志 服务实现
 *
 * @author bory
 */
@Service
public class SysNumberLogServiceImpl implements ISysNumberLogService
{
    @Autowired
    private SysNumberLogMapper numberLogMapper;

    /**
     * {@inheritDoc}
     */
    @Override
    public IPage<SysNumberLog> selectLogPage(Page<SysNumberLog> page, SysNumberLog log, String beginTime, String endTime)
    {
        page.setRecords(numberLogMapper.selectLogPage(page, log, beginTime, endTime).getRecords());
        return page;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public SysNumberLog selectLogById(Long id)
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
    public List<SysNumberLog> selectByBusiness(String businessType, Long businessId)
    {
        if (StringUtils.isBlank(businessType) || businessId == null)
        {
            throw new ServiceException("业务类型与业务ID不能为空");
        }
        LambdaQueryWrapper<SysNumberLog> query = new LambdaQueryWrapper<>();
        query.eq(SysNumberLog::getBusinessType, businessType.trim())
                .eq(SysNumberLog::getBusinessId, businessId)
                .orderByDesc(SysNumberLog::getGmtCreate);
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
