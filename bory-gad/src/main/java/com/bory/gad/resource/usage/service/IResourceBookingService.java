package com.bory.gad.resource.usage.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.usage.dto.ResourceBookingActionRequest;
import com.bory.gad.resource.usage.dto.ResourceBookingQuery;
import com.bory.gad.resource.usage.dto.ResourceBookingUpsertRequest;
import com.bory.gad.resource.usage.vo.ResourceBookingVO;

/**
 * 共享资源预约服务。
 */
public interface IResourceBookingService {

    IPage<ResourceBookingVO> page(ResourceBookingQuery query);

    ResourceBookingVO detail(Long companyId, Long id);

    String create(ResourceBookingUpsertRequest request, String rawKey);

    void update(Long id, ResourceBookingUpsertRequest request, String rawKey);

    void submit(Long companyId, Long id, String rawKey);

    void confirm(Long companyId, Long id, String rawKey);

    void reject(Long companyId, Long id, ResourceBookingActionRequest request, String rawKey);

    void checkin(Long companyId, Long id, String rawKey);

    void checkout(Long companyId, Long id, String rawKey);

    void cancel(Long companyId, Long id, ResourceBookingActionRequest request, String rawKey);

    void noshow(Long companyId, Long id, String rawKey);
}
