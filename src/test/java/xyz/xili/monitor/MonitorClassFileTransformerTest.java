package xyz.xili.monitor;

import javassist.ClassPool;
import javassist.CtClass;
import javassist.CtMethod;
import org.junit.Assert;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;

public class MonitorClassFileTransformerTest {

    @Test
    public void shouldEnhanceClassContainingVoidMethod() throws Exception {
        CtClass ctClass = ClassPool.getDefault().makeClass("demo.case1.SampleService");
        ctClass.addMethod(CtMethod.make("public void noop(){ int a = 1; }", ctClass));
        ctClass.addMethod(CtMethod.make("public int sum(int a, int b){ return a + b; }", ctClass));
        byte[] originalBytes = ctClass.toBytecode();
        ctClass.detach();

        // 前缀命中后应该执行增强，且不会因为 void 方法使用 $_ 而失败。
        MonitorClassFileTransformer transformer = new MonitorClassFileTransformer(Collections.singletonList("demo.case1"));
        byte[] transformedBytes = transformer.transform(null, "demo/case1/SampleService", null, null, originalBytes);
        Assert.assertNotNull(transformedBytes);
        Assert.assertFalse(Arrays.equals(originalBytes, transformedBytes));
    }

    @Test
    public void shouldSkipAgentPackageToAvoidSelfEnhancement() {
        byte[] originalBytes = "plain-bytes".getBytes(StandardCharsets.UTF_8);
        MonitorClassFileTransformer transformer = new MonitorClassFileTransformer(Collections.singletonList("xyz.xili.monitor"));
        byte[] transformedBytes = transformer.transform(null, "xyz/xili/monitor/InnerClass", null, null, originalBytes);
        Assert.assertArrayEquals(originalBytes, transformedBytes);
    }
}
