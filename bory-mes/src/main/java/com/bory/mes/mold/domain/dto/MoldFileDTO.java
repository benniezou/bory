package com.bory.mes.mold.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 模具附件元数据入参（design §4.2.3）
 * <p>
 * 文件本体已由项目通用上传接口存储，这里只落元数据；
 * fileCategory 取值 DRAWING/PHOTO/MANUAL/OTHER（可空）。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldFileDTO
{
    /** 文件名称 */
    @NotBlank(message = "文件名称不能为空")
    @Size(max = 255, message = "文件名称长度不能超过255")
    private String fileName;

    /** 文件存储地址（上传接口返回） */
    @NotBlank(message = "文件地址不能为空")
    @Size(max = 1000, message = "文件地址长度不能超过1000")
    private String fileUrl;

    /** 扩展名/MIME */
    @Size(max = 50, message = "文件类型长度不能超过50")
    private String fileType;

    /** 分类：DRAWING/PHOTO/MANUAL/OTHER */
    @Size(max = 30, message = "文件分类长度不能超过30")
    private String fileCategory;

    /** 文件大小(字节) */
    private Long fileSize;

    /** 文件版本号 */
    @Size(max = 50, message = "版本号长度不能超过50")
    private String versionNo;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过500")
    private String remark;

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }

    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }

    public String getFileCategory() { return fileCategory; }
    public void setFileCategory(String fileCategory) { this.fileCategory = fileCategory; }

    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }

    public String getVersionNo() { return versionNo; }
    public void setVersionNo(String versionNo) { this.versionNo = versionNo; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
