
package com.bory.weaver.pojo.crm.params.order;

import com.bory.weaver.pojo.crm.params.CrmManager;
import com.bory.weaver.pojo.crm.params.order.vo.*;

import java.io.Serializable;

public class CrmOrderEntityVo
implements Serializable {
    private String id;
    private String name;
    private CrmManager manager;
    private OrderCustomer orderformCustomer;
    private OrderContract orderformContract;
    private OrderStatus orderformStatus;
    private OrderType orderformType;
    private OrderUnit orderformUnit;
    private OrderPayMethod orderformPayMethod;
    private String orderformNumber;
    private String orderformTotalMoney;
    private String orderformStartTime;
    private String orderformEndTime;
    private String orderformDescription;

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public CrmManager getManager() {
        return this.manager;
    }

    public void setManager(CrmManager manager) {
        this.manager = manager;
    }

    public OrderCustomer getOrderformCustomer() {
        return this.orderformCustomer;
    }

    public void setOrderformCustomer(OrderCustomer orderformCustomer) {
        this.orderformCustomer = orderformCustomer;
    }

    public OrderContract getOrderformContract() {
        return this.orderformContract;
    }

    public void setOrderformContract(OrderContract orderformContract) {
        this.orderformContract = orderformContract;
    }

    public OrderStatus getOrderformStatus() {
        return this.orderformStatus;
    }

    public void setOrderformStatus(OrderStatus orderformStatus) {
        this.orderformStatus = orderformStatus;
    }

    public OrderType getOrderformType() {
        return this.orderformType;
    }

    public void setOrderformType(OrderType orderformType) {
        this.orderformType = orderformType;
    }

    public OrderUnit getOrderformUnit() {
        return this.orderformUnit;
    }

    public void setOrderformUnit(OrderUnit orderformUnit) {
        this.orderformUnit = orderformUnit;
    }

    public OrderPayMethod getOrderformPayMethod() {
        return this.orderformPayMethod;
    }

    public void setOrderformPayMethod(OrderPayMethod orderformPayMethod) {
        this.orderformPayMethod = orderformPayMethod;
    }

    public String getOrderformNumber() {
        return this.orderformNumber;
    }

    public void setOrderformNumber(String orderformNumber) {
        this.orderformNumber = orderformNumber;
    }

    public String getOrderformTotalMoney() {
        return this.orderformTotalMoney;
    }

    public void setOrderformTotalMoney(String orderformTotalMoney) {
        this.orderformTotalMoney = orderformTotalMoney;
    }

    public String getOrderformStartTime() {
        return this.orderformStartTime;
    }

    public void setOrderformStartTime(String orderformStartTime) {
        this.orderformStartTime = orderformStartTime;
    }

    public String getOrderformEndTime() {
        return this.orderformEndTime;
    }

    public void setOrderformEndTime(String orderformEndTime) {
        this.orderformEndTime = orderformEndTime;
    }

    public String getOrderformDescription() {
        return this.orderformDescription;
    }

    public void setOrderformDescription(String orderformDescription) {
        this.orderformDescription = orderformDescription;
    }
}

