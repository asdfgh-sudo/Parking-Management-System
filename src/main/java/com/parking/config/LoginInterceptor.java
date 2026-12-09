package com.parking.config;

import com.parking.entity.SysUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录拦截器 + 角色分流：
 * 1. 未登录用户访问业务页面时强制跳转登录页
 * 2. 客户角色(roleId=3)只能访问客户前端 /customer/** 及退出接口，访问管理端页面跳回客户首页
 * 3. 管理员/收费员(roleId=1/2)不允许访问客户前端 /customer/**
 */
@Component
public class LoginInterceptor implements HandlerInterceptor {

    private static final int ROLE_CUSTOMER = 3;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        HttpSession session = request.getSession();
        SysUser loginUser = (SysUser) session.getAttribute("loginUser");
        // 未登录：重定向到登录页
        if (loginUser == null) {
            response.sendRedirect(request.getContextPath() + "/auth/login");
            return false;
        }

        String uri = request.getRequestURI();
        String ctx = request.getContextPath();
        String path = uri.substring(ctx.length());
        boolean isCustomerPath = path.startsWith("/customer/");

        // 客户账号：仅放行客户前端、登录页、退出接口
        if (loginUser.getRoleId() == ROLE_CUSTOMER) {
            if (!isCustomerPath && !path.equals("/auth/logout") && !path.equals("/index")) {
                response.sendRedirect(ctx + "/customer/home");
                return false;
            }
            return true;
        }

        // 管理员 / 收费员：不允许访问客户前端
        if (isCustomerPath) {
            response.sendRedirect(ctx + "/index");
            return false;
        }
        return true;
    }
}
