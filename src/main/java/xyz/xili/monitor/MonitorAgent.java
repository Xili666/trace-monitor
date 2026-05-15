package xyz.xili.monitor;

import javassist.CtClass;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import java.lang.instrument.Instrumentation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class MonitorAgent {

    private static final Log log = LogFactory.getLog(MonitorAgent.class);
    private static final String DEBUG_PREFIX = "debug;";
    private static final String KEY_PREFIX = "prefix";
    private static final String KEY_MIN_DURATION_MS = "minDurationMs";
    private static final String KEY_ELLIPSIS_LENGTH = "ellipsisLength";

    /**
     * premain 是 Agent 的入口方法，负责参数解析和注册 transformer。
     */
    public static void premain(String args, Instrumentation instrumentation) {
        log.info("加载【MonitorAgent】, 参数: " + args);
        ParsedArgs parsedArgs = parseArgs(args);
        if (parsedArgs.debugEnabled) {
            // debug 模式下输出增强后的 class，便于问题排查。
            CtClass.debugDump = "./monitor/";
            log.info("启用 debugDump, 输出目录: " + CtClass.debugDump);
        }
        if (parsedArgs.prefixes.isEmpty()) {
            // 没有有效前缀时直接拒绝注册，避免误伤全量类。
            log.error("未解析到有效监控包前缀，已跳过 transformer 注册。");
            return;
        }
        Monitors.configure(parsedArgs.minDurationMs, parsedArgs.ellipsisLength);
        log.info("参数解析完成, 前缀数量: " + parsedArgs.prefixes.size() + ", 阈值(ms): "
                + parsedArgs.minDurationMs + ", 截断长度: " + parsedArgs.ellipsisLength);
        instrumentation.addTransformer(new MonitorClassFileTransformer(parsedArgs.prefixes));
        log.info("MonitorClassFileTransformer 注册完成。");
    }

    /**
     * 解析 agent 参数，支持兼容旧格式和 key=value 格式。
     */
    static ParsedArgs parseArgs(String args) {
        String normalizedArgs = args == null ? "" : args.trim();
        boolean debugEnabled = false;
        if (normalizedArgs.startsWith(DEBUG_PREFIX)) {
            debugEnabled = true;
            normalizedArgs = normalizedArgs.substring(DEBUG_PREFIX.length()).trim();
        }
        Set<String> prefixSet = new LinkedHashSet<>();
        int[] configHolder = new int[]{Monitors.defaultMinDurationMs(), Monitors.defaultEllipsisLength()};
        if (!normalizedArgs.isEmpty()) {
            // 循环处理每个 token，兼容旧参数和扩展参数。
            for (String rawToken : normalizedArgs.split(",")) {
                String token = rawToken == null ? "" : rawToken.trim();
                if (token.isEmpty()) {
                    continue;
                }
                parseToken(token, prefixSet, configHolder);
            }
        }
        List<String> normalizedPrefixes = expandPrefixes(prefixSet);
        return new ParsedArgs(debugEnabled, normalizedPrefixes, configHolder[0], configHolder[1]);
    }

    private static void parseToken(String token, Set<String> prefixSet, int[] configHolder) {
        if (!token.contains("=")) {
            prefixSet.add(token);
            return;
        }
        String[] kv = token.split("=", 2);
        String key = kv[0].trim();
        String value = kv.length > 1 ? kv[1].trim() : "";
        if (KEY_PREFIX.equalsIgnoreCase(key) && !value.isEmpty()) {
            prefixSet.add(value);
        } else if (KEY_MIN_DURATION_MS.equalsIgnoreCase(key)) {
            configHolder[0] = parsePositiveInt(value, configHolder[0], KEY_MIN_DURATION_MS);
        } else if (KEY_ELLIPSIS_LENGTH.equalsIgnoreCase(key)) {
            configHolder[1] = parsePositiveInt(value, configHolder[1], KEY_ELLIPSIS_LENGTH);
        }
    }

    private static int parsePositiveInt(String value, int defaultValue, String key) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed > 0) {
                return parsed;
            }
            log.warn("参数 " + key + " 需大于 0，当前值: " + value + "，已使用默认值: " + defaultValue);
            return defaultValue;
        } catch (NumberFormatException ex) {
            log.warn("参数 " + key + " 非法，当前值: " + value + "，已使用默认值: " + defaultValue, ex);
            return defaultValue;
        }
    }

    private static List<String> expandPrefixes(Set<String> prefixSet) {
        return prefixSet.stream()
                .flatMap(prefix -> Arrays.stream(new String[]{prefix, prefix.replace('.', '/')}))
                .distinct()
                .collect(Collectors.toCollection(ArrayList::new));
    }

    /**
     * 参数载体，避免在 premain 中散落多个局部变量。
     */
    static class ParsedArgs {
        private final boolean debugEnabled;
        private final List<String> prefixes;
        private final int minDurationMs;
        private final int ellipsisLength;

        ParsedArgs(boolean debugEnabled, List<String> prefixes, int minDurationMs, int ellipsisLength) {
            this.debugEnabled = debugEnabled;
            this.prefixes = prefixes;
            this.minDurationMs = minDurationMs;
            this.ellipsisLength = ellipsisLength;
        }

        public boolean isDebugEnabled() {
            return debugEnabled;
        }

        public List<String> getPrefixes() {
            return prefixes;
        }

        public int getMinDurationMs() {
            return minDurationMs;
        }

        public int getEllipsisLength() {
            return ellipsisLength;
        }
    }

}
