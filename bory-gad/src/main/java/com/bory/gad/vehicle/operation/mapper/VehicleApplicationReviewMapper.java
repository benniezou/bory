package com.bory.gad.vehicle.operation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.operation.domain.VehicleApplicationReview;
import org.apache.ibatis.annotations.Mapper;

/** 用车申请审核记录 Mapper。 */
@Mapper
public interface VehicleApplicationReviewMapper extends BaseMapper<VehicleApplicationReview> {
}
