package com.bory.fms.asset.service.impl;

import java.util.LinkedHashMap;
import java.util.Map;

import com.bory.fms.asset.domain.AssetItComputer;
import com.bory.fms.asset.domain.AssetServerInfo;
import com.bory.common.exception.ServiceException;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * 硬件配置变更历史的快照口径（电脑档案 / 服务器档案共用）。
 * <p>
 * 只纳入「硬件与运行配置」列，不含归属/审计/状态类字段：状态与归属的变化由流转台账
 * （asset_transfer_log）承载，配置历史只回答「这台机器的配置什么时候被改成什么样」。
 * 两个入口（IT 档案面板保存、服务器台账服务）共用同一口径，避免同一行两种快照形状。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@Component
public class AssetConfigSnapshotSupport
{
    private final ObjectMapper objectMapper;

    public AssetConfigSnapshotSupport(ObjectMapper objectMapper)
    {
        this.objectMapper = objectMapper;
    }

    /** 电脑硬件配置快照 */
    public Map<String, Object> computer(AssetItComputer c)
    {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("hostname", c.getHostname());
        map.put("computerType", c.getComputerType());
        map.put("chassisForm", c.getChassisForm());
        map.put("cpuModel", c.getCpuModel());
        map.put("cpuCores", c.getCpuCores());
        map.put("cpuThreads", c.getCpuThreads());
        map.put("memoryGb", c.getMemoryGb());
        map.put("memoryDetail", c.getMemoryDetail());
        map.put("sysDiskType", c.getSysDiskType());
        map.put("sysDiskGb", c.getSysDiskGb());
        map.put("dataDiskGb", c.getDataDiskGb());
        map.put("gpuModel", c.getGpuModel());
        map.put("motherboard", c.getMotherboard());
        map.put("ipAddress", c.getIpAddress());
        map.put("osVersion", c.getOsVersion());
        return map;
    }

    /** 服务器硬件配置快照（含合并进 asset_server_info 的专业配置列） */
    public Map<String, Object> server(AssetServerInfo s)
    {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("serverName", s.getServerName());
        map.put("serverType", s.getServerType());
        map.put("hostServerId", s.getHostServerId());
        map.put("manufacturer", s.getManufacturer());
        map.put("serverModel", s.getServerModel());
        map.put("cpuModel", s.getCpuModel());
        map.put("cpuCores", s.getCpuCores());
        map.put("cpuSockets", s.getCpuSockets());
        map.put("cpuTotalCores", s.getCpuTotalCores());
        map.put("memorySize", s.getMemorySize());
        map.put("memoryGb", s.getMemoryGb());
        map.put("memoryDetail", s.getMemoryDetail());
        map.put("diskConfig", s.getDiskConfig());
        map.put("storageRaidConfig", s.getStorageRaidConfig());
        map.put("networkConfig", s.getNetworkConfig());
        map.put("powerConfig", s.getPowerConfig());
        map.put("operatingSystem", s.getOperatingSystem());
        map.put("osHypervisor", s.getOsHypervisor());
        map.put("ipAddress", s.getIpAddress());
        map.put("businessIp", s.getBusinessIp());
        map.put("managementIp", s.getManagementIp());
        map.put("oobMgmtIp", s.getOobMgmtIp());
        map.put("hostname", s.getHostname());
        map.put("rackLocation", s.getRackLocation());
        map.put("cabinetNo", s.getCabinetNo());
        map.put("startU", s.getStartU());
        map.put("endU", s.getEndU());
        map.put("rackUnits", s.getRackUnits());
        map.put("formFactor", s.getFormFactor());
        map.put("chassisNo", s.getChassisNo());
        map.put("serverPurpose", s.getServerPurpose());
        map.put("serviceStatus", s.getServiceStatus());
        map.put("runStatus", s.getRunStatus());
        map.put("monitorAgentStatus", s.getMonitorAgentStatus());
        map.put("warrantyLevel", s.getWarrantyLevel());
        map.put("keySpareParts", s.getKeySpareParts());
        map.put("onlineDate", s.getOnlineDate());
        map.put("warrantyEndDate", s.getWarrantyEndDate());
        return map;
    }

    public String toJson(Object snapshot)
    {
        try
        {
            return objectMapper.writeValueAsString(snapshot);
        }
        catch (JacksonException e)
        {
            throw new ServiceException("序列化配置快照失败");
        }
    }
}
