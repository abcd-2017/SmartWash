// src/api/systemLog.js
// 接口路径与后端 SystemLogController 对齐（/admin/system-logs，ROLE_ADMIN）。
// 只读查询 logback 运行日志文件（按天滚动），不引外部日志系统；消费方仅 Web 管理后台。
// 四端联动说明：本接口为新增，Android/鸿蒙不消费。
import request from '@/utils/http';

// 查询运行日志（筛选：日期/级别/平台/渠道/关键字；返回最后 tail 条匹配与文件/扫描元信息）
export function getSystemLogs(params) {
  return request({
    url: '/admin/system-logs',
    method: 'get',
    params,
  });
}
