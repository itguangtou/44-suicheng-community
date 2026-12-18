package com.itguangtou.constant;

/**
 * 全局提示信息常量
 */
public final class MessageConstants {

    private MessageConstants() {
    }

    public static final String USER_NOT_EXIST = "用户不存在";
    public static final String USER_DISABLED = "账号已被禁用，请联系物业管理员";
    public static final String LOGIN_SUCCESS = "登录成功";
    public static final String LOGIN_EXPIRED = "登录状态已过期，请重新登录";
    public static final String PASSWORD_ERROR = "账号或密码错误";
    public static final String PARAM_ERROR = "请求参数不合法";
    public static final String NO_PERMISSION = "暂无操作权限";
    public static final String DATA_NOT_EXIST = "数据不存在";
    public static final String SYSTEM_ERROR = "系统繁忙，请稍后再试";
    public static final String WX_LOGIN_FAILED = "微信登录凭证校验失败";
}
