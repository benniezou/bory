package com.bory.material.domain;

import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import org.springframework.format.annotation.DateTimeFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 物料图纸档案实体，对应数据库表 material_drawing
 * <p>
 * 一张图纸按 (material_id, drawing_no) 归组，每个版本一行，uk_mat_drawing_ver 保证
 * 同物料同图纸号下版本号唯一；is_current 标记该图纸当前生效的版本，同一组内最多一条为 1。
 * 文件本身落在文件存储里，本表只存定位信息（storage_type/bucket_name/file_key）与
 * 完整性信息（file_md5/file_size）。
 * 删除是逻辑删除（del_flag：0 存在 / 2 删除），与全局配置口径一致。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
@TableName("material_drawing")
public class MaterialDrawing extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 关联物料主表ID（material.id） */
    @NotNull(message = "物料ID不能为空")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 图纸编号，同一物料下按该编号归组 */
    @NotBlank(message = "图纸编号不能为空")
    @Size(max = 64, message = "图纸编号长度不能超过64个字符")
    private String drawingNo;

    /** 图纸名称 */
    @NotBlank(message = "图纸名称不能为空")
    @Size(max = 128, message = "图纸名称长度不能超过128个字符")
    private String drawingName;

    /** 图纸类型：1二维工程图 2三维模型图 3装配图 4规格书/检具图 */
    @Pattern(regexp = "[1234]", message = "图纸类型只能是1（二维工程图）、2（三维模型图）、3（装配图）或4（规格书/检具图）")
    private String drawingType;

    /** 图纸版本（如 A0、A1、V1.0） */
    @NotBlank(message = "图纸版本不能为空")
    @Size(max = 32, message = "图纸版本长度不能超过32个字符")
    private String drawingVersion;

    /** 是否当前生效版本：0否，1是 */
    @Pattern(regexp = "[01]", message = "当前版本标志只能是0（否）或1（是）")
    private String isCurrent;

    /** 状态：0草稿 1生效 2已作废/归档 */
    @Pattern(regexp = "[012]", message = "图纸状态只能是0（草稿）、1（生效）或2（已作废/归档）")
    private String status;

    /** 生效日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private Date effectiveDate;

    /** 原始文件名 */
    @Size(max = 255, message = "原始文件名长度不能超过255个字符")
    private String fileName;

    /** 文件扩展名（小写，不含点） */
    @Size(max = 32, message = "文件扩展名长度不能超过32个字符")
    private String fileExt;

    /** 文件大小（字节） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fileSize;

    /** 存储方式：LOCAL本地 MINIO OSS S3（当前仅实现 LOCAL） */
    private String storageType;

    /** 存储桶/根目录标识 */
    private String bucketName;

    /** 对象存储路径/Key或相对路径 */
    private String fileKey;

    /** 文件MD5校验值 */
    private String fileMd5;

    /** 删除标志：0存在，2删除（库列 del_flag，取值域走全局 logic-delete-value） */
    @TableField("del_flag")
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getDrawingNo() { return drawingNo; }
    public void setDrawingNo(String drawingNo) { this.drawingNo = drawingNo; }

    public String getDrawingName() { return drawingName; }
    public void setDrawingName(String drawingName) { this.drawingName = drawingName; }

    public String getDrawingType() { return drawingType; }
    public void setDrawingType(String drawingType) { this.drawingType = drawingType; }

    public String getDrawingVersion() { return drawingVersion; }
    public void setDrawingVersion(String drawingVersion) { this.drawingVersion = drawingVersion; }

    public String getIsCurrent() { return isCurrent; }
    public void setIsCurrent(String isCurrent) { this.isCurrent = isCurrent; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Date getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(Date effectiveDate) { this.effectiveDate = effectiveDate; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getFileExt() { return fileExt; }
    public void setFileExt(String fileExt) { this.fileExt = fileExt; }

    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }

    public String getStorageType() { return storageType; }
    public void setStorageType(String storageType) { this.storageType = storageType; }

    public String getBucketName() { return bucketName; }
    public void setBucketName(String bucketName) { this.bucketName = bucketName; }

    public String getFileKey() { return fileKey; }
    public void setFileKey(String fileKey) { this.fileKey = fileKey; }

    public String getFileMd5() { return fileMd5; }
    public void setFileMd5(String fileMd5) { this.fileMd5 = fileMd5; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("materialId", getMaterialId())
                .append("drawingNo", getDrawingNo())
                .append("drawingName", getDrawingName())
                .append("drawingType", getDrawingType())
                .append("drawingVersion", getDrawingVersion())
                .append("isCurrent", getIsCurrent())
                .append("status", getStatus())
                .append("effectiveDate", getEffectiveDate())
                .append("fileName", getFileName())
                .append("fileExt", getFileExt())
                .append("fileSize", getFileSize())
                .append("storageType", getStorageType())
                .append("bucketName", getBucketName())
                .append("fileKey", getFileKey())
                .append("fileMd5", getFileMd5())
                .append("delFlag", getDelFlag())
                .append("createBy", getCreateBy())
                .append("gmtCreate", getGmtCreate())
                .append("updateBy", getUpdateBy())
                .append("gmtModified", getGmtModified())
                .toString();
    }
}
