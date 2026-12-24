package com.bory.gad.visitor.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.visitor.dto.BelongingCheckRequest;
import com.bory.gad.visitor.dto.BelongingRequest;
import com.bory.gad.visitor.dto.VehicleParkingRequest;
import com.bory.gad.visitor.dto.VehicleRequest;
import com.bory.gad.visitor.dto.VisitorAppointmentQuery;
import com.bory.gad.visitor.dto.VisitorAppointmentUpsertRequest;
import com.bory.gad.visitor.dto.VisitorVisitCheckinRequest;
import com.bory.gad.visitor.dto.VisitorVisitCheckoutRequest;
import com.bory.gad.visitor.dto.VisitorVisitDecisionRequest;
import com.bory.gad.visitor.dto.VisitorVisitPassExtendRequest;
import com.bory.gad.visitor.dto.VisitorVisitPassIssueRequest;
import com.bory.gad.visitor.dto.VisitorVisitReasonRequest;
import com.bory.gad.visitor.vo.BelongingVO;
import com.bory.gad.visitor.vo.VehicleVO;
import com.bory.gad.visitor.vo.VisitorAppointmentVO;

import java.util.List;

/** 统一来访管理：预约/申请/审核/入访/在厂/离访/通行证，物品与车辆作为子表。 */
public interface VisitorVisitService {

    IPage<VisitorAppointmentVO> page(VisitorAppointmentQuery query);

    VisitorAppointmentVO detail(Long id);

    Long create(VisitorAppointmentUpsertRequest request, String idempotencyKey);

    void update(Long id, VisitorAppointmentUpsertRequest request);

    void submit(Long id, Integer version);

    void cancel(Long id, Integer version, String reason);

    void change(Long id, VisitorAppointmentUpsertRequest request);

    void confirm(Long id, VisitorVisitDecisionRequest request);

    void checkin(Long id, VisitorVisitCheckinRequest request);

    void enter(Long id, Integer version);

    void reject(Long id, VisitorVisitReasonRequest request);

    void abnormal(Long id, VisitorVisitReasonRequest request);

    void checkout(Long id, VisitorVisitCheckoutRequest request);

    void passIssue(Long id, VisitorVisitPassIssueRequest request);

    void passReturn(Long id, Integer version);

    void passRevoke(Long id, VisitorVisitReasonRequest request);

    void passLost(Long id, VisitorVisitReasonRequest request);

    void passExtend(Long id, VisitorVisitPassExtendRequest request);

    List<BelongingVO> listBelongings(Long appointmentId);

    Long createBelonging(Long appointmentId, BelongingRequest request, String idempotencyKey);

    void approveBelonging(Long appointmentId, Long belongingId, Integer version, String result, String remark);

    void checkBelonging(Long appointmentId, Long belongingId, BelongingCheckRequest request);

    List<VehicleVO> listVehicles(Long appointmentId);

    Long createVehicle(Long appointmentId, VehicleRequest request, String idempotencyKey);

    void vehicleEntry(Long appointmentId, Long vehicleId, Integer version, String entryAt);

    void vehicleExit(Long appointmentId, Long vehicleId, Integer version, String exitAt);

    void vehicleParking(Long appointmentId, Long vehicleId, VehicleParkingRequest request);
}
