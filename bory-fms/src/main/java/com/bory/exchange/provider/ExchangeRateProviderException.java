package com.bory.exchange.provider;

/**
 * 汇率数据源调用异常。
 * <p>
 * 与业务 ServiceException 区分：本异常只表达「这一次外部接口调用失败」，
 * 同步流程会把它转成明细 FAILED 记录，而不是中断整批。
 * </p>
 *
 * @author bory
 */
public class ExchangeRateProviderException extends RuntimeException
{
    private static final long serialVersionUID = 1L;

    public ExchangeRateProviderException(String message)
    {
        super(message);
    }

    public ExchangeRateProviderException(String message, Throwable cause)
    {
        super(message, cause);
    }
}
