package com.bory.common.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.common.support.domain.StatusLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 状态流转日志 Mapper：只追加。 */
@Mapper
public interface StatusLogMapper extends BaseMapper<StatusLog> {

    @Select("SELECT * FROM gad_status_log WHERE business_type = #{businessType} AND business_id = #{businessId} "
            + "ORDER BY created_at DESC, id DESC LIMIT #{limit}")
    List<StatusLog> selectRecent(@Param("businessType") String businessType,
                                 @Param("businessId") Long businessId,
                                 @Param("limit") int limit);
}
