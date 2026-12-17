package com.bory.gad.canteen.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenDishCategoryQuery;
import com.bory.gad.canteen.base.dto.CanteenDishCategoryUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.vo.CanteenDishCategoryVO;

/** 员工餐厅菜品分类服务（层级树、路径由服务端生成）。 */
public interface ICanteenDishCategoryService {

    IPage<CanteenDishCategoryVO> page(CanteenDishCategoryQuery query);

    CanteenDishCategoryVO detail(Long companyId, Long id);

    String create(CanteenDishCategoryUpsertRequest request, String rawKey);

    void update(CanteenDishCategoryUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey);
}
