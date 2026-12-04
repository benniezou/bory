package com.bory.common.exception.file;

import com.bory.common.exception.base.BaseException;

/**
 * 文件信息异常类
 * 
 * @author bory
 */
public class FileException extends BaseException
{
    private static final long serialVersionUID = 1L;

    public FileException(String code, Object[] args)
    {
        super("file", code, args, null);
    }

}
