package com.bory.hrm.attendance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.hrm.attendance.domain.HrShift;

/**
 * 班次版本 Mapper。
 *
 * <p>不加 @Mapper 注解也能被扫到：生产侧由 bory 的 @MapperScan 覆盖，
 * 冒烟侧由 HrmSmokeTestApplication 的 @MapperScan(markerInterface = BaseMapper.class) 覆盖。
 * 显式加 @Mapper 反而会与 MapperScan 重复注册（MyBatis-Plus 3.5.x 下报 already exists）。
 */
public interface HrShiftMapper extends BaseMapper<HrShift> {
}
