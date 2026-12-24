package com.bory.outsource.domain.vo;

import com.bory.outsource.domain.OsMaterialReturn;
import com.bory.outsource.domain.OsMaterialReturnDetail;
import com.bory.outsource.domain.OsOrderDetail;
import com.bory.outsource.domain.OsOrderMaterial;

import java.util.List;

/**
 * 委外退补料单聚合详情：主档 + 明细 + 订单用料/订单行快照。
 * <p>用料快照用于前端计算可退余量（issued_qty - consumed_qty - returned_qty）与补发上限
 * （plan_qty - issued_qty + returned_qty）；订单行快照用于不良退修选择成品行。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsMaterialReturnDetailVO
{
    /** 退补料单主档 */
    private OsMaterialReturn materialReturn;

    /** 退补料明细 */
    private List<OsMaterialReturnDetail> details;

    /** 订单用料快照 */
    private List<OsOrderMaterial> orderMaterials;

    /** 订单行快照（不良退修选择成品行） */
    private List<OsOrderDetail> orderDetails;

    public OsMaterialReturn getMaterialReturn()
    {
        return materialReturn;
    }

    public void setMaterialReturn(OsMaterialReturn materialReturn)
    {
        this.materialReturn = materialReturn;
    }

    public List<OsMaterialReturnDetail> getDetails()
    {
        return details;
    }

    public void setDetails(List<OsMaterialReturnDetail> details)
    {
        this.details = details;
    }

    public List<OsOrderMaterial> getOrderMaterials()
    {
        return orderMaterials;
    }

    public void setOrderMaterials(List<OsOrderMaterial> orderMaterials)
    {
        this.orderMaterials = orderMaterials;
    }

    public List<OsOrderDetail> getOrderDetails()
    {
        return orderDetails;
    }

    public void setOrderDetails(List<OsOrderDetail> orderDetails)
    {
        this.orderDetails = orderDetails;
    }
}
