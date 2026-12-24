package com.bory.dms.handler;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;

/**
 * 业务适配器注册中心：按业务类型路由到唯一 Handler，重复注册直接启动失败。
 */
@Component
public class FileBusinessHandlerRegistry
{
    private final Map<String, FileBusinessHandler> handlers;

    public FileBusinessHandlerRegistry(List<FileBusinessHandler> handlerList)
    {
        Map<String, FileBusinessHandler> map = new HashMap<>();
        if (handlerList != null)
        {
            for (FileBusinessHandler handler : handlerList)
            {
                String type = handler.getBusinessType();
                if (type == null || type.trim().isEmpty())
                {
                    throw new IllegalStateException("文件业务类型不能为空：" + handler.getClass().getName());
                }
                if (map.containsKey(type))
                {
                    throw new IllegalStateException("重复注册文件业务类型：" + type);
                }
                map.put(type, handler);
            }
        }
        this.handlers = Collections.unmodifiableMap(map);
    }

    public FileBusinessHandler getHandler(String businessType)
    {
        FileBusinessHandler handler = businessType == null ? null : handlers.get(businessType);
        if (handler == null)
        {
            throw new FileException(FileErrorCode.BUSINESS_TYPE_NOT_SUPPORTED);
        }
        return handler;
    }

    public boolean hasHandler(String businessType)
    {
        return businessType != null && handlers.containsKey(businessType);
    }

    public Map<String, FileBusinessHandler> getHandlers()
    {
        return handlers;
    }
}
