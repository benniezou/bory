package com.bory.system.number.service;

import java.util.List;
import java.util.Map;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.system.number.domain.SysNumberLog;

/**
 * 统一业务编码生成日志 服务
 *
 * @author bory
 */
public interface ISysNumberLogService
{
    /**
     * 日志分页（支持规则标识/业务类型/业务编码/时间范围）
     */
    IPage<SysNumberLog> selectLogPage(Page<SysNumberLog> page, SysNumberLog log, String beginTime, String endTime);

    /**
     * 按主键查日志
     */
    SysNumberLog selectLogById(Long id);

    /**
     * 按业务类型 + 业务ID 查编码历史
     */
    List<SysNumberLog> selectByBusiness(String businessType, Long businessId);

    /**
     * 生成量统计（按业务类型 + 规则标识聚合）
     */
    List<Map<String, Object>> selectStatistics(String beginTime, String endTime);
}
