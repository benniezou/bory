package com.bory.sop.mapper;

import java.util.Date;
import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.sop.domain.SopReadAck;

/**
 * sop_read_ack Mapper（永不删除只置过期，G08）。
 */
public interface SopReadAckMapper extends BaseMapper<SopReadAck>
{
    /**
     * T3 分批过期：UPDATE ... WHERE ack_status IN (PENDING,ACKED) LIMIT #{limit}。
     * 绝不放进发布事务（G08 裁定）。
     */
    int expireBatch(@Param("versionId") Long versionId, @Param("reason") String reason,
            @Param("now") Date now, @Param("limit") int limit);

    /**
     * 兜底扫描：存在 PENDING/ACKED 签收、但版本已 SUPERSEDED/SUSPENDED/RETIRED 的版本 ID。
     */
    List<Long> selectVersionsNeedingAckExpire(@Param("limit") int limit);
}
