package com.parking.util;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 重定向消息工具：将中文 msg 进行百分号编码后再拼入 Location，
 * 避免 HTTP 响应头含非 ASCII 字符被 Tomcat 判定为无效并剥离。
 */
public final class Msg {

    private Msg() {
    }

    public static String redirect(String path, String msg) {
        return "redirect:" + path + "?msg=" + URLEncoder.encode(msg, StandardCharsets.UTF_8);
    }
}
