package com.itguangtou.exception;

import com.itguangtou.enums.ResultCodeEnum;
import lombok.Getter;

/**
 * 自定义系统异常
 */
@Getter
public class SystemException extends RuntimeException {

    private final Integer code;

    public SystemException(String message) {
        super(message);
        this.code = ResultCodeEnum.SYSTEM_ERROR.getCode();
    }

    public SystemException(String message, Throwable cause) {
        super(message, cause);
        this.code = ResultCodeEnum.SYSTEM_ERROR.getCode();
    }

    public SystemException(ResultCodeEnum resultCodeEnum, Throwable cause) {
        super(resultCodeEnum.getMsg(), cause);
        this.code = resultCodeEnum.getCode();
    }
}
