package com.bory.gad.canteen.meal.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.meal.dto.CanteenMealImportBatchCreateRequest;
import com.bory.gad.canteen.meal.dto.CanteenMealImportBatchQuery;
import com.bory.gad.canteen.meal.vo.CanteenMealImportBatchVO;

/**
 * 就餐导入批次服务（编号规则 GAD_CANTEEN_MEAL_IMPORT）。
 *
 * <p>状态矩阵：UPLOADED→PRECHECKED→CONFIRMED→PROCESSING→COMPLETED/FAILED，
 * UPLOADED/PRECHECKED→CANCELLED；确认人不得为上传人。
 */
public interface ICanteenMealImportBatchService {

    IPage<CanteenMealImportBatchVO> page(CanteenMealImportBatchQuery query);

    CanteenMealImportBatchVO detail(Long companyId, Long id);

    String create(CanteenMealImportBatchCreateRequest request, String rawKey);

    void precheck(Long companyId, Long id, CanteenActionRequest request, String rawKey);

    void confirm(Long companyId, Long id, CanteenActionRequest request, String rawKey);

    void process(Long companyId, Long id, CanteenActionRequest request, String rawKey);

    void cancel(Long companyId, Long id, CanteenActionRequest request, String rawKey);
}
