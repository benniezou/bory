package com.bory.gad.canteen.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.canteen.finance.domain.CanteenDailyStatistics;
import org.apache.ibatis.annotations.Mapper;

/** 餐厅营业日统计快照 Mapper（gad_canteen_daily_statistics）。 */
@Mapper
public interface CanteenDailyStatisticsMapper extends BaseMapper<CanteenDailyStatistics> {
}
