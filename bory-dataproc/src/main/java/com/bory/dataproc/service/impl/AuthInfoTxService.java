package com.bory.dataproc.service.impl;

import java.util.List;
import java.util.Objects;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.dataproc.domain.AuthDefinition;
import com.bory.dataproc.mapper.AuthDefinitionMapper;
import com.bory.dataproc.mapper.AuthInfoMapper;
import com.bory.dataproc.service.IAuthDefinitionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 应用信息删除事务服务：
 * 应用逻辑删除、接口定义级联删除（含历史同名物理清理）与参数逻辑删除在同一事务内提交或回滚。
 */
@Service
public class AuthInfoTxService
{
    private final AuthInfoMapper apiAppMapper;

    private final AuthDefinitionMapper definitionMapper;

    private final IAuthDefinitionService definitionService;

    public AuthInfoTxService(AuthInfoMapper apiAppMapper,
                             AuthDefinitionMapper definitionMapper,
                             IAuthDefinitionService definitionService)
    {
        this.apiAppMapper = apiAppMapper;
        this.definitionMapper = definitionMapper;
        this.definitionService = definitionService;
    }

    @Transactional(rollbackFor = Exception.class)
    public int deleteApiAppByIds(Long[] ids)
    {
        List<AuthDefinition> definitions = definitionMapper.selectList(
                new LambdaQueryWrapper<AuthDefinition>()
                        .in(AuthDefinition::getAppId, List.of(ids)));
        if (!definitions.isEmpty())
        {
            Long[] defIds = definitions.stream()
                    .map(AuthDefinition::getId)
                    .filter(Objects::nonNull)
                    .toArray(Long[]::new);
            if (defIds.length > 0)
            {
                definitionService.deleteDefinitionByIds(defIds);
            }
        }
        return apiAppMapper.deleteByIds(List.of(ids));
    }
}
