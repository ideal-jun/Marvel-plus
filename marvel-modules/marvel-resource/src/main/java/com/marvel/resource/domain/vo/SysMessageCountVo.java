package com.marvel.resource.domain.vo;

/** 收件箱可见消息统计，最后一条消息的 ID 用于限定本次清空范围。 */
public record SysMessageCountVo(String category, long total, long unread, Long lastId) {
}
