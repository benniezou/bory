package com.bory.customer.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 客户地址簿实体，对应数据库表 customer_address
 * <p>
 * 同一个客户按地址类型（收货 / 开票注册 / 发票邮寄 / 寄售驻厂点）各维护一条默认地址：
 * 服务层写入前把同客户同类型其他默认地址降级，库端由生成列 uk_address_default 兜底
 * （软删后自动释放唯一键）。删除为逻辑删除（del_flag 0/2）。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("customer_address")
public class CustomerAddress extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 部分字段更新校验组：不要求未提交的必填字段非空，仅拦截显式非法值 */
    public interface PartialUpdate {}

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "地址ID不能为空", groups = PartialUpdate.class)
    private Long id;

    /** 客户ID，关联 customer.id；修改时不允许变更归属 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long customerId;

    /** 地址类型：取字典 erp_address_type（1收货地址 2开票注册地址 3发票邮寄地址 4寄售驻厂点） */
    @Size(max = 1, message = "地址类型长度不能超过1个字符", groups = {Default.class, PartialUpdate.class})
    private String addressType;

    /** 收件/收货人 */
    @NotBlank(message = "收件人不能为空")
    @Pattern(regexp = "(?s).*\\S.*", message = "收件人不能为空", groups = PartialUpdate.class)
    @Size(max = 64, message = "收件人长度不能超过64个字符", groups = {Default.class, PartialUpdate.class})
    private String receiverName;

    /** 收货电话 */
    @NotBlank(message = "收货电话不能为空")
    @Pattern(regexp = "(?s).*\\S.*", message = "收货电话不能为空", groups = PartialUpdate.class)
    @Size(max = 32, message = "收货电话长度不能超过32个字符", groups = {Default.class, PartialUpdate.class})
    private String receiverMobile;

    /** 省 */
    @Size(max = 32, message = "省份长度不能超过32个字符", groups = {Default.class, PartialUpdate.class})
    private String province;

    /** 市 */
    @Size(max = 32, message = "城市长度不能超过32个字符", groups = {Default.class, PartialUpdate.class})
    private String city;

    /** 区/县 */
    @Size(max = 32, message = "区县长度不能超过32个字符", groups = {Default.class, PartialUpdate.class})
    private String district;

    /** 邮政编码 */
    @Size(max = 16, message = "邮政编码长度不能超过16个字符", groups = {Default.class, PartialUpdate.class})
    private String postalCode;

    /** 详细地址 */
    @NotBlank(message = "详细地址不能为空")
    @Pattern(regexp = "(?s).*\\S.*", message = "详细地址不能为空", groups = PartialUpdate.class)
    @Size(max = 255, message = "详细地址长度不能超过255个字符", groups = {Default.class, PartialUpdate.class})
    private String detailAddress;

    /** 内部地点ID（site.id，寄售/驻厂场景） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long internalSiteId;

    /** 是否默认地址：0否，1是（同客户同地址类型仅允许一个默认） */
    @Pattern(regexp = "[01]", message = "是否默认地址只能是0（否）或1（是）", groups = {Default.class, PartialUpdate.class})
    private String isDefault;

    /** 状态：0启用，1停用 */
    @Pattern(regexp = "[01]", message = "地址状态只能是0（启用）或1（停用）", groups = {Default.class, PartialUpdate.class})
    private String status;

    /** 删除标志：0存在，2删除 */
    @TableField("del_flag")
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }

    public String getAddressType() { return addressType; }
    public void setAddressType(String addressType) { this.addressType = addressType; }

    public String getReceiverName() { return receiverName; }
    public void setReceiverName(String receiverName) { this.receiverName = receiverName; }

    public String getReceiverMobile() { return receiverMobile; }
    public void setReceiverMobile(String receiverMobile) { this.receiverMobile = receiverMobile; }

    public String getProvince() { return province; }
    public void setProvince(String province) { this.province = province; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }

    public String getPostalCode() { return postalCode; }
    public void setPostalCode(String postalCode) { this.postalCode = postalCode; }

    public String getDetailAddress() { return detailAddress; }
    public void setDetailAddress(String detailAddress) { this.detailAddress = detailAddress; }

    public Long getInternalSiteId() { return internalSiteId; }
    public void setInternalSiteId(Long internalSiteId) { this.internalSiteId = internalSiteId; }

    public String getIsDefault() { return isDefault; }
    public void setIsDefault(String isDefault) { this.isDefault = isDefault; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("customerId", getCustomerId())
                .append("addressType", getAddressType())
                .append("receiverName", getReceiverName())
                .append("receiverMobile", getReceiverMobile())
                .append("province", getProvince())
                .append("city", getCity())
                .append("district", getDistrict())
                .append("postalCode", getPostalCode())
                .append("detailAddress", getDetailAddress())
                .append("internalSiteId", getInternalSiteId())
                .append("isDefault", getIsDefault())
                .append("status", getStatus())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
