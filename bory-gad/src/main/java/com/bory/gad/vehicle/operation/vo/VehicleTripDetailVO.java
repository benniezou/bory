package com.bory.gad.vehicle.operation.vo;

import java.util.List;

/** 车辆行程详情出参（含停靠点列表，按 stop_sequence 升序）。 */
public class VehicleTripDetailVO extends VehicleTripVO {

    private List<VehicleTripStopVO> stops;

    public List<VehicleTripStopVO> getStops() { return stops; }
    public void setStops(List<VehicleTripStopVO> stops) { this.stops = stops; }
}
