package com.bory.gad.resource.usage.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceActionRequest;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceFinishRequest;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceLinesRequest;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceQuery;
import com.bory.gad.resource.usage.dto.ResourceMaintenanceUpsertRequest;
import com.bory.gad.resource.usage.vo.ResourceMaintenanceVO;

/**
 * 办公资源维护任务服务。
 */
public interface IResourceMaintenanceService {

    IPage<ResourceMaintenanceVO> page(ResourceMaintenanceQuery query);

    ResourceMaintenanceVO detail(Long companyId, Long id);

    String create(ResourceMaintenanceUpsertRequest request, String rawKey);

    void update(Long id, ResourceMaintenanceUpsertRequest request, String rawKey);

    void replaceLines(Long companyId, Long id, ResourceMaintenanceLinesRequest request, String rawKey);

    void plan(Long companyId, Long id, String rawKey);

    void start(Long companyId, Long id, String rawKey);

    void finish(Long companyId, Long id, ResourceMaintenanceFinishRequest request, String rawKey);

    void accept(Long companyId, Long id, String rawKey);

    void cancel(Long companyId, Long id, ResourceMaintenanceActionRequest request, String rawKey);
}
