package xyz.xili.monitor;

import javassist.*;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

public class MonitorClassFileTransformer implements ClassFileTransformer {

    private static final Log log = LogFactory.getLog(Monitors.class);
    private static final String AGENT_PACKAGE = "xyz.xili.monitor";
    private static final AtomicLong enhancedCounter = new AtomicLong(0);
    private static final AtomicLong skippedCounter = new AtomicLong(0);

    private final List<String> packagePrefixes;
    private static final String[] enhanceKeys = {"$$EnhancerBySpringCGLIB$$", "$$FastClassBySpringCGLIB$$", "$$sw$"};

    public MonitorClassFileTransformer(List<String> packagePrefixes) {
        this.packagePrefixes = packagePrefixes;
    }

    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined, ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (className == null) {
            return classfileBuffer;
        }
        className = className.replaceAll("/", ".");
        if (!filterAgentType(className)) {
            long skipped = skippedCounter.incrementAndGet();
            if (skipped <= 3 || skipped % 500 == 0) {
                log.info("跳过增强类: " + className + ", skippedCount=" + skipped);
            }
            return classfileBuffer;
        }
        CtClass ctClass = null;
        try {
            final ClassPool classPool = ClassPool.getDefault();
            ctClass = getCtClass(classPool, className, loader, classfileBuffer);

            if (ctClass.isInterface() || ctClass.isEnum() || ctClass.isAnnotation()) {
                return classfileBuffer;
            }
            // 为每个可增强方法插入监控逻辑。
            for (CtMethod ctMethod : ctClass.getDeclaredMethods()) {
                if (!Modifier.isAbstract(ctMethod.getModifiers())) {
                    overrideMethod(ctMethod, ctClass, classPool);
                }
            }
            byte[] overrideClassfileBuffer = ctClass.toBytecode();
            long enhanced = enhancedCounter.incrementAndGet();
            if (enhanced <= 5 || enhanced % 100 == 0) {
                log.info("增强完成类: " + className + ", enhancedCount=" + enhanced);
            }
            return overrideClassfileBuffer;
        } catch (Throwable e) {
            log.error("Agent类型【" + className + "】异常：【" + e.getClass().getName() + "】" + e.getMessage(), e);
        } finally {
            // 每次转换后都 detach，避免 CtClass 长期驻留占用内存。
            if (ctClass != null) {
                ctClass.detach();
            }
        }
        return classfileBuffer;
    }

    private void overrideMethod(CtMethod ctMethod, CtClass ctClass, ClassPool classPool) throws CannotCompileException, NotFoundException {
        ctMethod.addLocalVariable("__startNanoTime", CtClass.longType);
        // 使用单调时钟做耗时统计，避免系统时钟变更影响结果。
        ctMethod.insertBefore("__startNanoTime = System.nanoTime();");
        ctMethod.addLocalVariable("__parameters", classPool.get(Object[].class.getName()));
        List<ParamDefinition> paramDefinitions = getParamDefinitions(ctMethod);
        List<String> paramPlaceHolders = new ArrayList<>(paramDefinitions.size());
        for (int i = 0; i < paramDefinitions.size(); i++) {
            paramPlaceHolders.add(paramDefinitions.get(i).isPrimitive() ? "($w)$" + (i + 1) : "$" + (i + 1));
        }
        ctMethod.insertBefore("__parameters = new Object[]{" + String.join(",", paramPlaceHolders) + "};");
        final String methodId = generateMethodId(ctClass, ctMethod, paramDefinitions);
        CtClass returnType = ctMethod.getReturnType();
        if (CtClass.voidType.equals(returnType)) {
            // void 方法没有 $_，统一传 null 作为返回值占位。
            ctMethod.insertAfter("xyz.xili.monitor.Monitors.point(\"" + methodId
                    + "\", __startNanoTime, __parameters, null);", false);
        } else {
            // 如果返回类型非对象类型，$_ 需要进行类型转换。
            String returnValue = returnType.isPrimitive()
                    ? "new " + ((CtPrimitiveType) returnType).getWrapperName() + "($_)"
                    : "$_";
            ctMethod.insertAfter("xyz.xili.monitor.Monitors.point(\"" + methodId + "\", __startNanoTime, __parameters, "
                    + returnValue + ");", false);
        }
        // 添加异常捕获
        ctMethod.addCatch("xyz.xili.monitor.Monitors.point(\"" + methodId + "\", $e); throw $e;",
                ClassPool.getDefault().get("java.lang.Throwable"));
    }

    private List<ParamDefinition> getParamDefinitions(CtMethod ctMethod) throws NotFoundException {
        CtClass[] parameterTypes = ctMethod.getParameterTypes();
        if (parameterTypes != null) {
            return Arrays.stream(parameterTypes)
                    .map(parameterType -> new ParamDefinition(parameterType.getSimpleName(), parameterType.isPrimitive()))
                    .collect(Collectors.toList());
        }
        return Collections.emptyList();
    }

    private CtClass getCtClass(ClassPool classPool, String className, ClassLoader loader, byte[] classfileBuffer) throws NotFoundException {
        CtClass ctClass;
        try {
            ctClass = classPool.getCtClass(className);
        } catch (NotFoundException e) {
            classPool.appendClassPath(new LoaderClassPath(loader));
            try {
                ctClass = classPool.getCtClass(className);
            } catch (NotFoundException ex) {
                classPool.appendClassPath(new ByteArrayClassPath(className, classfileBuffer));
                ctClass = classPool.getCtClass(className);
            }
        }
        return ctClass;
    }

    private boolean filterAgentType(String className) {
        // 排除 agent 自身包，避免自增强导致递归或不稳定行为。
        if (className.startsWith(AGENT_PACKAGE + ".")) {
            return false;
        }
        if (Arrays.stream(enhanceKeys).anyMatch(className::contains)) {
            return false;
        }
        return packagePrefixes.stream().anyMatch(className::startsWith);
    }

    private String generateMethodId(CtClass ctClass, CtMethod ctMethod, List<ParamDefinition> paramDefinitions) throws NotFoundException {
        MethodDescription methodDescription = MethodDescription.builder()
                .className(ctClass.getSimpleName()).methodName(ctMethod.getName()).modifier(ctMethod.getModifiers())
                .returnType(ctMethod.getReturnType().getSimpleName()).paramDefinitions(paramDefinitions)
                .build();
        return methodDescription.toString();
    }

}
