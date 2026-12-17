package com.bory.gad.canteen.meal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordQuery;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordUpsertRequest;
import com.bory.gad.canteen.meal.vo.CanteenMealRecordVO;

/** 员工就餐记录服务（编号由规则 GAD_CANTEEN_MEAL_RECORD 生成，防重复消费，补贴自动计算，禁止物理删除）。 */
public interface ICanteenMealRecordService {

    IPage<CanteenMealRecordVO> page(CanteenMealRecordQuery query);

    CanteenMealRecordVO detail(Long companyId, Long id);

    String create(CanteenMealRecordUpsertRequest request, String rawKey);

    void update(CanteenMealRecordUpsertRequest request, String rawKey);

    void voidRecord(Long companyId, Long id, CanteenActionRequest request, String rawKey);
}
