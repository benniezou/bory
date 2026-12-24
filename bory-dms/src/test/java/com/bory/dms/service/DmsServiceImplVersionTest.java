package com.bory.dms.service;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.bory.dms.domain.vo.FileVersionVO;

/**
 * 门面换版/版本列表必须原样委派到版本链服务，业务模块不感知版本表。
 */
class DmsServiceImplVersionTest
{
    @Test
    void facadeDelegatesVersionWriteAndRead()
    {
        FileVersionService versionService = mock(FileVersionService.class);
        List<FileVersionVO> versions = List.of(new FileVersionVO());
        when(versionService.replace("100", "200", "第二版")).thenReturn(versions);
        when(versionService.listVersions("100")).thenReturn(versions);

        DmsService facade = new DmsServiceImpl(null, null, null, null, versionService);

        assertSame(versions, facade.replaceVersion("100", "200", "第二版"));
        assertSame(versions, facade.listVersions("100"));
    }
}
