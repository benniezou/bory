package com.bory.sop.domain.dto;


/**
 * 查看上报请求（§3.1.11 日聚合；employee_id 一律服务端解析身份，不接受前端提交，W04）。
 */
public class SopViewRequest
{

    /** 查看的版本ID（按版本快照读取，禁按 sopId 取当前内容，W08） */
    private Long versionId;

    /** WORKSTATION/APP/PC，缺省 WORKSTATION */
    private String channel;

    /** 工位/设备维度（设备级浏览须非空，两键分离 FE-G30/D15） */
    private Long workstationSiteId;

    /** 触发匹配工单上下文（可空） */
    private Long moId;

    /** 触发匹配工序序号（可空） */
    private Integer operationSeq;

    public Long getVersionId()
    {
        return versionId;
    }

    public void setVersionId(Long versionId)
    {
        this.versionId = versionId;
    }

    public String getChannel()
    {
        return channel;
    }

    public void setChannel(String channel)
    {
        this.channel = channel;
    }

    public Long getWorkstationSiteId()
    {
        return workstationSiteId;
    }

    public void setWorkstationSiteId(Long workstationSiteId)
    {
        this.workstationSiteId = workstationSiteId;
    }

    public Long getMoId()
    {
        return moId;
    }

    public void setMoId(Long moId)
    {
        this.moId = moId;
    }

    public Integer getOperationSeq()
    {
        return operationSeq;
    }

    public void setOperationSeq(Integer operationSeq)
    {
        this.operationSeq = operationSeq;
    }
}
