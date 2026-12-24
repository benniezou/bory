package com.bory.dataproc.domain;

import java.util.Date;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import com.bory.common.annotation.Excel;
import com.bory.common.core.domain.BaseEntity;
import com.bory.common.core.domain.entity.UserInfo;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 应用信息实体类，对应数据库表 auth_info
 * <p>
 * 层级关系：公司(AuthCorp) → 应用(AuthInfo) → 接口定义(AuthDefinition) → 接口参数(AuthParam)
 * 每个应用归属于一个公司，包含应用密钥、加密方式等认证配置信息。
 * 继承 BaseEntity 以复用审计字段（createBy/updateBy/remark）与时间列
 * gmtCreate/gmtModified。
 * </p>
 *
 * @author bory
 * @date 2026-09-18
 */
@TableName("auth_info")
public class AuthInfo extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，使用雪花算法自动生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    /** 应用名称 */
    @Excel(name = "应用名称")
    @NotBlank(message = "应用名称不能为空")
    @Size(max = 100, message = "应用名称不能超过100个字符")
    private String appName;

    /** 应用Key，用于标识应用的唯一凭证 */
    @Excel(name = "应用Key")
    @NotBlank(message = "应用Key不能为空")
    @Size(max = 100, message = "应用Key不能超过100个字符")
    private String appKey;

    /** 应用Secret：AES-256-GCM 密文落库，查询出参由服务层掩码；不参与 Excel 导出，JSON 只进不出 */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String appSecret;

    /** 密钥版本号，用于密钥轮换管理 */
    @Excel(name = "密钥版本号")
    private Long secretVersion;

    /** 加密方式，如 AES、RSA 等 */
    @Excel(name = "加密方式")
    @Size(max = 32, message = "加密方式不能超过32个字符")
    private String encryptType;

    /** 扩展认证配置，JSON 格式的额外认证参数 */
    @Excel(name = "扩展认证")
    private String authConfig;

    /** 所属公司ID，关联 auth_corp.id */
    @Excel(name = "所属公司")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long corpId;

    /** 逻辑删除标记：0-正常，1-已删除；源侧语义，显式声明以免落到本库全局 0/2 */
    @TableLogic(value = "0", delval = "1")
    private Long deleted;

    /** 所属公司信息，非数据库字段，用于列表查询时填充关联数据 */
    @TableField(exist = false)
    private AuthCorp corp;

    /** 创建人详细信息，非数据库字段，由 UserInfoHelper 填充 */
    @TableField(exist = false)
    private UserInfo createUser;

    /** 更新人详细信息，非数据库字段，由 UserInfoHelper 填充 */
    @TableField(exist = false)
    private UserInfo updateUser;

    /** 设置主键ID */
    public void setId(Long id) 
    {
        this.id = id;
    }

    /** 获取主键ID */
    public Long getId() 
    {
        return id;
    }

    /** 设置应用Key */
    public void setAppKey(String appKey) 
    {
        this.appKey = appKey;
    }

    /** 获取应用Key */
    public String getAppKey() 
    {
        return appKey;
    }

    /** 设置应用名称 */
    public void setAppName(String appName) 
    {
        this.appName = appName;
    }

    /** 获取应用名称 */
    public String getAppName() 
    {
        return appName;
    }

    /** 设置应用Secret */
    public void setAppSecret(String appSecret) 
    {
        this.appSecret = appSecret;
    }

    /** 获取应用Secret */
    public String getAppSecret() 
    {
        return appSecret;
    }

    /** 设置密钥版本号 */
    public void setSecretVersion(Long secretVersion) 
    {
        this.secretVersion = secretVersion;
    }

    /** 获取密钥版本号 */
    public Long getSecretVersion() 
    {
        return secretVersion;
    }

    /** 设置加密方式 */
    public void setEncryptType(String encryptType) 
    {
        this.encryptType = encryptType;
    }

    /** 获取加密方式 */
    public String getEncryptType() 
    {
        return encryptType;
    }

    /** 设置扩展认证配置 */
    public void setAuthConfig(String authConfig) 
    {
        this.authConfig = authConfig;
    }

    /** 获取扩展认证配置 */
    public String getAuthConfig() 
    {
        return authConfig;
    }

    /** 设置所属公司ID */
    public void setCorpId(Long corpId) 
    {
        this.corpId = corpId;
    }

    /** 获取所属公司ID */
    public Long getCorpId() 
    {
        return corpId;
    }

    /** 设置逻辑删除标记 */
    public void setDeleted(Long deleted) 
    {
        this.deleted = deleted;
    }

    /** 获取逻辑删除标记 */
    public Long getDeleted() 
    {
        return deleted;
    }

    /** 获取所属公司信息 */
    public AuthCorp getCorp()
    {
        return corp;
    }

    /** 设置所属公司信息 */
    public void setCorp(AuthCorp corp)
    {
        this.corp = corp;
    }

    /** 获取创建人信息 */
    public UserInfo getCreateUser()
    {
        return createUser;
    }

    /** 设置创建人信息 */
    public void setCreateUser(UserInfo createUser)
    {
        this.createUser = createUser;
    }

    /** 获取更新人信息 */
    public UserInfo getUpdateUser()
    {
        return updateUser;
    }

    /** 设置更新人信息 */
    public void setUpdateUser(UserInfo updateUser)
    {
        this.updateUser = updateUser;
    }

    /**
     * 生成对象的字符串表示，用于调试和日志输出
     */
    @Override
    public String toString() {
        return new ToStringBuilder(this,ToStringStyle.MULTI_LINE_STYLE)
            .append("id", getId())
            .append("appKey", getAppKey())
            .append("appName", getAppName())
            // 凭据不进日志：无论此刻持有的是明文、密文还是掩码，toString 一律脱敏（Q032/BORY-12-0074）
            .append("appSecret", getAppSecret() == null ? null : "******")
            .append("secretVersion", getSecretVersion())
            .append("encryptType", getEncryptType())
            .append("authConfig", getAuthConfig())
            .append("corpId", getCorpId())
            .append("remark", getRemark())
            .append("createBy", getCreateBy())
            .append("gmtCreate", getGmtCreate())
            .append("updateBy", getUpdateBy())
            .append("gmtModified", getGmtModified())
            .append("deleted", getDeleted())
            .toString();
    }
}
