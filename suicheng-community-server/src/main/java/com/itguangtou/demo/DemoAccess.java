package com.itguangtou.demo;

import com.itguangtou.controller.AuthController;
import com.itguangtou.controller.DemoController;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@Profile("demo & dev & !prod")
@RequiredArgsConstructor
public class DemoAccess implements HandlerInterceptor {
    private final DemoDirectory directory;
    @Override public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler){
        if("OPTIONS".equals(request.getMethod()) || !(handler instanceof HandlerMethod h))return true;
        response.setHeader("Cache-Control","no-store");
        if(h.getBeanType()==DemoController.class)return true;
        if(h.getBeanType()==AuthController.class && !"me".equals(h.getMethod().getName()))throw DemoDirectory.expired();
        String header=request.getHeader("Authorization");
        if(header==null||!header.startsWith("Bearer "))throw DemoDirectory.expired();
        var session=directory.require(header.substring(7));
        request.setAttribute(DemoContext.Identity.class.getName(),
                new DemoContext.Identity(session.persona().principal(),session.persona().type()));
        DemoContext.enter(session.catalog());
        return true;
    }
    @Override public void afterCompletion(HttpServletRequest request,HttpServletResponse response,Object handler,Exception e){
        DemoContext.leave();
    }
}
