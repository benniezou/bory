package com.bory.sop.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.sop.domain.SopReadRecord;

/**
 * sop_read_record Mapper（日聚合 UPSERT，防写放大）。
 */
public interface SopReadRecordMapper extends BaseMapper<SopReadRecord>
{
    /**
     * 按 uk(employee_id, sop_version_id, read_date) UPSERT：
     * 命中则 view_count+1、last_view_at 更新，未命中插入首行。
     */
    int upsertDaily(SopReadRecord record);
}
