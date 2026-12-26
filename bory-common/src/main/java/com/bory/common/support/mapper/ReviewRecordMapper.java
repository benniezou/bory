package com.bory.common.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.common.support.domain.ReviewRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 审核留痕 Mapper：只追加。 */
@Mapper
public interface ReviewRecordMapper extends BaseMapper<ReviewRecord> {

    @Select("SELECT * FROM gad_review_record WHERE business_type = #{businessType} AND business_id = #{businessId} "
            + "ORDER BY created_at DESC, id DESC LIMIT #{limit}")
    List<ReviewRecord> selectRecent(@Param("businessType") String businessType,
                                    @Param("businessId") Long businessId,
                                    @Param("limit") int limit);

    @Select("SELECT COUNT(1) FROM gad_review_record WHERE business_type = #{businessType} "
            + "AND business_id = #{businessId} AND action = #{action} AND reviewer_id = #{reviewerId}")
    long countByReviewer(@Param("businessType") String businessType,
                         @Param("businessId") Long businessId,
                         @Param("action") String action,
                         @Param("reviewerId") Long reviewerId);
}
