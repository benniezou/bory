package com.bory.gad.asset.domain.vo;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 资产时间线条目（design §6：变更/点检/维修/折旧/报废）
 * <p>
 * bizType 取值：CHANGE/INSPECTION/REPAIR/DEPRECIATION/SCRAP；
 * bizNo 为各台账单号（折旧取期间 YYYY-MM）；occurTime 统一为业务发生时间，列表按它倒序。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetTimelineVO
{
    /** 业务类型：CHANGE/INSPECTION/REPAIR/DEPRECIATION/SCRAP */
    private String bizType;

    /** 业务单号（折旧为期间 YYYY-MM） */
    private String bizNo;

    /** 标题 */
    private String title;

    /** 内容摘要 */
    private String content;

    /** 发生时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime occurTime;

    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }

    public String getBizNo() { return bizNo; }
    public void setBizNo(String bizNo) { this.bizNo = bizNo; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public LocalDateTime getOccurTime() { return occurTime; }
    public void setOccurTime(LocalDateTime occurTime) { this.occurTime = occurTime; }
}
