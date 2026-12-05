package com.bory.asset.service.impl;

import com.bory.asset.domain.AssetServerConfigHistory;
import com.bory.asset.domain.AssetServerDisk;
import com.bory.asset.domain.AssetServerInfo;
import com.bory.asset.domain.AssetServerNetwork;
import com.bory.asset.domain.AssetServerService;
import com.bory.asset.domain.dto.AssetServerSaveDTO;
import com.bory.asset.mapper.AssetServerConfigHistoryMapper;
import com.bory.asset.mapper.AssetServerDiskMapper;
import com.bory.asset.mapper.AssetServerInfoMapper;
import com.bory.asset.mapper.AssetServerNetworkMapper;
import com.bory.asset.mapper.AssetServerServiceMapper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 服务器台账 Service 单元测试
 *
 * @author bory
 */
@ExtendWith(MockitoExtension.class)
class AssetServerInfoServiceImplTest {

    @Mock
    private AssetServerInfoMapper serverMapper;
    @Mock
    private AssetServerConfigHistoryMapper configHistoryMapper;
    @Mock
    private AssetServerDiskMapper diskMapper;
    @Mock
    private AssetServerNetworkMapper networkMapper;
    @Mock
    private AssetServerServiceMapper serviceMapper;

    private AssetServerInfoServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AssetServerInfoServiceImpl(
                serverMapper,
                configHistoryMapper,
                diskMapper,
                networkMapper,
                serviceMapper,
                new ObjectMapper()
        );
    }

    @Test
    @DisplayName("新建服务器：主表与磁盘/网络/服务子表各写一次，并落一条初始配置历史")
    void createServer_shouldInsertMainAndChildrenAndConfigHistory() {
        when(serverMapper.selectCount(any())).thenReturn(0L);
        doAnswer(invocation -> {
            AssetServerInfo s = invocation.getArgument(0);
            s.setId(1001L);
            return 1;
        }).when(serverMapper).insert(any(AssetServerInfo.class));

        AssetServerInfo info = new AssetServerInfo();
        info.setAssetId(2001L);
        info.setServerCode("SRV-001");
        info.setServerName("ERP生产主库");
        info.setServerType("PHYSICAL");
        info.setServiceStatus("RUNNING");

        AssetServerDisk disk = new AssetServerDisk();
        disk.setDiskName("/dev/nvme0n1");
        disk.setCapacityGb(new BigDecimal("1024.00"));

        AssetServerNetwork net = new AssetServerNetwork();
        net.setNicName("eth0");
        net.setIpAddress("10.10.1.10");

        AssetServerService svc = new AssetServerService();
        svc.setServiceName("MySQL 8.0");
        svc.setPort(3306);

        AssetServerSaveDTO dto = new AssetServerSaveDTO();
        dto.setServer(info);
        dto.setDisks(Collections.singletonList(disk));
        dto.setNetworks(Collections.singletonList(net));
        dto.setServices(Collections.singletonList(svc));

        Long id = service.createServer(dto);

        assertEquals(1001L, id);
        verify(serverMapper, times(1)).insert(any(AssetServerInfo.class));
        verify(diskMapper, times(1)).insert(any(AssetServerDisk.class));
        verify(networkMapper, times(1)).insert(any(AssetServerNetwork.class));
        verify(serviceMapper, times(1)).insert(any(AssetServerService.class));
        verify(configHistoryMapper, times(1)).insert(any(AssetServerConfigHistory.class));
    }

    @Test
    @DisplayName("更新服务器：乐观锁更新 0 行时抛 ServiceException(409)，且不写配置历史")
    void updateServer_whenOptimisticLockConflict_shouldThrowServiceException() {
        AssetServerInfo existing = new AssetServerInfo();
        existing.setId(1001L);
        existing.setVersion(2);
        when(serverMapper.selectById(1001L)).thenReturn(existing);
        // 模拟 OptimisticLockerInnerInterceptor 的冲突表现：WHERE version = 2 匹配 0 行
        when(serverMapper.updateById(any(AssetServerInfo.class))).thenReturn(0);

        AssetServerInfo incoming = new AssetServerInfo();
        incoming.setId(1001L);
        incoming.setVersion(1);
        AssetServerSaveDTO dto = new AssetServerSaveDTO();
        dto.setServer(incoming);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.updateServer(dto));
        assertEquals(HttpStatus.CONFLICT, ex.getCode());
        assertTrue(ex.getMessage().contains("服务器台账"));
        verify(serverMapper, times(1)).updateById(any(AssetServerInfo.class));
        verifyNoInteractions(configHistoryMapper);
    }
}
