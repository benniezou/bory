package com.bory.sop.service;

import com.bory.sop.domain.dto.SopPublishRequest;
import com.bory.sop.domain.vo.SopPublishResultVO;

/**
 * 发布服务（§6.1 T1，单事务 sop_master 行锁 10 步）。
 */
public interface ISopReleaseService
{
    /**
     * 正式发布：行锁→状态/审核校验→I2 区间求交→canonical 快照→sop_release uk 幂等→
     * EFFECTIVE/SCHEDULED 判定→旧版 SUPERSEDED→指针→事件（签收过期异步，绝不进本事务）。
     */
    SopPublishResultVO publish(Long versionId, SopPublishRequest request, Long operatorId);
}
