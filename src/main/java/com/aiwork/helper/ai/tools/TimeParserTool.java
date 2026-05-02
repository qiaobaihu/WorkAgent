/**
 * @author: 公众号：IT杨秀才
 * @doc:后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 */
package com.aiwork.helper.ai.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * author:  公众号：IT杨秀才
 * 后端，AI知识进阶，后端面试场景题大全：https://golangstar.cn/
 * 时间解析工具
 * 将自然语言时间转换为Unix时间戳
 */
@Slf4j
@Component
public class TimeParserTool {

    @Tool(description = "将自然语言时间转换为Unix时间戳(秒)。支持的格式：'明天上午9点'、'后天下午2点'、'今天晚上8点'、'明天一天'(返回明天00:00的时间戳)、'2024-01-15 09:00'等。")
    public Long parseTime(
            @ToolParam(description = "自然语言时间描述，如'明天上午9点'、'后天下午2点30分'、'今天'、'明天'") String timeText
    ) {
        log.info("Tool调用 - parseTime: timeText={}", timeText);

        if (timeText == null || timeText.trim().isEmpty()) {
            return null;
        }

        try {
            LocalDateTime result = parseTimeText(timeText.trim());
            if (result != null) {
                long timestamp = result.atZone(ZoneId.systemDefault()).toEpochSecond();
                log.info("时间解析成功: {} -> {} ({})", timeText, timestamp,
                        result.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                return timestamp;
            }
        } catch (Exception e) {
            log.warn("时间解析失败: {}, error={}", timeText, e.getMessage());
        }

        // 返回null表示无法解析
        log.warn("无法解析时间: {}", timeText);
        return null;
    }

    @Tool(description = "获取当前时间戳(秒)和格式化的日期时间字符串，用于帮助理解时间上下文。")
    public String getCurrentTime() {
        // 获取当前本地日期时间
        LocalDateTime now = LocalDateTime.now();
        // 将当前时间转换为系统默认时区的秒级Unix时间戳
        long timestamp = now.atZone(ZoneId.systemDefault()).toEpochSecond();

        // 计算明天的日期，并取其开始时间（00:00:00）
        LocalDateTime tomorrow = now.plusDays(1).toLocalDate().atStartOfDay();
        // 将明天的00:00时间转换为秒级Unix时间戳
        long tomorrowTs = tomorrow.atZone(ZoneId.systemDefault()).toEpochSecond();

        // 格式化输出字符串：当前时间、当前时间戳、明天00:00时间戳，以及明天上午9点和下午2点对应的时间戳
        return String.format("当前时间: %s\n当前时间戳: %d\n明天00:00时间戳: %d\n提示: 明天上午9点 = %d, 明天下午2点 = %d",
                now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
                timestamp,
                tomorrowTs,
                tomorrowTs + 9 * 3600,      // 明天00:00时间戳加上9小时的秒数
                tomorrowTs + 14 * 3600);  // 明天00:00时间戳加上14小时的秒数
    }

    /**
     * 解析时间文本
     */
    private LocalDateTime parseTimeText(String timeText) {
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        // 尝试解析标准格式
        try {
            // 尝试解析 yyyy-MM-dd HH:mm 格式
            if (timeText.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}")) {
                return LocalDateTime.parse(timeText, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
            }
            // 尝试解析 yyyy-MM-dd HH:mm:ss 格式
            if (timeText.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}")) {
                return LocalDateTime.parse(timeText, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            }
        } catch (Exception e) {
            // 继续尝试其他格式
        }

        // 解析相对日期
        LocalDate targetDate = today;

        if (timeText.contains("今天") || timeText.contains("今日")) {
            targetDate = today;
        } else if (timeText.contains("明天") || timeText.contains("明日")) {
            targetDate = today.plusDays(1);
        } else if (timeText.contains("后天")) {
            targetDate = today.plusDays(2);
        } else if (timeText.contains("大后天")) {
            targetDate = today.plusDays(3);
        } else if (timeText.contains("下周一")) {
            targetDate = today.plusWeeks(1).with(java.time.DayOfWeek.MONDAY);
        } else if (timeText.contains("下周")) {
            targetDate = today.plusWeeks(1);
        }

        // 如果只有日期没有时间（如"明天"、"明天一天"）
        if (timeText.matches(".*(今天|明天|后天|大后天)$") ||
                timeText.matches(".*(今天|明天|后天|大后天)一天.*")) {
            return targetDate.atStartOfDay();
        }

        // 解析时间部分
        LocalTime time = parseTimePart(timeText);
        if (time != null) {
            return targetDate.atTime(time);
        }

        // 如果有日期但没有具体时间，返回当天开始
        if (!targetDate.equals(today)) {
            return targetDate.atStartOfDay();
        }

        return null;
    }

    /**
     * 解析时间部分（上午/下午 + 小时 + 分钟）
     */
    /**
     * 逐行解释：
     * 1. 定义私有方法 parseTimePart，接收自然语言字符串 timeText，返回 LocalTime 对象
     * 2. 初始化小时变量 hour 为 -1，表示尚未解析到小时
     * 3. 初始化分钟变量 minute 为 0，默认分钟为 0
     * 4. 用正则匹配中文时段 + 数字小时 + 可选数字分钟 的表达方式
     * 5. 创建匹配器对象 matcher，用于在 timeText 中查找符合正则的子串
     * 6. 如果找到匹配项，则进入解析逻辑
     * 7. 提取匹配到的时段部分（如“上午”、“下午”等），可能为 null
     * 8. 将匹配到的小时字符串转为整数
     * 9. 如果正则第三组（分钟）存在，则将其转为整数，否则保持默认值 0
     * 10. 如果时段不为 null，则根据时段调整小时数，转换为 24 小时制
     * 11. 如果是下午、晚上、傍晚且小时小于 12，则加 12 转为 24 小时制
     * 12. 如果是上午、早上、早晨且小时等于 12，则置为 0 表示午夜 0 点
     * 13. 如果是凌晨且小时大于等于 12，则减 12 转为凌晨时段
     * 14. 如果是中午且小时等于 12，保持 12 不变
     * 15. 根据解析后的小时和分钟构造 LocalTime 对象并返回
     * 16. 若中文格式未匹配成功，继续尝试匹配“HH:mm”格式的字符串
     * 17. 创建第二个匹配器对象 matcher2
     * 18. 如果找到匹配项，则进入解析逻辑
     * 19. 提取小时部分并转为整数
     * 20. 提取分钟部分并转为整数
     * 21. 根据解析后的小时和分钟构造 LocalTime 对象并返回
     * 22. 若两种格式均未匹配成功，返回 null 表示无法解析
     * 23. 方法结束
     */
    // 1. 定义私有方法 parseTimePart，接收自然语言字符串 timeText，返回 LocalTime 对象
    private LocalTime parseTimePart(String timeText) {
        int hour = -1;                       // 2. 初始化小时变量 hour 为 -1，表示尚未解析到小时
        int minute = 0;                      // 3. 初始化分钟变量 minute 为 0，默认分钟为 0

        // 4. 用正则匹配中文时段 + 数字小时 + 可选数字分钟 的表达方式
        Pattern pattern = Pattern.compile("(上午|早上|早晨|凌晨|中午|下午|晚上|傍晚)?(\\d{1,2})[点时](\\d{1,2})?[分]?");
        Matcher matcher = pattern.matcher(timeText); // 5. 创建匹配器对象 matcher，用于在 timeText 中查找符合正则的子串

        if (matcher.find()) {                // 6. 如果找到匹配项，则进入解析逻辑
            String period = matcher.group(1); // 7. 提取匹配到的时段部分（如“上午”、“下午”等），可能为 null
            hour = Integer.parseInt(matcher.group(2)); // 8. 将匹配到的小时字符串转为整数
            if (matcher.group(3) != null) {  // 9. 如果正则第三组（分钟）存在，则将其转为整数，否则保持默认值 0
                minute = Integer.parseInt(matcher.group(3));
            }

            // 10. 如果时段不为 null，则根据时段调整小时数，转换为 24 小时制
            if (period != null) {
                if ((period.equals("下午") || period.equals("晚上") || period.equals("傍晚")) && hour < 12) {
                    hour += 12;              // 11. 如果是下午、晚上、傍晚且小时小于 12，则加 12 转为 24 小时制
                } else if ((period.equals("上午") || period.equals("早上") || period.equals("早晨")) && hour == 12) {
                    hour = 0;                // 12. 如果是上午、早上、早晨且小时等于 12，则置为 0 表示午夜 0 点
                } else if (period.equals("凌晨") && hour >= 12) {
                    hour -= 12;              // 13. 如果是凌晨且小时大于等于 12，则减 12 转为凌晨时段
                } else if (period.equals("中午") && hour == 12) {
                    // 14. 如果是中午且小时等于 12，保持 12 不变
                }
            }

            return LocalTime.of(hour, minute); // 15. 根据解析后的小时和分钟构造 LocalTime 对象并返回
        }

        // 16. 若中文格式未匹配成功，继续尝试匹配“HH:mm”格式的字符串
        Pattern pattern2 = Pattern.compile("(\\d{1,2}):(\\d{2})");
        Matcher matcher2 = pattern2.matcher(timeText); // 17. 创建第二个匹配器对象 matcher2

        if (matcher2.find()) {               // 18. 如果找到匹配项，则进入解析逻辑
            hour = Integer.parseInt(matcher2.group(1)); // 19. 提取小时部分并转为整数
            minute = Integer.parseInt(matcher2.group(2)); // 20. 提取分钟部分并转为整数
            return LocalTime.of(hour, minute); // 21. 根据解析后的小时和分钟构造 LocalTime 对象并返回
        }

        return null;                         // 22. 若两种格式均未匹配成功，返回 null 表示无法解析
    }
}
