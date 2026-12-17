package com.bory.gad.report.subscribe.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.report.subscribe.domain.ReportSubscriptionDelivery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** GAD报表订阅发送记录 Mapper：发送状态机以 lockById 行锁串行化，再配合 CAS 条件更新。 */
@Mapper
public interface ReportSubscriptionDeliveryMapper extends BaseMapper<ReportSubscriptionDelivery> {

    @Select("SELECT * FROM gad_report_subscription_delivery WHERE id = #{id} FOR UPDATE")
    ReportSubscriptionDelivery lockById(@Param("id") Long id);
}
