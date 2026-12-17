package com.bory.gad.resource.usage.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.usage.dto.ResourceExceptionAssignRequest;
import com.bory.gad.resource.usage.dto.ResourceExceptionQuery;
import com.bory.gad.resource.usage.dto.ResourceExceptionResolveRequest;
import com.bory.gad.resource.usage.dto.ResourceExceptionUpsertRequest;
import com.bory.gad.resource.usage.vo.ResourceExceptionVO;

/**
 * 办公资源异常记录服务。
 */
public interface IResourceExceptionService {

    IPage<ResourceExceptionVO> page(ResourceExceptionQuery query);

    ResourceExceptionVO detail(Long companyId, Long id);

    String create(ResourceExceptionUpsertRequest request, String rawKey);

    void update(Long id, ResourceExceptionUpsertRequest request, String rawKey);

    void assign(Long companyId, Long id, ResourceExceptionAssignRequest request, String rawKey);

    void process(Long companyId, Long id, String rawKey);

    void resolve(Long companyId, Long id, ResourceExceptionResolveRequest request, String rawKey);

    void verify(Long companyId, Long id, String rawKey);
}
