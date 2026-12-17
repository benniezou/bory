package com.bory.gad.canteen.meal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.meal.dto.CanteenMealReversalCreateRequest;
import com.bory.gad.canteen.meal.dto.CanteenMealReversalQuery;
import com.bory.gad.canteen.meal.vo.CanteenMealReversalVO;

/** 就餐消费冲销服务（编号规则 GAD_CANTEEN_MEAL_REVERSAL，冲销金额不超原就餐记录原始金额，确认即冲销）。 */
public interface ICanteenMealReversalService {

    IPage<CanteenMealReversalVO> page(CanteenMealReversalQuery query);

    CanteenMealReversalVO detail(Long companyId, Long id);

    String create(CanteenMealReversalCreateRequest request, String rawKey);
}
