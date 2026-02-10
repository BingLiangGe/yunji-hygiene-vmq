package com.yunji.hygiene.entity.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeviceQueueDTO {
    private String imei;
    private Boolean online;

    /** 连接会话标识：Netty channelId */
    private String channelId;

    /** 事件发生时间：生产侧打点 */
    private Long eventTime;

    /** 原因：auth/idle/exception/replace-old/server-restart... */
    private String reason;

    public static DeviceQueueDTO online(String imei, String channelId) {
        return new DeviceQueueDTO(imei, true, channelId, System.currentTimeMillis(), "online");
    }

    public static DeviceQueueDTO offline(String imei, String channelId, String reason) {
        return new DeviceQueueDTO(imei, false, channelId, System.currentTimeMillis(), reason);
    }
}
