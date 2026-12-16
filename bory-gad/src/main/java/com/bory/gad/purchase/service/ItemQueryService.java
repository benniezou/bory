package com.bory.gad.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.purchase.dto.ItemQuery;
import com.bory.gad.purchase.vo.ItemVO;

import java.util.List;

/** 物品档案读侧：所有查询都必须带公司范围。 */
public interface ItemQueryService {

    IPage<ItemVO> page(ItemQuery query);

    ItemVO detail(Long companyId, Long id);

    /** 请购可选物品：includePending=true 时带出待确认项（可进草稿，但不能提交）。 */
    List<ItemVO> options(Long companyId, Long categoryId, String keyword, boolean includePending, int limit);

    /** 状态机 + 数据权限算出的可执行动作，前端按钮显隐的唯一依据。 */
    List<String> availableActions(Long companyId, Long id);
}
