package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 到货登记明细（表 gad_arrival_item）。
 *
 * <p>锚点是请购明细（request_line_id NOT NULL），可选锚执行明细；
 * {@code accepted_qty / unaccepted_qty} 由验收确认回写（累加，不覆盖），
 * 用于「累计验收不得超过累计到货」（02.1.6 §11.2 N3）。
 *
 * <p>无 version_no：到货明细的量由服务端在验收回写时原子累加，
 * 整单编辑走主表乐观锁，明细整组替换。
 */
@TableName("gad_arrival_item")
public class ArrivalItem implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("arrival_id")
    private Long arrivalId;

    @TableField("arrival_line_no")
    private Integer arrivalLineNo;

    @TableField("execution_item_id")
    private Long executionItemId;

    @TableField("request_line_id")
    private Long requestLineId;

    @TableField("item_id")
    private Long itemId;

    @TableField("item_code_snapshot")
    private String itemCodeSnapshot;

    @TableField("item_name_snapshot")
    private String itemNameSnapshot;

    @TableField("unit_code")
    private String unitCode;

    @TableField("arrived_qty")
    private BigDecimal arrivedQty;

    @TableField("accepted_qty")
    private BigDecimal acceptedQty;

    @TableField("unaccepted_qty")
    private BigDecimal unacceptedQty;

    @TableField("lot_no")
    private String lotNo;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getArrivalId() { return arrivalId; }
    public void setArrivalId(Long arrivalId) { this.arrivalId = arrivalId; }
    public Integer getArrivalLineNo() { return arrivalLineNo; }
    public void setArrivalLineNo(Integer arrivalLineNo) { this.arrivalLineNo = arrivalLineNo; }
    public Long getExecutionItemId() { return executionItemId; }
    public void setExecutionItemId(Long executionItemId) { this.executionItemId = executionItemId; }
    public Long getRequestLineId() { return requestLineId; }
    public void setRequestLineId(Long requestLineId) { this.requestLineId = requestLineId; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public String getItemCodeSnapshot() { return itemCodeSnapshot; }
    public void setItemCodeSnapshot(String itemCodeSnapshot) { this.itemCodeSnapshot = itemCodeSnapshot; }
    public String getItemNameSnapshot() { return itemNameSnapshot; }
    public void setItemNameSnapshot(String itemNameSnapshot) { this.itemNameSnapshot = itemNameSnapshot; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getArrivedQty() { return arrivedQty; }
    public void setArrivedQty(BigDecimal arrivedQty) { this.arrivedQty = arrivedQty; }
    public BigDecimal getAcceptedQty() { return acceptedQty; }
    public void setAcceptedQty(BigDecimal acceptedQty) { this.acceptedQty = acceptedQty; }
    public BigDecimal getUnacceptedQty() { return unacceptedQty; }
    public void setUnacceptedQty(BigDecimal unacceptedQty) { this.unacceptedQty = unacceptedQty; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
