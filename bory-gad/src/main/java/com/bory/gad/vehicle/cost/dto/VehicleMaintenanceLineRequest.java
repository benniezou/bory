package com.bory.gad.vehicle.cost.dto;

import java.util.List;

/** 维修保养明细全量替换请求（空列表表示清空明细）。 */
public class VehicleMaintenanceLineRequest {

    private List<VehicleMaintenanceLineInput> lines;

    public List<VehicleMaintenanceLineInput> getLines() { return lines; }
    public void setLines(List<VehicleMaintenanceLineInput> lines) { this.lines = lines; }
}
