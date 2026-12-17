package com.bory.system.service.impl;

import java.util.Date;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.system.domain.DeleteLog;
import com.bory.system.mapper.DeleteLogMapper;
import com.bory.system.service.IDeleteLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/**
 * 统一删除日志服务实现。
 *
 * @author bory
 * @date 2026-12-12
 */
@Service
public class DeleteLogServiceImpl implements IDeleteLogService
{
    private static final Logger LOGGER = LoggerFactory.getLogger(DeleteLogServiceImpl.class);

    @Autowired
    private DeleteLogMapper deleteLogMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public void record(String module, String bizType, Long bizId, String bizCode,
            Object beforeSnapshot, String reason, String operator)
    {
        DeleteLog log = new DeleteLog();
        log.setModule(module);
        log.setBizType(bizType);
        log.setBizId(bizId);
        log.setBizCode(bizCode);
        log.setBeforeSnapshot(toJson(beforeSnapshot));
        log.setReason(reason);
        log.setOperator(StringUtils.isNotEmpty(operator)
                ? operator : currentOperator(module, bizType, bizId));
        log.setOperateTime(new Date());
        deleteLogMapper.insert(log);
    }

    private String toJson(Object snapshot)
    {
        if (snapshot == null)
        {
            return null;
        }
        if (snapshot instanceof String text)
        {
            return text;
        }
        try
        {
            return objectMapper.writeValueAsString(snapshot);
        }
        catch (Exception e)
        {
            // 快照序列化失败不能静默丢审计：抛出后业务删除一并回滚
            throw new ServiceException("删除日志快照序列化失败：" + e.getMessage());
        }
    }

    private String currentOperator(String module, String bizType, Long bizId)
    {
        try
        {
            return SecurityUtils.getUsername();
        }
        catch (Exception e)
        {
            // 异步任务/无登录上下文：保留删除事实，身份按 SYSTEM 登记
            LOGGER.warn("获取当前登录账号失败，删除日志操作人回退为 SYSTEM：module={}, bizType={}, bizId={}",
                    module, bizType, bizId, e);
            return "SYSTEM";
        }
    }
}
