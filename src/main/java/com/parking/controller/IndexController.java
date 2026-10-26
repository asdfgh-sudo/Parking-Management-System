package com.parking.controller;

import com.parking.entity.SysUser;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class IndexController {

    private static final int ROLE_CUSTOMER = 3;

    // 系统首页（登录后跳转目标；客户角色跳转客户首页）
    @GetMapping("/index")
    public String index(HttpSession session) {
        SysUser user = (SysUser) session.getAttribute("loginUser");
        if (user != null && user.getRoleId() == ROLE_CUSTOMER) {
            return "redirect:/customer/home";
        }
        return "index";
    }
}
