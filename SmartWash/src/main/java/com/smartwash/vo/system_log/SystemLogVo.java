package com.smartwash.vo.system_log;

import lombok.Data;

/**
 * 单条运行日志（从 logback 文件行解析）。
 *
 * <p>字段对应 logback pattern：
 * {@code 时间 [线程] [request_id] [平台/渠道/版本/网络] 级别 logger - 消息}。
 * 归因字段为空时回显空串（非 null），避免前端判空成本。
 */
@Data
public class SystemLogVo {

    /** 时间（yyyy-MM-dd HH:mm:ss.SSS） */
    private String time;

    /** 线程名 */
    private String thread;

    /** 链路追踪 request_id（TraceIdFilter 写入） */
    private String requestId;

    /** 平台标识（android/ios/harmonyos/web/unknown） */
    private String platform;

    /** 项目渠道（full/lite/unknown） */
    private String appChannel;

    /** App 版本号 */
    private String appVersion;

    /** 网络类型（wifi/cellular/none/unknown） */
    private String networkType;

    /** 级别（ERROR/WARN/INFO/DEBUG/TRACE） */
    private String level;

    /** 日志器（缩写的 logger 名） */
    private String logger;

    /** 消息体（含异常栈续行） */
    private String message;
}
