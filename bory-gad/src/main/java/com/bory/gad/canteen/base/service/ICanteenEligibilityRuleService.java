package com.bory.gad.canteen.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenEligibilityRuleQuery;
import com.bory.gad.canteen.base.dto.CanteenEligibilityRuleUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.vo.CanteenEligibilityRuleVO;

/** 员工就餐资格规则服务。 */
public interface ICanteenEligibilityRuleService {

    IPage<CanteenEligibilityRuleVO> page(CanteenEligibilityRuleQuery query);

    CanteenEligibilityRuleVO detail(Long companyId, Long id);

    String create(CanteenEligibilityRuleUpsertRequest request, String rawKey);

    void update(CanteenEligibilityRuleUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey);
}
