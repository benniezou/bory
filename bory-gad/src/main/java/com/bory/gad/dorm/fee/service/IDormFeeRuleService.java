package com.bory.gad.dorm.fee.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.fee.dto.DormFeeRuleQuery;
import com.bory.gad.dorm.fee.dto.DormFeeRuleStatusRequest;
import com.bory.gad.dorm.fee.dto.DormFeeRuleUpsertRequest;
import com.bory.gad.dorm.fee.vo.DormFeeRuleVO;

/** GAD-06 批次6D 宿舍收费标准服务（gad_dormitory_fee_rule）。 */
public interface IDormFeeRuleService {

    IPage<DormFeeRuleVO> page(DormFeeRuleQuery query);

    DormFeeRuleVO detail(Long companyId, Long id);

    String create(DormFeeRuleUpsertRequest request, String rawKey);

    void update(Long id, DormFeeRuleUpsertRequest request, String rawKey);

    /** 状态流转：DRAFT→ACTIVE、ACTIVE→INACTIVE、INACTIVE→ACTIVE（同状态拒绝）。 */
    void changeStatus(Long companyId, Long id, DormFeeRuleStatusRequest request, String rawKey);
}
