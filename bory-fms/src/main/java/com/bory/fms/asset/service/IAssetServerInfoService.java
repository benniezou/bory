package com.bory.fms.asset.service;

import com.bory.fms.asset.domain.dto.AssetServerSaveDTO;
import com.bory.fms.asset.domain.AssetServerConfigHistory;
import com.bory.fms.asset.domain.AssetServerDisk;
import com.bory.fms.asset.domain.AssetServerInfo;
import com.bory.fms.asset.domain.AssetServerNetwork;
import com.bory.fms.asset.domain.AssetServerService;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;

/**
 * 服务器台账 Service 接口
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IAssetServerInfoService {
    List<AssetServerInfo> listServers(AssetServerInfo query);
    IPage<AssetServerInfo> pageServers(Page<AssetServerInfo> page, AssetServerInfo query);
    AssetServerInfo getServerById(Long id);
    AssetServerSaveDTO getServerBundle(Long id);
    Long createServer(AssetServerSaveDTO dto);
    boolean updateServer(AssetServerSaveDTO dto);
    boolean deleteServers(List<Long> ids);
    List<AssetServerConfigHistory> listConfigHistory(Long serverId);
    List<AssetServerDisk> listDisks(Long serverId);
    List<AssetServerNetwork> listNetworks(Long serverId);
    List<AssetServerService> listServices(Long serverId);
}
