package com.bory.erp.common.idempotency;

public class IdempotencyConflictException extends RuntimeException
{
    private static final long serialVersionUID = 1L;

    private final String code;

    public IdempotencyConflictException(String code, String message)
    {
        super(message);
        this.code = code;
    }

    public String getCode()
    {
        return code;
    }
}
