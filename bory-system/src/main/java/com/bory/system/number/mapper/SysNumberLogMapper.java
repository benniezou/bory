package com.bory.system.number.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.system.number.domain.SysNumberLog;

/**
 * 统一业务编码生成日志 Mapper
 *
 * @author bory
 */
public interface SysNumberLogMapper extends BaseMapper<SysNumberLog>
{
    /**
     * 日志分页查询（支持规则标识/业务类型/业务编码/时间范围）
     */
    IPage<SysNumberLog> selectLogPage(Page<SysNumberLog> page, @Param("log") SysNumberLog log,
            @Param("beginTime") String beginTime, @Param("endTime") String endTime);

    /**
     * 生成量统计（按业务类型 + 规则标识聚合）
     */
    List<Map<String, Object>> selectStatistics(@Param("beginTime") String beginTime,
            @Param("endTime") String endTime);
}
