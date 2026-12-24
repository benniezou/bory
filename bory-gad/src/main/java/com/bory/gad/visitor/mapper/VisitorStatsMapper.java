package com.bory.gad.visitor.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 访客统计只读聚合（05.12 统计看板）。
 *
 * <p>看板不建物理汇总表，计数全部实时算；每条 SQL 必带 del_flag = '0'
 * （涉及的表均有 del_flag）。
 * 状态字面量与各业务状态机保持一致（checkin: CHECKED_IN/IN_SITE，appointment: SUBMITTED，
 * restriction: ACTIVE，exception: OPEN/PROCESSING，pass: ACTIVE）。
 */
@Mapper
public interface VisitorStatsMapper {

    /** 有效访客档案数（ACTIVE）。 */
    @Select("SELECT COUNT(1) FROM gad_visitor WHERE del_flag = '0'"
            + " AND visitor_status = 'ACTIVE'")
    long countActiveVisitors();

    /** 区间内预计到访的来访单数（expected_arrival_at ∈ [from, to)）。 */
    @Select("SELECT COUNT(1) FROM gad_visitor_appointment WHERE del_flag = '0'"
            + " AND expected_arrival_at >= #{from} AND expected_arrival_at < #{to}")
    long countAppointments(
                           @Param("from") LocalDateTime from,
                           @Param("to") LocalDateTime to);

    /** 区间内到访登记数（checkin_at ∈ [from, to)）。 */
    @Select("SELECT COUNT(1) FROM gad_visitor_checkin WHERE del_flag = '0'"
            + " AND checkin_at >= #{from} AND checkin_at < #{to}")
    long countCheckins(
                       @Param("from") LocalDateTime from,
                       @Param("to") LocalDateTime to);

    /** 在访人数（已登记/在厂）。 */
    @Select("SELECT COUNT(1) FROM gad_visitor_checkin WHERE del_flag = '0'"
            + " AND status IN ('CHECKED_IN','IN_SITE')")
    long countOnSite();

    /** 待审核来访单数（SUBMITTED）。 */
    @Select("SELECT COUNT(1) FROM gad_visitor_appointment WHERE del_flag = '0'"
            + " AND status = 'SUBMITTED'")
    long countPendingReview();

    /** 超时未离访待核实数（在访且预计离开时间早于阈值）。 */
    @Select("SELECT COUNT(1) FROM gad_visitor_checkin WHERE del_flag = '0'"
            + " AND status IN ('CHECKED_IN','IN_SITE') AND expected_leave_at IS NOT NULL"
            + " AND expected_leave_at < #{threshold}")
    long countOverdue( @Param("threshold") LocalDateTime threshold);

    /** 生效中的限制名单数（ACTIVE 且未过失效时间）。 */
    @Select("SELECT COUNT(1) FROM gad_visitor_restriction WHERE del_flag = '0'"
            + " AND status = 'ACTIVE' AND (effective_to IS NULL OR effective_to > NOW())")
    long countActiveRestrictions();

    /** 未结异常事件数（OPEN/PROCESSING）。 */
    @Select("SELECT COUNT(1) FROM gad_visitor_exception WHERE del_flag = '0'"
            + " AND status IN ('OPEN','PROCESSING')")
    long countOpenExceptions();

    /** 有效通行证数（ACTIVE 且未过有效期）。 */
    @Select("SELECT COUNT(1) FROM gad_visitor_pass WHERE del_flag = '0'"
            + " AND pass_status = 'ACTIVE' AND valid_to > NOW()")
    long countActivePasses();

    /** 来访单按状态分组计数（key: status / cnt）。 */
    @Select("SELECT status AS status, COUNT(1) AS cnt FROM gad_visitor_appointment"
            + " WHERE del_flag = '0' GROUP BY status")
    List<Map<String, Object>> countAppointmentByStatus();

    /** 有效访客档案按分类分组计数（key: category / cnt）。 */
    @Select("SELECT visitor_category AS category, COUNT(1) AS cnt FROM gad_visitor"
            + " WHERE del_flag = '0' AND visitor_status = 'ACTIVE'"
            + " GROUP BY visitor_category")
    List<Map<String, Object>> countVisitorByCategory();
}
