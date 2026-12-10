package com.bory.print.domain;

import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 打印机注册表 print_printer
 * <p>打印机由本地打印代理（后续迭代）上报或人工登记；agent_code 关联代理、
 * printer_addr 存放代理本机可识别的打印机名/共享路径/网络地址。</p>
 *
 * @author bory
 */
@TableName("print_printer")
public class PrintPrinter extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 启用 */
    public static final String STATUS_ENABLED = "0";

    /** 停用 */
    public static final String STATUS_DISABLED = "1";

    /** 默认打印机 */
    public static final String DEFAULT_YES = "1";

    /** 非默认打印机 */
    public static final String DEFAULT_NO = "0";

    /** 本地打印机（打印代理所在机器） */
    public static final String CONN_LOCAL = "LOCAL";

    /** 共享打印机（Windows 共享路径） */
    public static final String CONN_SHARE = "SHARE";

    /** 网络打印机（IP:PORT / IPP） */
    public static final String CONN_NETWORK = "NETWORK";

    /** 主键ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 打印机编码 */
    private String printerCode;

    /** 打印机名称 */
    private String printerName;

    /** 连接类型：LOCAL/SHARE/NETWORK */
    private String connectionType;

    /** 所属打印代理编码（代理迭代接入前可为空） */
    private String agentCode;

    /** 打印机地址（本机打印机名 / 共享路径 / IP:PORT） */
    private String printerAddr;

    /** 安装位置 */
    private String location;

    /** 是否默认(0否 1是) */
    private String isDefault;

    /** 状态(0启用 1停用) */
    private String status;

    /** 最近心跳时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date lastHeartbeat;

    /** 删除标志(0有效 2已删) */
    @TableLogic
    private Integer delFlag;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getPrinterCode()
    {
        return printerCode;
    }

    public void setPrinterCode(String printerCode)
    {
        this.printerCode = printerCode;
    }

    public String getPrinterName()
    {
        return printerName;
    }

    public void setPrinterName(String printerName)
    {
        this.printerName = printerName;
    }

    public String getConnectionType()
    {
        return connectionType;
    }

    public void setConnectionType(String connectionType)
    {
        this.connectionType = connectionType;
    }

    public String getAgentCode()
    {
        return agentCode;
    }

    public void setAgentCode(String agentCode)
    {
        this.agentCode = agentCode;
    }

    public String getPrinterAddr()
    {
        return printerAddr;
    }

    public void setPrinterAddr(String printerAddr)
    {
        this.printerAddr = printerAddr;
    }

    public String getLocation()
    {
        return location;
    }

    public void setLocation(String location)
    {
        this.location = location;
    }

    public String getIsDefault()
    {
        return isDefault;
    }

    public void setIsDefault(String isDefault)
    {
        this.isDefault = isDefault;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public Date getLastHeartbeat()
    {
        return lastHeartbeat;
    }

    public void setLastHeartbeat(Date lastHeartbeat)
    {
        this.lastHeartbeat = lastHeartbeat;
    }

    public Integer getDelFlag()
    {
        return delFlag;
    }

    public void setDelFlag(Integer delFlag)
    {
        this.delFlag = delFlag;
    }
}
