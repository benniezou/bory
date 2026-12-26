package com.bory.eam.mold.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bory.common.exception.ServiceException;
import com.bory.common.port.SiteRefQueryPort;
import com.bory.common.port.SiteRefQueryPort.SiteRef;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 模具存放地点经 bory-common SiteRefQueryPort 只读读取（B7 解除 gad.site 直连）。
 */
@ExtendWith(MockitoExtension.class)
class MoldSiteSupportTest
{
    @Mock
    private SiteRefQueryPort siteRefQueryPort;

    @InjectMocks
    private MoldSiteSupport support;

    @Test
    void buildFullPathNameFollowsNodePath()
    {
        when(siteRefQueryPort.findById(1L))
                .thenReturn(new SiteRef(1L, "S01", "厂区", "ENABLED", "PLANT", "/0/1/"));
        when(siteRefQueryPort.findById(10L))
                .thenReturn(new SiteRef(10L, "S10", "A区", "ENABLED", "WORKSHOP", "/0/1/10/"));

        SiteRef site = new SiteRef(10L, "S10", "A区", "ENABLED", "WORKSHOP", "/0/1/10/");

        assertEquals("厂区/A区", support.buildFullPathName(site));
        verify(siteRefQueryPort).findById(1L);
        verify(siteRefQueryPort).findById(10L);
    }

    @Test
    void buildFullPathNameFallsBackToOwnNameWhenNoParentResolved()
    {
        when(siteRefQueryPort.findById(99L)).thenReturn(null);

        SiteRef site = new SiteRef(99L, "S99", "临时区", "ENABLED", "WORKSHOP", "/0/99/");

        assertEquals("临时区", support.buildFullPathName(site));
    }

    @Test
    void requireEnabledSiteRejectsMissingAndDisabled()
    {
        when(siteRefQueryPort.findById(2L)).thenReturn(null);

        assertThrows(ServiceException.class, () -> support.requireEnabledSite(2L));
        assertThrows(ServiceException.class, () -> support.requireEnabledSite(null));
    }

    @Test
    void requireEnabledSiteRejectsDisabled()
    {
        when(siteRefQueryPort.findById(3L))
                .thenReturn(new SiteRef(3L, "S03", "旧车间", "DISABLED", "WORKSHOP", "/0/3/"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> support.requireEnabledSite(3L));
        assertEquals("存放地点已停用：旧车间", ex.getMessage());
    }
}
