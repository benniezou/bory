package com.bory.gad.vehicle.operation.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 车辆行程登记出车请求。 */
public class VehicleTripDepartRequest {

    private LocalDateTime actualDepartureAt;

    private BigDecimal departureMileage;

    private BigDecimal departureOperatingHours;

    private Long departureLocationId;

    private String departureRemark;

    public LocalDateTime getActualDepartureAt() { return actualDepartureAt; }
    public void setActualDepartureAt(LocalDateTime actualDepartureAt) { this.actualDepartureAt = actualDepartureAt; }
    public BigDecimal getDepartureMileage() { return departureMileage; }
    public void setDepartureMileage(BigDecimal departureMileage) { this.departureMileage = departureMileage; }
    public BigDecimal getDepartureOperatingHours() { return departureOperatingHours; }
    public void setDepartureOperatingHours(BigDecimal departureOperatingHours) { this.departureOperatingHours = departureOperatingHours; }
    public Long getDepartureLocationId() { return departureLocationId; }
    public void setDepartureLocationId(Long departureLocationId) { this.departureLocationId = departureLocationId; }
    public String getDepartureRemark() { return departureRemark; }
    public void setDepartureRemark(String departureRemark) { this.departureRemark = departureRemark; }
}
