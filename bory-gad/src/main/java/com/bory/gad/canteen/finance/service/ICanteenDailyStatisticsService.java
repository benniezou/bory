package com.bory.gad.canteen.finance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.canteen.finance.dto.CanteenDailyStatisticsGenerateRequest;
import com.bory.gad.canteen.finance.dto.CanteenDailyStatisticsQuery;
import com.bory.gad.canteen.finance.vo.CanteenDailyStatisticsVO;

import java.time.LocalDate;
import java.util.List;

/** 餐厅营业日统计快照服务（gad_canteen_daily_statistics）。 */
public interface ICanteenDailyStatisticsService {

    IPage<CanteenDailyStatisticsVO> page(CanteenDailyStatisticsQuery query);

    CanteenDailyStatisticsVO detail(Long companyId, Long id);

    CanteenDailyStatisticsVO detailByDimension(Long companyId, Long canteenId, LocalDate statisticsDate,
                                              Long mealPeriodId);

    CanteenDailyStatisticsVO generate(CanteenDailyStatisticsGenerateRequest request);

    List<CanteenDailyStatisticsVO> generateAll(CanteenDailyStatisticsGenerateRequest request);
}
