package com.bory.scm.supplier.delivery.domain;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

@TableName("scm_delivery_resource")
public class ScmDeliveryResource implements Serializable
{
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;
    private String resourceCode;
    private String resourceName;
    private Long receiveLocationId;
    private String resourceType;
    private String capacityUnit;
    private BigDecimal defaultCapacity;
    private Integer maxVehicleCount;
    private Integer bookingIntervalMinutes;
    private String resourceStatus;
    private String description;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getResourceCode() { return resourceCode; }
    public void setResourceCode(String resourceCode) { this.resourceCode = resourceCode; }
    public String getResourceName() { return resourceName; }
    public void setResourceName(String resourceName) { this.resourceName = resourceName; }
    public Long getReceiveLocationId() { return receiveLocationId; }
    public void setReceiveLocationId(Long receiveLocationId) { this.receiveLocationId = receiveLocationId; }
    public String getResourceType() { return resourceType; }
    public void setResourceType(String resourceType) { this.resourceType = resourceType; }
    public String getCapacityUnit() { return capacityUnit; }
    public void setCapacityUnit(String capacityUnit) { this.capacityUnit = capacityUnit; }
    public BigDecimal getDefaultCapacity() { return defaultCapacity; }
    public void setDefaultCapacity(BigDecimal defaultCapacity) { this.defaultCapacity = defaultCapacity; }
    public Integer getMaxVehicleCount() { return maxVehicleCount; }
    public void setMaxVehicleCount(Integer maxVehicleCount) { this.maxVehicleCount = maxVehicleCount; }
    public Integer getBookingIntervalMinutes() { return bookingIntervalMinutes; }
    public void setBookingIntervalMinutes(Integer bookingIntervalMinutes) { this.bookingIntervalMinutes = bookingIntervalMinutes; }
    public String getResourceStatus() { return resourceStatus; }
    public void setResourceStatus(String resourceStatus) { this.resourceStatus = resourceStatus; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
