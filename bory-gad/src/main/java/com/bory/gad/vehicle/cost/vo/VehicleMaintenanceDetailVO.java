package com.bory.gad.vehicle.cost.vo;

import java.util.ArrayList;
import java.util.List;

/** 车辆维修保养单详情视图（含项目明细）。 */
public class VehicleMaintenanceDetailVO extends VehicleMaintenanceVO {

    private List<VehicleMaintenanceLineVO> lines = new ArrayList<>();

    public List<VehicleMaintenanceLineVO> getLines() { return lines; }
    public void setLines(List<VehicleMaintenanceLineVO> lines) { this.lines = lines; }
}
