package com.bory.gad.dorm.base.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.base.dto.DormRoomQuery;
import com.bory.gad.dorm.base.dto.DormRoomStatusRequest;
import com.bory.gad.dorm.base.dto.DormRoomUpsertRequest;
import com.bory.gad.dorm.base.vo.DormRoomVO;

/** 宿舍房间档案服务（入住人数与 FULL 状态由后续入住业务维护，本服务不接收这两个字段写入）。 */
public interface IDormRoomService {

    IPage<DormRoomVO> page(DormRoomQuery query);

    DormRoomVO detail(Long companyId, Long id);

    String create(DormRoomUpsertRequest request, String rawKey);

    void update(DormRoomUpsertRequest request, String rawKey);

    void changeStatus(Long companyId, Long id, DormRoomStatusRequest request, String rawKey);
}
