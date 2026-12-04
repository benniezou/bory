package com.bory.common.core.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serializable;

/**
 * 用户简要信息（用于列表回显创建人/更新人）
 *
 * @author bory
 */
public class UserInfo implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 用户ID */
    
    @JsonSerialize(using = ToStringSerializer.class)

    private Long id;

    /** 中文名称 */
    private String name;

    /** 头像 */
    private String avatar;

    public UserInfo() {}

    public UserInfo(Long id, String name, String avatar)
    {
        this.id = id;
        this.name = name;
        this.avatar = avatar;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAvatar() { return avatar; }
    public void setAvatar(String avatar) { this.avatar = avatar; }
}
