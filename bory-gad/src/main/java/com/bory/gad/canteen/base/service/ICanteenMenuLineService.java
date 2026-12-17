package com.bory.gad.canteen.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.base.dto.CanteenMenuLineQuery;
import com.bory.gad.canteen.base.dto.CanteenMenuLineUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.vo.CanteenMenuLineVO;

/** 员工餐厅菜单明细服务（仅草稿菜单可维护）。 */
public interface ICanteenMenuLineService {

    IPage<CanteenMenuLineVO> page(CanteenMenuLineQuery query);

    CanteenMenuLineVO detail(Long companyId, Long id);

    String create(CanteenMenuLineUpsertRequest request, String rawKey);

    void update(CanteenMenuLineUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, CanteenStatusRequest request, String rawKey);
}
