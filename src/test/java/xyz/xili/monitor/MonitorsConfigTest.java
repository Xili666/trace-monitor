package xyz.xili.monitor;

import org.junit.Assert;
import org.junit.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class MonitorsConfigTest {

    @Test
    public void shouldApplyConfiguredValues() throws Exception {
        Monitors.configure(20, 10);
        Assert.assertEquals(20, readIntField("minDurationMs"));
        Assert.assertEquals(10, readIntField("ellipsisLength"));
    }

    @Test
    public void shouldFallbackToDefaultWhenConfigInvalid() throws Exception {
        Monitors.configure(-1, 0);
        Assert.assertEquals(Monitors.defaultMinDurationMs(), readIntField("minDurationMs"));
        Assert.assertEquals(Monitors.defaultEllipsisLength(), readIntField("ellipsisLength"));
    }

    @Test
    public void shouldHandleNullInEllipsis() throws Exception {
        Method ellipsis = Monitors.class.getDeclaredMethod("ellipsis", Object.class);
        ellipsis.setAccessible(true);
        String value = (String) ellipsis.invoke(null, new Object[]{null});
        Assert.assertEquals("null", value);
    }

    private int readIntField(String fieldName) throws Exception {
        Field field = Monitors.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        return field.getInt(null);
    }
}
