package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.visitor.dto.CheckoutOverdueVerifyRequest;
import com.bory.gad.visitor.dto.CheckoutQuery;
import com.bory.gad.visitor.dto.CheckoutRequest;
import com.bory.gad.visitor.vo.CheckoutVO;
import com.bory.gad.visitor.vo.PendingOverdueVO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 访客离厂登记（GAD-05 05.10）。
 *
 * <p>{@link #autoCheckoutByExit} 供入访/通行切片在出口刷证事件中调用：
 * 不抛业务异常，状态不允许时返回 null，已有离厂记录时返回既有 ID（幂等）。
 */
public interface VisitorCheckoutService {

    IPage<CheckoutVO> page(CheckoutQuery query);

    CheckoutVO detail(Long companyId, Long id);

    /** 超时 2 小时以上仍未离厂且无离厂记录的到访登记。 */
    List<PendingOverdueVO> pendingOverdue(Long companyId);

    Long create(CheckoutRequest request, String idempotencyKey);

    Long overdueVerify(CheckoutOverdueVerifyRequest request);

    /**
     * 出口刷证自动离厂（设备来源）。
     *
     * @return 离厂登记ID；checkin 不存在或状态不允许时返回 null
     */
    Long autoCheckoutByExit(Long companyId, Long checkinId, Long gateLocationId, LocalDateTime exitAt,
                            OperatorContext operator);
}
