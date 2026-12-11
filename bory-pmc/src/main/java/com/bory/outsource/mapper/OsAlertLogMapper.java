package com.bory.outsource.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.OsAlertLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 委外异常与预警日志表 Mapper，对应数据库表 os_alert_log。
 * <p>自定义 SQL 只承载行锁 / 幂等 / 单表聚合；其余查询走 BaseMapper + LambdaQueryWrapper。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface OsAlertLogMapper extends BaseMapper<OsAlertLog>
{
    /**
     * 按预警幂等键查询，不存在返回 null。
     */
    OsAlertLog selectByAlertKey(@Param("alertKey") String alertKey);

    /**
     * 按预警幂等键锁定行（当前读），用于唯一键冲突后的重查，绕过 RR 快照。
     */
    OsAlertLog selectByAlertKeyForUpdate(@Param("alertKey") String alertKey);

    /**
     * 按主键锁定预警行，不存在返回 null。
     */
    OsAlertLog selectByIdForUpdate(@Param("id") Long id);

    /**
     * 查询某类未处理预警，用于自动消警。
     */
    List<OsAlertLog> selectActiveByType(@Param("alertType") String alertType);
}
