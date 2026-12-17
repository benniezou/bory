package com.bory.gad.canteen.meal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordLineQuery;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordLineReplaceRequest;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordLineRequest;
import com.bory.gad.canteen.meal.vo.CanteenMealRecordLineVO;

/** 就餐记录菜品明细服务（仅 NORMAL 记录可维护，明细合计须与主记录金额一致，写入留痕）。 */
public interface ICanteenMealRecordLineService {

    IPage<CanteenMealRecordLineVO> page(CanteenMealRecordLineQuery query);

    CanteenMealRecordLineVO detail(Long companyId, Long id);

    String add(Long companyId, Long mealRecordId, CanteenMealRecordLineRequest request, String rawKey);

    void update(Long companyId, Long id, CanteenMealRecordLineRequest request, String rawKey);

    int replace(CanteenMealRecordLineReplaceRequest request, String rawKey);
}
