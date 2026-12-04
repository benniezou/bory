package com.bory.outsource.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.OsMaterialIssueDetail;
import org.apache.ibatis.annotations.Mapper;

/**
 * 委外发料单明细表 Mapper，对应数据库表 os_material_issue_detail。
 * <p>仅使用 BaseMapper，无自定义 SQL。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface OsMaterialIssueDetailMapper extends BaseMapper<OsMaterialIssueDetail>
{
}
