package com.bory.gad.report.subscribe.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.report.subscribe.domain.ReportSubscription;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** GAD报表订阅 Mapper：编辑/状态流转/发送回写 last_delivery_at 以 lockById 行锁串行化。 */
@Mapper
public interface ReportSubscriptionMapper extends BaseMapper<ReportSubscription> {

    @Select("SELECT * FROM gad_report_subscription WHERE id = #{id} FOR UPDATE")
    ReportSubscription lockById(@Param("id") Long id);
}
