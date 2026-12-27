package com.itguangtou.pojo.vo;

public record NoticeVo(String id, String title, String type, String content, boolean top,
                       String time, int read, int total, String servicePhone,
                       int remindCount, String lastRemindTime) {
}
