package com.bory.gad.canteen.meal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.meal.dto.CanteenSubsidyRuleQuery;
import com.bory.gad.canteen.meal.dto.CanteenSubsidyRuleUpsertRequest;
import com.bory.gad.canteen.meal.vo.CanteenSubsidyRuleVO;

/** 餐饮补贴标准服务（仅 DRAFT 可编辑，DRAFT→ACTIVE/INACTIVE，ACTIVE↔INACTIVE）。 */
public interface ICanteenSubsidyRuleService {

    IPage<CanteenSubsidyRuleVO> page(CanteenSubsidyRuleQuery query);

    CanteenSubsidyRuleVO detail(Long companyId, Long id);

    String create(CanteenSubsidyRuleUpsertRequest request, String rawKey);

    void update(CanteenSubsidyRuleUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey);
}
