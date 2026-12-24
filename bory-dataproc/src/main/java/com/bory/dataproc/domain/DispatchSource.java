package com.bory.dataproc.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;
import com.bory.common.core.domain.entity.UserInfo;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;

/**
 * 数据源管理对象 dispatch_source
 *
 * @author bory
 */
@TableName("dispatch_source")
public class DispatchSource extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 连接试算校验组：允许未保存实体编码/名称为空，其余结构约束仍拦截 */
    public interface TestConnection {}

    /** 主键ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @Excel(name = "数据源ID")
    // 雪花 ID 是 19 位，超过 JS 的 2^53，按数字下发会被 JSON.parse 静默改末位（…401 → …400），
    // 前端拿它回头查详情就查不到行；按本仓约定序列化成字符串（同 CuCustomer.id）。
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 数据源编码 */
    @Excel(name = "数据源编码")
    @NotBlank(message = "数据源编码不能为空")
    @Size(max = 64, message = "数据源编码不能超过64个字符", groups = {Default.class, TestConnection.class})
    private String code;

    /** 数据源名称 */
    @Excel(name = "数据源名称")
    @NotBlank(message = "数据源名称不能为空")
    @Size(max = 100, message = "数据源名称不能超过100个字符", groups = {Default.class, TestConnection.class})
    private String name;

    /** 数据源分类 */
    @Excel(name = "数据源分类")
    @Size(max = 32, message = "数据源分类不能超过32个字符", groups = {Default.class, TestConnection.class})
    private String sourceCategory;

    /** 数据库类型 */
    @Excel(name = "数据库类型")
    @Size(max = 32, message = "数据库类型不能超过32个字符", groups = {Default.class, TestConnection.class})
    private String dbType;

    /** 主机地址 */
    @Size(max = 128, message = "主机地址不能超过128个字符", groups = {Default.class, TestConnection.class})
    private String host;

    /** 端口号 */
    @Min(value = 1, message = "端口号不能小于1", groups = {Default.class, TestConnection.class})
    @Max(value = 65535, message = "端口号不能大于65535", groups = {Default.class, TestConnection.class})
    private Integer port;

    /** 用户名 */
    @Size(max = 100, message = "用户名不能超过100个字符", groups = {Default.class, TestConnection.class})
    private String userName;

    /** 密码(加密存储)：仅可写入，序列化时忽略，界面不回显 */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    /** 完整JDBC连接串 */
    @Size(max = 500, message = "JDBC连接串不能超过500个字符", groups = {Default.class, TestConnection.class})
    private String jdbcUrl;

    /** SQL Server链接服务器名 */
    @Size(max = 128, message = "链接服务器名不能超过128个字符", groups = {Default.class, TestConnection.class})
    private String dbLinkName;

    /** 初始连接数 */
    @Min(value = 0, message = "初始连接数不能为负数", groups = {Default.class, TestConnection.class})
    @Max(value = 1000, message = "初始连接数不能超过1000", groups = {Default.class, TestConnection.class})
    private Integer poolInitSize = 1;

    /** 最小空闲连接数 */
    @Min(value = 0, message = "最小空闲连接数不能为负数", groups = {Default.class, TestConnection.class})
    @Max(value = 1000, message = "最小空闲连接数不能超过1000", groups = {Default.class, TestConnection.class})
    private Integer poolMinSize = 1;

    /** 最大连接数 */
    @Min(value = 1, message = "最大连接数不能小于1", groups = {Default.class, TestConnection.class})
    @Max(value = 1000, message = "最大连接数不能超过1000", groups = {Default.class, TestConnection.class})
    private Integer poolMaxSize = 10;

    /** 连接参数(JSON) */
    private String connectParams;

    /** 状态 */
    @Excel(name = "状态", readConverterExp = "0=停用,1=启用")
    private String status;

    /** 最近测试连接时间 */
    private java.util.Date lastTestTime;

    /** 最近测试结果 */
    private String lastTestResult;

    /** 最近测试返回信息 */
    private String lastTestMsg;

    /** 最近心跳成功时间 */
    private java.util.Date heartbeatTime;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String isDeleted = "0";

    /** 创建人信息 */
    @TableField(exist = false)
    private UserInfo createUser;

    /** 更新人信息 */
    @TableField(exist = false)
    private UserInfo updateUser;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSourceCategory() { return sourceCategory; }
    public void setSourceCategory(String sourceCategory) { this.sourceCategory = sourceCategory; }
    public String getDbType() { return dbType; }
    public void setDbType(String dbType) { this.dbType = dbType; }
    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }
    public Integer getPort() { return port; }
    public void setPort(Integer port) { this.port = port; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getJdbcUrl() { return jdbcUrl; }
    public void setJdbcUrl(String jdbcUrl) { this.jdbcUrl = jdbcUrl; }
    public String getDbLinkName() { return dbLinkName; }
    public void setDbLinkName(String dbLinkName) { this.dbLinkName = dbLinkName; }
    public Integer getPoolInitSize() { return poolInitSize; }
    public void setPoolInitSize(Integer poolInitSize) { this.poolInitSize = poolInitSize; }
    public Integer getPoolMinSize() { return poolMinSize; }
    public void setPoolMinSize(Integer poolMinSize) { this.poolMinSize = poolMinSize; }
    public Integer getPoolMaxSize() { return poolMaxSize; }
    public void setPoolMaxSize(Integer poolMaxSize) { this.poolMaxSize = poolMaxSize; }
    public String getConnectParams() { return connectParams; }
    public void setConnectParams(String connectParams) { this.connectParams = connectParams; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public java.util.Date getLastTestTime() { return lastTestTime; }
    public void setLastTestTime(java.util.Date lastTestTime) { this.lastTestTime = lastTestTime; }
    public String getLastTestResult() { return lastTestResult; }
    public void setLastTestResult(String lastTestResult) { this.lastTestResult = lastTestResult; }
    public String getLastTestMsg() { return lastTestMsg; }
    public void setLastTestMsg(String lastTestMsg) { this.lastTestMsg = lastTestMsg; }
    public java.util.Date getHeartbeatTime() { return heartbeatTime; }
    public void setHeartbeatTime(java.util.Date heartbeatTime) { this.heartbeatTime = heartbeatTime; }
    public String getIsDeleted() { return isDeleted; }
    public void setIsDeleted(String isDeleted) { this.isDeleted = isDeleted; }
    public UserInfo getCreateUser() { return createUser; }
    public void setCreateUser(UserInfo createUser) { this.createUser = createUser; }
    public UserInfo getUpdateUser() { return updateUser; }
    public void setUpdateUser(UserInfo updateUser) { this.updateUser = updateUser; }


    /** 数据库名/服务名（dispatch_source.database_name，原实体缺失） */
    private String databaseName;

    public String getDatabaseName() { return databaseName; }
    public void setDatabaseName(String databaseName) { this.databaseName = databaseName; }

}
