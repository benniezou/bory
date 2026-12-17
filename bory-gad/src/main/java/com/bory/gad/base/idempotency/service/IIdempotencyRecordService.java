package com.bory.gad.base.idempotency.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.base.idempotency.dto.IdempotencyAcquireRequest;
import com.bory.gad.base.idempotency.dto.IdempotencyCompleteRequest;
import com.bory.gad.base.idempotency.dto.IdempotencyFailRequest;
import com.bory.gad.base.idempotency.dto.IdempotencyRecordQuery;
import com.bory.gad.base.idempotency.vo.IdempotencyAcquireVO;
import com.bory.gad.base.idempotency.vo.IdempotencyRecordVO;

/** GAD 公共业务幂等控制服务：占用 / 完成 / 失败 状态推进与查询。 */
public interface IIdempotencyRecordService {

    IPage<IdempotencyRecordVO> page(IdempotencyRecordQuery query);

    IdempotencyRecordVO detail(Long companyId, Long id);

    IdempotencyAcquireVO acquire(IdempotencyAcquireRequest request);

    IdempotencyRecordVO complete(IdempotencyCompleteRequest request);

    IdempotencyRecordVO fail(IdempotencyFailRequest request);
}
