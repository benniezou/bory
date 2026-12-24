package com.bory.gad.base.config.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.gad.base.config.dto.ServiceConfigQuery;
import com.bory.gad.base.config.dto.ServiceConfigUpsertRequest;
import com.bory.gad.base.config.vo.ServiceConfigHistoryVO;
import com.bory.gad.base.config.vo.ServiceConfigVO;

import java.util.List;

/**
 * 行政服务配置服务（GAD-01.09）。
 */
public interface IServiceConfigService {

    IPage<ServiceConfigVO> page(ServiceConfigQuery query);

    ServiceConfigVO detail( Long id);

    List<ServiceConfigHistoryVO> history( Long id);

    String create(ServiceConfigUpsertRequest request, String rawKey);

    void update(ServiceConfigUpsertRequest request, String rawKey);

    void enable( Long id, String rawKey);

    void disable( Long id, String rawKey);

    /**
     * 解析启用配置值；未找到启用配置时抛出 ServiceException。
     * 缺口说明：当前仅按配置键取值，不含工厂级覆盖。
     */
    String resolveValue( String configGroup, String configKey);
}
