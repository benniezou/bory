package com.bory.sop.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.sop.domain.SopReadAck;

/**
 * 版本签收服务（§3.1.12，四表分离之签收层）：永不删除只置过期。
 */
public interface ISopAckService
{
    /** 员工签收当前版本（幂等：已 ACKED 直接返回）。 */
    Long ack(Long versionId, String channel, Long employeeId);

    IPage<SopReadAck> page(SopReadAck query, int pageNum, int pageSize);
}
