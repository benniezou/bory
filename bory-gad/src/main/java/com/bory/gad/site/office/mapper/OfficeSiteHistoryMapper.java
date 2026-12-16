package com.bory.gad.site.office.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.site.office.domain.OfficeSiteHistory;
import org.apache.ibatis.annotations.Mapper;

/**
 * 办公场所变更历史 Mapper。只提供插入和分页查询，不提供 update / delete。
 */
@Mapper
public interface OfficeSiteHistoryMapper extends BaseMapper<OfficeSiteHistory> {
}
