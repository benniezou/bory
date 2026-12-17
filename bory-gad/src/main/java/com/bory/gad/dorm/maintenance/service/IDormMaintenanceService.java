package com.bory.gad.dorm.maintenance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceActionRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceAssignRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceCompleteRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceQuery;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceStartRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceUpsertRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceVerifyRequest;
import com.bory.gad.dorm.maintenance.vo.DormMaintenanceVO;

/** 宿舍维修申请服务。 */
public interface IDormMaintenanceService {

    IPage<DormMaintenanceVO> page(DormMaintenanceQuery query);

    DormMaintenanceVO detail(Long companyId, Long id);

    String create(DormMaintenanceUpsertRequest request, String rawKey);

    void update(Long id, DormMaintenanceUpsertRequest request, String rawKey);

    void assign(Long companyId, Long id, DormMaintenanceAssignRequest request, String rawKey);

    void start(Long companyId, Long id, DormMaintenanceStartRequest request, String rawKey);

    void complete(Long companyId, Long id, DormMaintenanceCompleteRequest request, String rawKey);

    void verify(Long companyId, Long id, DormMaintenanceVerifyRequest request, String rawKey);

    void cancel(Long companyId, Long id, DormMaintenanceActionRequest request, String rawKey);
}
