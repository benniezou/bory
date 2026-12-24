package com.bory.outsource.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.OsMoldTransfer;
import org.apache.ibatis.annotations.Mapper;

/**
 * 委外模具外发与归还流转单表 Mapper，对应数据库表 os_mold_transfer。
 * <p>仅使用 BaseMapper，无自定义 SQL。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface OsMoldTransferMapper extends BaseMapper<OsMoldTransfer>
{
}
