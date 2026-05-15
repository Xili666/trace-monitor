package xyz.xili.monitor;

import org.junit.Assert;
import org.junit.Test;

import java.util.List;

public class MonitorAgentParseArgsTest {

    @Test
    public void shouldKeepDefaultsWhenArgsIsBlank() {
        // 空参数时应保持默认配置，并且前缀为空触发 fail-fast。
        MonitorAgent.ParsedArgs parsed = MonitorAgent.parseArgs(" ");
        Assert.assertFalse(parsed.isDebugEnabled());
        Assert.assertTrue(parsed.getPrefixes().isEmpty());
        Assert.assertEquals(Monitors.defaultMinDurationMs(), parsed.getMinDurationMs());
        Assert.assertEquals(Monitors.defaultEllipsisLength(), parsed.getEllipsisLength());
    }

    @Test
    public void shouldParseDebugPrefixAndCustomConfig() {
        String args = "debug; prefix=abc.def, minDurationMs=33, ellipsisLength=21";
        MonitorAgent.ParsedArgs parsed = MonitorAgent.parseArgs(args);
        Assert.assertTrue(parsed.isDebugEnabled());
        Assert.assertEquals(33, parsed.getMinDurationMs());
        Assert.assertEquals(21, parsed.getEllipsisLength());
        Assert.assertTrue(parsed.getPrefixes().contains("abc.def"));
        Assert.assertTrue(parsed.getPrefixes().contains("abc/def"));
    }

    @Test
    public void shouldSupportLegacyPrefixFormatAndDeduplicate() {
        String args = "a.b.c, a.b.c, prefix=a.b.c";
        MonitorAgent.ParsedArgs parsed = MonitorAgent.parseArgs(args);
        List<String> prefixes = parsed.getPrefixes();
        Assert.assertEquals(2, prefixes.size());
        Assert.assertTrue(prefixes.contains("a.b.c"));
        Assert.assertTrue(prefixes.contains("a/b/c"));
    }

    @Test
    public void shouldFallbackWhenNumericConfigInvalid() {
        String args = "prefix=demo.app,minDurationMs=-1,ellipsisLength=abc";
        MonitorAgent.ParsedArgs parsed = MonitorAgent.parseArgs(args);
        Assert.assertEquals(Monitors.defaultMinDurationMs(), parsed.getMinDurationMs());
        Assert.assertEquals(Monitors.defaultEllipsisLength(), parsed.getEllipsisLength());
    }
}
