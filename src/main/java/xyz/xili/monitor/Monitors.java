package xyz.xili.monitor;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import java.util.*;
import java.util.stream.Collectors;

public class Monitors {

    private static final Log log = LogFactory.getLog(Monitors.class);
    private static final Object CONFIG_LOCK = new Object();

    private static final int DEFAULT_MIN_DURATION_MS = 10;
    private static final int DEFAULT_ELLIPSIS_LENGTH = 64;
    private static volatile int minDurationMs = DEFAULT_MIN_DURATION_MS;
    private static volatile int ellipsisLength = DEFAULT_ELLIPSIS_LENGTH;

    /**
     * Agent 启动时调用该方法，动态设置日志阈值和截断长度。
     */
    public static void configure(int minDuration, int maxLength) {
        synchronized (CONFIG_LOCK) {
            minDurationMs = minDuration > 0 ? minDuration : DEFAULT_MIN_DURATION_MS;
            ellipsisLength = maxLength > 0 ? maxLength : DEFAULT_ELLIPSIS_LENGTH;
        }
        log.info("Monitors 配置更新, minDurationMs=" + minDurationMs + ", ellipsisLength=" + ellipsisLength);
    }

    public static int defaultMinDurationMs() {
        return DEFAULT_MIN_DURATION_MS;
    }

    public static int defaultEllipsisLength() {
        return DEFAULT_ELLIPSIS_LENGTH;
    }

    public static void point(final String methodId, final long startNanos, Object[] parameters, Object returnValue) {
        // 使用纳秒时间差统计耗时，再转换为毫秒输出。
        long durationMs = (System.nanoTime() - startNanos) / 1_000_000L;
        if (durationMs >= minDurationMs) {
            String info = "\n====START============\n" +
                    "方法：%s\n" +
                    "入参：%s\n" +
                    "返回值：%s\n" +
                    "执行消耗(ms)：%d\n" +
                    "=====END-============\n";
            String paramString = "[" + Arrays.stream(parameters).map(Monitors::ellipsis).collect(Collectors.joining(", ")) + "]";
            log.info(String.format(info, methodId, paramString, ellipsis(returnValue), durationMs));
        }
    }

    public static void point(final String methodId, Throwable throwable) {
        String info = "\n====START============\n" +
                "方法：%s\n" +
                "异常类型：%s\n" +
                "异常：%s\n" +
                "=====END-============\n";
        log.info(String.format(info, methodId, throwable.getClass().getName(), throwable.getMessage()));
    }

    private static String ellipsis(Object obj) {
        String s = String.valueOf(obj);
        if (s.length() > ellipsisLength) {
            String simpleClassName = obj == null ? "null" : obj.getClass().getSimpleName();
            return String.format("%s@%d#%s", simpleClassName, s.length(), s.substring(0, ellipsisLength));
        }
        return s;
    }

}
