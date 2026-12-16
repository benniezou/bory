package com.bory.gad.vehicle.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.vehicle.domain.VehicleCategory;
import org.apache.ibatis.annotations.Mapper;

/**
 * 车辆分类 Mapper。基础 CRUD 由 BaseMapper 提供；
 * 树查询与「本分类下是否还有车辆」这类跨表校验放在 Service 层用 Wrapper 拼，
 * 暂不写 XML —— 没有 XML 就没有和 DDL 脱节的风险。
 */
@Mapper
public interface VehicleCategoryMapper extends BaseMapper<VehicleCategory> {
}
