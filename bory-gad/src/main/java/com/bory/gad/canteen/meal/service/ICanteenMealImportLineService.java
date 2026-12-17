package com.bory.gad.canteen.meal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.meal.dto.CanteenMealImportLineQuery;
import com.bory.gad.canteen.meal.dto.CanteenMealImportLineUpsertRequest;
import com.bory.gad.canteen.meal.vo.CanteenMealImportLineVO;

/** 就餐导入明细服务（仅 UPLOADED 批次可维护，line_no 批次内唯一，idempotency_key 全局唯一幂等）。 */
public interface ICanteenMealImportLineService {

    IPage<CanteenMealImportLineVO> page(CanteenMealImportLineQuery query);

    CanteenMealImportLineVO detail(Long companyId, Long id);

    String add(CanteenMealImportLineUpsertRequest request, String rawKey);

    void update(CanteenMealImportLineUpsertRequest request, String rawKey);
}
