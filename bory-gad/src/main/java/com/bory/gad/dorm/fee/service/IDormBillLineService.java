package com.bory.gad.dorm.fee.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.fee.dto.DormBillLineQuery;
import com.bory.gad.dorm.fee.dto.DormBillLineReplaceRequest;
import com.bory.gad.dorm.fee.dto.DormBillLineRequest;
import com.bory.gad.dorm.fee.vo.DormBillLineVO;

/** GAD-06 批次6D 宿舍费用账单明细服务（gad_dormitory_bill_line，仅 DRAFT 账单可维护且同步重算账单金额）。 */
public interface IDormBillLineService {

    IPage<DormBillLineVO> page(DormBillLineQuery query);

    DormBillLineVO detail(Long companyId, Long id);

    String add(DormBillLineRequest request, String rawKey);

    void update(Long id, DormBillLineRequest request, String rawKey);

    void delete(Long companyId, Long id, String rawKey);

    int replace(DormBillLineReplaceRequest request, String rawKey);
}
