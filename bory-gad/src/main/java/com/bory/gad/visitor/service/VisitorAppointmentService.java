package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.VisitorAppointmentQuery;
import com.bory.gad.visitor.dto.VisitorAppointmentUpsertRequest;
import com.bory.gad.visitor.vo.VisitorAppointmentVO;

/**
 * GAD-05 来访预约 / 来访申请 / 来访审核服务（05.2 / 05.3 / 05.4）。
 */
public interface VisitorAppointmentService {

    /** 05.2 来访预约列表：固定 source_type = APPOINTMENT。 */
    IPage<VisitorAppointmentVO> pageAppointments(VisitorAppointmentQuery query);

    /** 05.3 来访申请列表：source_type IN (APPLICATION, WALK_IN)。 */
    IPage<VisitorAppointmentVO> pageApplications(VisitorAppointmentQuery query);

    /** 05.4 来访审核列表：status 缺省只看 SUBMITTED，ALL 表示不过滤。 */
    IPage<VisitorAppointmentVO> pageReviews(VisitorAppointmentQuery query);

    /** 统一来访管理列表：不限制来源类型（可按 sourceType / status / hostDeptId 等过滤）。 */
    IPage<VisitorAppointmentVO> pageAll(VisitorAppointmentQuery query);

    /** 详情：主表 + 人员明细 + 接待要求 + 确认历史。 */
    VisitorAppointmentVO detail( Long id);

    /**
     * 新建来访单（幂等）。
     *
     * @param sourceType 固定来源；为 null 时按来访申请页规则解析 req.sourceType（APPLICATION / WALK_IN）
     */
    Long create(VisitorAppointmentUpsertRequest req, String sourceType, String idempotencyKey);

    /** 修改草稿（仅 DRAFT）。 */
    void update(Long id, VisitorAppointmentUpsertRequest req);

    /** 提交（DRAFT → SUBMITTED）。 */
    void submit( Long id, Integer version);

    /** 取消（DRAFT/SUBMITTED/CONFIRMED → CANCELLED）。 */
    void cancel( Long id, Integer version, String reason);

    /** 变更（SUBMITTED/CONFIRMED；原 CONFIRMED 回退 SUBMITTED 并清空确认信息）。 */
    void change(Long id, VisitorAppointmentUpsertRequest req);

    /** 确认（SUBMITTED → CONFIRMED/REJECTED/DRAFT）。 */
    void confirm( Long id, Integer version, String decision, String comment);
}
