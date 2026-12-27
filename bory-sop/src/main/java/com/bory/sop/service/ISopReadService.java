package com.bory.sop.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.sop.domain.SopReadRecord;
import com.bory.sop.domain.dto.SopViewRequest;

/**
 * 查看事实服务（§3.1.11，铁律三四表分离之查看层）：日聚合、身份服务端解析（W04）。
 */
public interface ISopReadService
{
    /** 上报一次查看（焦点切换不等于签收、按日聚合不逐次写）。employee_id 取登录身份，不接受入参。 */
    Long recordView(SopViewRequest request, Long employeeId);

    IPage<SopReadRecord> page(SopReadRecord query, int pageNum, int pageSize);
}
