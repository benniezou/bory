package com.bory.gad.resource.allocation.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.allocation.dto.ResourceRecoveryActionRequest;
import com.bory.gad.resource.allocation.dto.ResourceRecoveryQuery;
import com.bory.gad.resource.allocation.dto.ResourceRecoveryUpsertRequest;
import com.bory.gad.resource.allocation.vo.ResourceRecoveryVO;

/** 办公资源回收记录服务（gad_resource_recovery）。 */
public interface IResourceRecoveryService {

    IPage<ResourceRecoveryVO> page(ResourceRecoveryQuery query);

    ResourceRecoveryVO detail( Long id);

    String create(ResourceRecoveryUpsertRequest request, String rawKey);

    void update(Long id, ResourceRecoveryUpsertRequest request, String rawKey);

    void submit( Long id, String rawKey);

    void confirm( Long id, String rawKey);

    void reject( Long id, ResourceRecoveryActionRequest request, String rawKey);

    void cancel( Long id, ResourceRecoveryActionRequest request, String rawKey);
}
