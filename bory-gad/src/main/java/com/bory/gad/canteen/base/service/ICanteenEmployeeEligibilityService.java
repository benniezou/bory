package com.bory.gad.canteen.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenEmployeeEligibilityQuery;
import com.bory.gad.canteen.base.dto.CanteenEmployeeEligibilityUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.vo.CanteenEmployeeEligibilityVO;

/** 员工就餐资格记录服务（保留历史，不覆盖；确认人不得为录入人）。 */
public interface ICanteenEmployeeEligibilityService {

    IPage<CanteenEmployeeEligibilityVO> page(CanteenEmployeeEligibilityQuery query);

    CanteenEmployeeEligibilityVO detail(Long companyId, Long id);

    String create(CanteenEmployeeEligibilityUpsertRequest request, String rawKey);

    void update(CanteenEmployeeEligibilityUpsertRequest request, String rawKey);

    void confirm(Long companyId, Long id, CanteenActionRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey);
}
