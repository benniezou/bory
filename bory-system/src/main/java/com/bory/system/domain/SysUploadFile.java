package com.bory.system.domain;

import java.io.Serializable;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 通用上传文件登记表 sys_upload_file（BORY-12-0066）。
 * <p>
 * /common/upload(s) 上传的文件在此登记归属（owner/部门/业务类型），
 * 通用下载端点据此做归属校验，替代"按服务端路径直取"。
 * 只增不改：不暴露更新/删除入口；文件物理清理由各业务域负责。
 * 本表不继承 BaseEntity（无 update 语义），登记人取 createBy 列。
 * </p>
 *
 * @author bory
 * @date 2026-12-22
 */
@TableName("sys_upload_file")
public class SysUploadFile implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 文件ID，雪花算法生成 */
    @TableId(value = "file_id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fileId;

    /** 资源访问路径（含 /profile 前缀，如 /profile/upload/2026-12-22/xxx.png），唯一 */
    private String resourcePath;

    /** 上传时的原始文件名 */
    private String originalName;

    /** 业务类型：common=通用暂存；业务域接入后可细化（AVATAR/ATTACHMENT 等） */
    private String businessType;

    /** 归属用户ID（上传者） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerUserId;

    /** 归属部门ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerDeptId;

    /** 登记人账号 */
    private String createBy;

    /** 登记时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    public Long getFileId()
    {
        return fileId;
    }

    public void setFileId(Long fileId)
    {
        this.fileId = fileId;
    }

    public String getResourcePath()
    {
        return resourcePath;
    }

    public void setResourcePath(String resourcePath)
    {
        this.resourcePath = resourcePath;
    }

    public String getOriginalName()
    {
        return originalName;
    }

    public void setOriginalName(String originalName)
    {
        this.originalName = originalName;
    }

    public String getBusinessType()
    {
        return businessType;
    }

    public void setBusinessType(String businessType)
    {
        this.businessType = businessType;
    }

    public Long getOwnerUserId()
    {
        return ownerUserId;
    }

    public void setOwnerUserId(Long ownerUserId)
    {
        this.ownerUserId = ownerUserId;
    }

    public Long getOwnerDeptId()
    {
        return ownerDeptId;
    }

    public void setOwnerDeptId(Long ownerDeptId)
    {
        this.ownerDeptId = ownerDeptId;
    }

    public String getCreateBy()
    {
        return createBy;
    }

    public void setCreateBy(String createBy)
    {
        this.createBy = createBy;
    }

    public Date getCreateTime()
    {
        return createTime;
    }

    public void setCreateTime(Date createTime)
    {
        this.createTime = createTime;
    }
}
