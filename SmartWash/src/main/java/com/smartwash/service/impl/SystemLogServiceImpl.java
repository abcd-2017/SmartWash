package com.smartwash.service.impl;

import com.smartwash.from.system_log.SystemLogQueryFrom;
import com.smartwash.service.SystemLogService;
import com.smartwash.vo.system_log.SystemLogPageVo;
import com.smartwash.vo.system_log.SystemLogVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 运行日志查询实现：解析 logback 落盘文件，按条件过滤并返回最后 tail 条。
 *
 * <p><b>为什么读文件而不落库</b>：运行时日志量远高于登录/审计日志（每请求一行），
 * 落库会带来持续写入与存储膨胀，且 logback 已按天滚动 + 保留 30 天，读文件即可覆盖排障场景，
 * 不引入 ELK 等外部系统。
 *
 * <p><b>安全</b>：文件名由服务端按日期拼接（日期格式经入参校验），不接受任意路径；
 * 单次扫描行数上限 {@value #MAX_SCAN_LINES}，防止超大文件拖垮管理端；controller 侧叠加限流。
 */
@Slf4j
@Service
public class SystemLogServiceImpl implements SystemLogService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /**
     * 日志行正则，对应 logback pattern：
     * {@code %d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] [%X{request_id}] [%X{client_platform}/%X{client_app_channel}/%X{client_app_version}/%X{client_network_type}] %-5level %logger{36} - %msg}
     */
    private static final Pattern LOG_LINE = Pattern.compile(
            "^(\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\\.\\d{3}) \\[([^\\]]*)\\] \\[([^\\]]*)\\] \\[([^\\]]*)\\] ([A-Z]+)\\s+(\\S+) - (.*)$");

    /** 单次最多扫描行数：100MB 文件约百万行，扫到上限即停止并标记截断，避免管理端长阻塞 */
    private static final int MAX_SCAN_LINES = 200_000;

    /** 日志目录（相对服务启动工作目录），与 logback FILE appender 的 {@code logs/} 一致 */
    @Value("${smartwash.log.dir:logs}")
    private String logDir;

    @Override
    public SystemLogPageVo query(SystemLogQueryFrom from) {
        LocalDate date = StringUtils.hasText(from.getDate())
                ? LocalDate.parse(from.getDate().trim(), DATE_FMT)
                : LocalDate.now();
        SystemLogPageVo result = new SystemLogPageVo();
        result.setDate(date.format(DATE_FMT));

        List<Path> files = resolveFiles(date);
        if (files.isEmpty()) {
            result.setFile("");
            result.setMatched(0);
            result.setScanned(0);
            result.setTruncated(false);
            result.setRecords(new ArrayList<>());
            return result;
        }
        result.setFile(String.join(",", files.stream().map(p -> p.getFileName().toString()).toList()));

        String level = StringUtils.hasText(from.getLevel()) ? from.getLevel().trim().toUpperCase() : null;
        String platform = StringUtils.hasText(from.getPlatform()) ? from.getPlatform().trim() : null;
        String channel = StringUtils.hasText(from.getChannel()) ? from.getChannel().trim() : null;
        String keyword = StringUtils.hasText(from.getKeyword()) ? from.getKeyword().trim().toLowerCase() : null;
        int tail = from.getTail() == null ? 500 : Math.min(Math.max(from.getTail(), 1), 2000);

        Deque<SystemLogVo> kept = new ArrayDeque<>();
        long matched = 0;
        long scanned = 0;
        boolean scanTruncated = false;

        for (Path file : files) {
            try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                String line;
                SystemLogVo lastParsed = null;
                while ((line = reader.readLine()) != null) {
                    if (scanned >= MAX_SCAN_LINES) {
                        scanTruncated = true;
                        break;
                    }
                    scanned++;
                    Matcher matcher = LOG_LINE.matcher(line);
                    if (matcher.matches()) {
                        SystemLogVo vo = parseLine(matcher);
                        if (matches(vo, level, platform, channel, keyword)) {
                            matched++;
                            kept.addLast(vo);
                            if (kept.size() > tail) {
                                kept.pollFirst();
                            }
                        }
                        lastParsed = vo;
                    } else if (lastParsed != null) {
                        // 异常栈等续行：追加到最近一条已解析日志的消息体，保留堆栈上下文
                        lastParsed.setMessage(lastParsed.getMessage() + "\n" + line);
                    }
                }
            } catch (IOException e) {
                // 单个文件读取失败不阻断整体查询（可能正被滚动改名），留痕后继续
                log.warn("运行日志读取失败, file: {}", file, e);
            }
        }

        result.setMatched(matched);
        result.setScanned(scanned);
        result.setTruncated(scanTruncated || matched > kept.size());
        result.setRecords(new ArrayList<>(kept));
        return result;
    }

    /**
     * 定位待读文件：当天读当前滚动文件 {@code smartwash.log}；历史读 {@code smartwash.yyyy-MM-dd.i.log}
     * （i 从 0 递增，缺失即停，天然按时间升序）。未来日期返回空。
     */
    private List<Path> resolveFiles(LocalDate date) {
        Path dir = Paths.get(logDir).toAbsolutePath().normalize();
        LocalDate today = LocalDate.now();
        List<Path> files = new ArrayList<>();
        if (date.isAfter(today)) {
            return files;
        }
        if (date.isEqual(today)) {
            Path current = dir.resolve("smartwash.log");
            if (Files.exists(current)) {
                files.add(current);
            }
            return files;
        }
        String prefix = "smartwash." + date.format(DATE_FMT) + ".";
        for (int i = 0; i < 100; i++) {
            Path file = dir.resolve(prefix + i + ".log");
            if (Files.exists(file)) {
                files.add(file);
            } else {
                break;
            }
        }
        return files;
    }

    private SystemLogVo parseLine(Matcher matcher) {
        SystemLogVo vo = new SystemLogVo();
        vo.setTime(matcher.group(1));
        vo.setThread(matcher.group(2));
        vo.setRequestId(matcher.group(3));
        String[] attrs = matcher.group(4).split("/", -1);
        vo.setPlatform(attrs.length > 0 ? attrs[0] : "");
        vo.setAppChannel(attrs.length > 1 ? attrs[1] : "");
        vo.setAppVersion(attrs.length > 2 ? attrs[2] : "");
        vo.setNetworkType(attrs.length > 3 ? attrs[3] : "");
        vo.setLevel(matcher.group(5));
        vo.setLogger(matcher.group(6));
        vo.setMessage(matcher.group(7));
        return vo;
    }

    private boolean matches(SystemLogVo vo, String level, String platform, String channel, String keyword) {
        if (level != null && !level.equalsIgnoreCase(vo.getLevel())) {
            return false;
        }
        if (platform != null && !platform.equalsIgnoreCase(vo.getPlatform())) {
            return false;
        }
        if (channel != null && !channel.equalsIgnoreCase(vo.getAppChannel())) {
            return false;
        }
        if (keyword != null) {
            boolean inMessage = vo.getMessage() != null && vo.getMessage().toLowerCase().contains(keyword);
            boolean inLogger = vo.getLogger() != null && vo.getLogger().toLowerCase().contains(keyword);
            if (!inMessage && !inLogger) {
                return false;
            }
        }
        return true;
    }
}
