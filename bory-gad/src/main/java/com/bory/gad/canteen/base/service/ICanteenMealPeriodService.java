package com.bory.gad.canteen.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenMealPeriodQuery;
import com.bory.gad.canteen.base.dto.CanteenMealPeriodUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.vo.CanteenMealPeriodVO;

/** 员工餐厅餐次定义服务。 */
public interface ICanteenMealPeriodService {

    IPage<CanteenMealPeriodVO> page(CanteenMealPeriodQuery query);

    CanteenMealPeriodVO detail(Long companyId, Long id);

    String create(CanteenMealPeriodUpsertRequest request, String rawKey);

    void update(CanteenMealPeriodUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey);
}
