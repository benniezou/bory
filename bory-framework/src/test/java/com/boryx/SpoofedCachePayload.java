package com.boryx;

/**
 * 测试夹具：类名以 com.bory 开头但不属于 com.bory. 包，用于验证白名单不按裸前缀放行。
 */
public class SpoofedCachePayload
{
    private String marker;

    public String getMarker()
    {
        return marker;
    }

    public void setMarker(String marker)
    {
        this.marker = marker;
    }
}
