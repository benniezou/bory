package com.bory.gad.canteen.meal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.meal.dto.CanteenEmployeeSubsidyQuery;
import com.bory.gad.canteen.meal.dto.CanteenEmployeeSubsidyUpsertRequest;
import com.bory.gad.canteen.meal.vo.CanteenEmployeeSubsidyVO;

/** 员工餐饮补贴资格服务（ACTIVE↔SUSPENDED，ACTIVE/SUSPENDED→EXPIRED/REVOKED，终态不可变）。 */
public interface ICanteenEmployeeSubsidyService {

    IPage<CanteenEmployeeSubsidyVO> page(CanteenEmployeeSubsidyQuery query);

    CanteenEmployeeSubsidyVO detail(Long companyId, Long id);

    String create(CanteenEmployeeSubsidyUpsertRequest request, String rawKey);

    void update(CanteenEmployeeSubsidyUpsertRequest request, String rawKey);

    void confirm(Long companyId, Long id, CanteenActionRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey);
}
