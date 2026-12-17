package com.bory.gad.dorm.residence.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.dorm.residence.dto.DormResidentHistoryQuery;
import com.bory.gad.dorm.residence.vo.DormResidentHistoryVO;

/** GAD-06 批次6B 住宿人员关系历史查询服务（只追加，不提供修改/删除）。 */
public interface IDormResidentHistoryService {

    IPage<DormResidentHistoryVO> page(DormResidentHistoryQuery query);

    DormResidentHistoryVO detail(Long companyId, Long id);
}
