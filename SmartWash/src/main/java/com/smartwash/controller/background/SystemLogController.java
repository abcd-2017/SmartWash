package com.smartwash.controller.background;

import com.smartwash.common.Result;
import com.smartwash.common.ratelimit.RateLimit;
import com.smartwash.from.system_log.SystemLogQueryFrom;
import com.smartwash.service.SystemLogService;
import com.smartwash.vo.system_log.SystemLogPageVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 运行日志管理控制器。
 *
 * <p>只读查询 logback 落盘文件，无写操作，按规范不加 {@code @Audited}；路径在 {@code /admin/**} 下，
 * 由 SecurityConfig 统一要求 ROLE_ADMIN。读文件为管理端高频操作，叠加 {@code @RateLimit}。
 */
@Tag(name = "运行日志管理", description = "后台运行日志（logback 文件）查询")
@RestController
@RequestMapping("/admin/system-logs")
@RequiredArgsConstructor
public class SystemLogController {

    private final SystemLogService systemLogService;

    @Operation(summary = "查询运行日志",
            description = "按日期/级别/平台/渠道/关键字查询 logback 日志文件，返回最后 tail 条匹配（默认 500，最大 2000）")
    @RateLimit(name = "systemLogQuery", window = 60, limit = 30)
    @GetMapping
    public Result<SystemLogPageVo> query(@Valid SystemLogQueryFrom from) {
        return Result.ok(systemLogService.query(from));
    }
}
