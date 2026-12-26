package com.bory.gad.affair.seal.mapper;

import com.bory.common.support.domain.StatusLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 印章域状态/字段变更历史只读查询（复用 gad_status_log）。 */
@Mapper
public interface SealHistoryQueryMapper {

    @Select("SELECT id, business_type AS businessType, business_id AS businessId, "
            + "status_dimension AS statusDimension, from_status AS fromStatus, to_status AS toStatus, "
            + "action_code AS actionCode, operator_id AS operatorId, operator_name AS operatorName, "
            + "reason, extra_json AS extraJson, created_at AS createdAt "
            + "FROM gad_status_log WHERE business_type = #{businessType} AND business_id = #{businessId} "
            + "ORDER BY created_at ASC, id ASC")
    List<StatusLog> selectByBusiness(@Param("businessType") String businessType,
                                     @Param("businessId") Long businessId);
}
