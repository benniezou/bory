package com.bory.gad.canteen.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenDishQuery;
import com.bory.gad.canteen.base.dto.CanteenDishUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.vo.CanteenDishVO;

/** 员工餐厅菜品档案服务。 */
public interface ICanteenDishService {

    IPage<CanteenDishVO> page(CanteenDishQuery query);

    CanteenDishVO detail(Long companyId, Long id);

    String create(CanteenDishUpsertRequest request, String rawKey);

    void update(CanteenDishUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey);
}
