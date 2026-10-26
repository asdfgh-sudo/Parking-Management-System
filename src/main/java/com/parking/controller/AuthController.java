package com.parking.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.parking.entity.SysUser;
import com.parking.mapper.SysUserMapper;
import com.parking.util.Msg;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/auth")
public class AuthController {

    @Autowired
    private SysUserMapper userMapper;

    // 登录页
    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    // 登录提交
    @PostMapping("/doLogin")
    public String doLogin(String username, String password, HttpSession session, Model model) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username)
                .eq(SysUser::getStatus, 1));
        if (user == null || !password.equals(user.getPassword())) {
            model.addAttribute("msg", "账号或密码错误");
            return "login";
        }
        session.setAttribute("loginUser", user);
        // 客户账号登录后进入客户前端，管理员/收费员进入管理端首页
        if (user.getRoleId() == 3) {
            return "redirect:/customer/home";
        }
        return "redirect:/index";
    }

    // 退出登录
    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/auth/login";
    }

    // 客户注册页
    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    // 客户注册提交（注册账号固定为客户角色 roleId=3）
    @PostMapping("/doRegister")
    public String doRegister(String username, String realName, String password, String confirmPassword,
                             RedirectAttributes ra) {
        if (username == null || username.trim().length() < 3 || username.trim().length() > 30) {
            ra.addFlashAttribute("msg", "用户名长度需为 3-30 个字符");
            return "redirect:/auth/register";
        }
        if (password == null || password.length() < 6 || password.length() > 20) {
            ra.addFlashAttribute("msg", "密码长度需为 6-20 个字符");
            return "redirect:/auth/register";
        }
        if (!password.equals(confirmPassword)) {
            ra.addFlashAttribute("msg", "两次输入的密码不一致");
            return "redirect:/auth/register";
        }
        if (realName == null || realName.trim().isEmpty()) {
            ra.addFlashAttribute("msg", "请填写姓名");
            return "redirect:/auth/register";
        }
        username = username.trim();
        // 用户名唯一校验
        SysUser exist = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username));
        if (exist != null) {
            ra.addFlashAttribute("msg", "该账号已存在");
            return "redirect:/auth/register";
        }
        SysUser newUser = new SysUser();
        newUser.setUsername(username);
        newUser.setPassword(password);
        newUser.setRealName(realName.trim());
        newUser.setRoleId(3); // 客户角色
        newUser.setStatus(1);
        userMapper.insert(newUser);
        ra.addFlashAttribute("regMsg", "注册成功，请登录");
        return "redirect:/auth/login";
    }

    // 用户管理（管理员权限）
    @GetMapping("/userList")
    public String userList(Model model, HttpSession session) {
    	SysUser user = (SysUser) session.getAttribute("loginUser");
    	// 先判断是否登录，再判断角色
    	if (user == null || user.getRoleId() != 1) {
    	    return "redirect:/index";
    	}
        model.addAttribute("list", userMapper.selectList(null));
        return "user/list";
    }

    // 新增用户（管理员权限）
    @PostMapping("/userAdd")
    public String userAdd(String username, String password, String realName, Integer roleId, HttpSession session) {
        SysUser loginUser = (SysUser) session.getAttribute("loginUser");
        if (loginUser == null || loginUser.getRoleId() != 1) {
            return "redirect:/index";
        }
        // 账号重名校验
        SysUser exist = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username));
        if (exist != null) {
            return Msg.redirect("/auth/userList", "账号已存在");
        }
        SysUser newUser = new SysUser();
        newUser.setUsername(username);
        newUser.setPassword(password == null || password.isEmpty() ? "123456" : password);
        newUser.setRealName(realName);
        newUser.setRoleId(roleId == null ? 2 : roleId);
        newUser.setStatus(1);
        userMapper.insert(newUser);
        return Msg.redirect("/auth/userList", "用户添加成功");
    }

    // 启用 / 禁用账号（管理员权限）
    @GetMapping("/userStatus/{id}/{status}")
    public String userStatus(@PathVariable Integer id, @PathVariable Integer status, HttpSession session) {
        SysUser loginUser = (SysUser) session.getAttribute("loginUser");
        if (loginUser == null || loginUser.getRoleId() != 1) {
            return "redirect:/index";
        }
        // 禁止禁用自己
        if (id.equals(loginUser.getUserId())) {
            return Msg.redirect("/auth/userList", "不能操作当前登录账号");
        }
        SysUser target = new SysUser();
        target.setUserId(id);
        target.setStatus(status == 1 ? 1 : 0);
        userMapper.updateById(target);
        return "redirect:/auth/userList";
    }

    // 删除账号（管理员权限）
    @GetMapping("/userDelete/{id}")
    public String userDelete(@PathVariable Integer id, HttpSession session) {
        SysUser loginUser = (SysUser) session.getAttribute("loginUser");
        if (loginUser == null || loginUser.getRoleId() != 1) {
            return "redirect:/index";
        }
        if (id.equals(loginUser.getUserId())) {
            return Msg.redirect("/auth/userList", "不能删除当前登录账号");
        }
        userMapper.deleteById(id);
        return "redirect:/auth/userList";
    }
}
