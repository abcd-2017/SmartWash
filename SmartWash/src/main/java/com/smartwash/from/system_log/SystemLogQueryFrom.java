package com.smartwash.from.system_log;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 运行日志查询入参。
 *
 * <p>查询对象是 logback 落盘文件（见 {@code logback-spring.xml} 的 FILE appender），
 * 不落库、不引入外部日志系统：管理端在线查看服务端实时/历史日志，成本仅为读文件。
 */
@Data
public class SystemLogQueryFrom {

    /** 查询日期（yyyy-MM-dd），缺省为今天；读当天滚动的 smartwash.log 或历史 smartwash.yyyy-MM-dd.i.log */
    @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}", message = "日期格式应为 yyyy-MM-dd")
    private String date;

    /** 级别过滤（ERROR/WARN/INFO/DEBUG/TRACE），缺省不过滤 */
    private String level;

    /** 平台过滤（android/ios/harmonyos/web/unknown），缺省不过滤 */
    private String platform;

    /** 项目渠道过滤（full/lite/unknown），缺省不过滤 */
    private String channel;

    /** 关键字：匹配 logger 或消息体（忽略大小写），缺省不过滤 */
    private String keyword;

    /** 返回最后 N 条匹配（1~2000，缺省 500）：日志查看场景关注最近记录，避免一次性拉全量 */
    @Min(value = 1, message = "tail 最小为1")
    @Max(value = 2000, message = "tail 最大为2000")
    private Integer tail = 500;
}
