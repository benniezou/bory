package com.bory.weaver.domain;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serializable;
import java.util.Date;
import java.util.Map;

/**
 * 系统集成域实体的公共列。
 *
 * <p>不继承 {@code com.bory.common.core.domain.BaseEntity}：本域 create_by 是 bigint，
 * 另带 create_name / update_name 快照列，且软删取值是 0/1 而非全局默认的 0/2。</p>
 *
 * <p>字段名默认按驼峰映射列名；审计列是例外：{@code gmtCreate}/{@code gmtModified} 通过
 * {@code @TableField} 显式映射到 {@code create_time}/{@code update_time}。表名由 MP 默认策略从类名推出
 * （WeaverApiToken → weaver_api_token）。{@code active_flag} 是库侧生成列，只服务活行唯一约束，
 * 实体不声明，避免写进 INSERT。</p>
 *
 * @author bory
 */
public class WeaverBaseEntity implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID，19 位超出 JS 安全整数，出参必须是字符串） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID：法人主体维度，用于跨厂数据隔离与汇总 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 工厂ID：业务数据的归属维度 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long factoryId;

    /** 工厂编码：对外报表与对账用的编码快照，不参与关联 */
    private String plantCode;

    /** 备注 */
    private String remark;

    /** 软删除：0=有效，1=已删除 */
    @TableLogic(value = "0", delval = "1")
    private Integer isDeleted = 0;

    /** 创建人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createBy;

    /** 创建人姓名（快照） */
    private String createName;

    /** 创建时间 datetime(3) */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("create_time")
    private Date gmtCreate;

    /** 更新人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long updateBy;

    /** 更新人姓名（快照） */
    private String updateName;

    /** 更新时间 datetime(3) */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField("update_time")
    private Date gmtModified;

    /** 乐观锁版本号（本域未注册 OptimisticLockerInnerInterceptor，CAS 由服务层显式写） */
    @Version
    private Integer version = 0;

    /** 区间查询等透传条件，非数据库列 */
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    @TableField(exist = false)
    private Map<String, Object> params;

    /** 前端透传的搜索值，非数据库列，不参与出参 */
    @JsonIgnore
    @TableField(exist = false)
    private String searchValue;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public Long getFactoryId() { return factoryId; }
    public void setFactoryId(Long factoryId) { this.factoryId = factoryId; }

    public String getPlantCode() { return plantCode; }
    public void setPlantCode(String plantCode) { this.plantCode = plantCode; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }

    public Long getCreateBy() { return createBy; }
    public void setCreateBy(Long createBy) { this.createBy = createBy; }

    public String getCreateName() { return createName; }
    public void setCreateName(String createName) { this.createName = createName; }

    public Date getGmtCreate() { return gmtCreate; }
    public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }

    public Long getUpdateBy() { return updateBy; }
    public void setUpdateBy(Long updateBy) { this.updateBy = updateBy; }

    public String getUpdateName() { return updateName; }
    public void setUpdateName(String updateName) { this.updateName = updateName; }

    public Date getGmtModified() { return gmtModified; }
    public void setGmtModified(Date gmtModified) { this.gmtModified = gmtModified; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public Map<String, Object> getParams() { return params; }
    public void setParams(Map<String, Object> params) { this.params = params; }

    public String getSearchValue() { return searchValue; }
    public void setSearchValue(String searchValue) { this.searchValue = searchValue; }
}
