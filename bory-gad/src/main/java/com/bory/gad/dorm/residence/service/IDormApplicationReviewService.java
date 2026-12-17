package com.bory.gad.dorm.residence.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.residence.dto.DormApplicationReviewQuery;
import com.bory.gad.dorm.residence.vo.DormApplicationReviewVO;

/** GAD-06 批次6B 住宿申请审核记录查询服务（只读，追加由申请确认/入住分配事务完成）。 */
public interface IDormApplicationReviewService {

    IPage<DormApplicationReviewVO> page(DormApplicationReviewQuery query);

    DormApplicationReviewVO detail(Long companyId, Long id);
}
