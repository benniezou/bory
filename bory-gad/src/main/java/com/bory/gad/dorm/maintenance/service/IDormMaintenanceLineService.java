package com.bory.gad.dorm.maintenance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceLineQuery;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceLineReplaceRequest;
import com.bory.gad.dorm.maintenance.dto.DormMaintenanceLineRequest;
import com.bory.gad.dorm.maintenance.vo.DormMaintenanceLineVO;

/** 宿舍维修费用明细服务。 */
public interface IDormMaintenanceLineService {

    IPage<DormMaintenanceLineVO> page(DormMaintenanceLineQuery query);

    DormMaintenanceLineVO detail(Long companyId, Long id);

    String add(DormMaintenanceLineRequest request, String rawKey);

    void update(Long id, DormMaintenanceLineRequest request, String rawKey);

    void delete(Long companyId, Long id, String rawKey);

    int replace(DormMaintenanceLineReplaceRequest request, String rawKey);
}
