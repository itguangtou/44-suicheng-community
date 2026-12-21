package com.itguangtou.interceptor;

import cn.hutool.core.util.StrUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 请求日志记录拦截器
 */
@Slf4j
@Component
public class LogInterceptor implements HandlerInterceptor {

    private static final String START_TIME_ATTR = "_req_start_time";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute(START_TIME_ATTR, System.currentTimeMillis());
        String query = request.getQueryString();
        String fullUri = StrUtil.isNotBlank(query) ? request.getRequestURI() + "?" + query : request.getRequestURI();
        log.info("==> {} {}", request.getMethod(), fullUri);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        Object start = request.getAttribute(START_TIME_ATTR);
        long cost = start instanceof Long ? (System.currentTimeMillis() - (Long) start) : 0L;
        log.info("<== {} {} status={} cost={}ms", request.getMethod(), request.getRequestURI(), response.getStatus(), cost);
    }
}
