package com.smartwash.service;

import com.smartwash.from.system_log.SystemLogQueryFrom;
import com.smartwash.vo.system_log.SystemLogPageVo;

/**
 * 运行日志查询服务：读取 logback 落盘文件，供管理端在线排障。
 */
public interface SystemLogService {

    /**
     * 按条件查询指定日期的运行日志，返回最后 {@code tail} 条匹配。
     *
     * @param from 查询条件（日期缺省今天，级别/平台/渠道/关键字可选）
     * @return 分页结果（含实际读取文件、匹配数、扫描行数、截断标记）
     */
    SystemLogPageVo query(SystemLogQueryFrom from);
}
