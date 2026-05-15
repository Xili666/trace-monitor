# TraceMonitor

TraceMonitor 是一个基于 Java Instrumentation + Javassist 的轻量级方法追踪 Agent。  
它在 JVM 启动时通过 `-javaagent` 挂载，对指定包前缀下的方法进行字节码增强，输出方法耗时、入参、返回值和异常信息。

## 功能特性

- 方法级追踪：记录执行方法签名、参数、返回值、耗时。
- 异常路径可观测：捕获 `Throwable` 并记录异常类型与消息。
- 包级过滤：仅增强配置前缀命中的类，避免全量扫描。
- 安全兜底：无有效前缀时 fail-fast，拒绝注册 transformer。
- 运行日志可感知：输出参数解析、注册 transformer、增强/跳过统计等关键阶段日志。
- 可配置阈值：支持最小耗时阈值与日志截断长度配置。

## 项目结构

```text
src/main/java/xyz/xili/monitor/
├── MonitorAgent.java                 # Agent 入口，参数解析与注册 transformer
├── MonitorClassFileTransformer.java  # 类转换与方法插桩逻辑
├── Monitors.java                     # 监控日志输出与配置管理
├── MethodDescription.java            # 方法签名描述
└── ParamDefinition.java              # 参数描述

scripts/run_regression.sh             # 一键回归脚本
```

## 构建与测试

### 1) 编译与测试

```bash
mvn clean test
```

### 2) 打包 Agent（含依赖）

```bash
mvn package
```

构建成功后可在 `target/` 下获取：

- `TraceMonitor-1.0-SNAPSHOT-jar-with-dependencies.jar`（推荐用于 `-javaagent`）

### 3) 一键回归

```bash
./scripts/run_regression.sh
```

脚本会按阶段输出：

1. 清理并编译
2. 执行单元测试
3. 打包 Agent

## 使用方式

在业务 JVM 启动参数中加入：

```bash
-javaagent:/path/to/TraceMonitor-1.0-SNAPSHOT-jar-with-dependencies.jar=<agentArgs>
```

### 参数格式

支持两种前缀写法（可混用）：

- 旧格式：`com.demo.service,com.demo.dao`
- `key=value` 格式：`prefix=com.demo.service,prefix=com.demo.dao`

支持的参数：

- `debug;`：开启字节码 dump 到 `./monitor/`。
- `prefix=<包前缀>`：指定需增强的包前缀（可重复）。
- `minDurationMs=<正整数>`：最小耗时阈值，默认 `10`。
- `ellipsisLength=<正整数>`：入参/返回值最大展示长度，默认 `64`。

### 参数示例

仅指定业务包（旧格式）：

```text
com.demo.service,com.demo.dao
```

启用 debug 并配置阈值（推荐格式）：

```text
debug;prefix=com.demo.service,prefix=com.demo.dao,minDurationMs=20,ellipsisLength=128
```

## 日志示例

正常调用日志（耗时达到阈值时输出）：

```text
====START============
方法：public String UserService#getUser (Long)
入参：[123]
返回值：UserDTO@180#{"id":123,"name":"Tom"...}
执行消耗(ms)：25
=====END-============
```

异常调用日志：

```text
====START============
方法：public UserDTO UserService#getUser (Long)
异常类型：java.lang.IllegalStateException
异常：user not found
=====END-============
```

## 关键行为说明

- `void` 方法已做专门处理，插桩不会使用 `$_`，避免编译失败。
- 耗时统计使用 `System.nanoTime()` 差值，并转换为毫秒输出。
- Agent 自身包 `xyz.xili.monitor` 会被排除，避免自增强。
- 每次类转换后会 `detach()`，降低 `CtClass` 驻留带来的内存风险。

## 常见问题

### 1) 启动后没有日志

- 检查 `-javaagent` 路径是否正确。
- 检查是否传入了有效 `prefix`。
- 检查目标方法耗时是否达到 `minDurationMs`。

### 2) 日志量过大

- 增大 `minDurationMs`。
- 减少 `prefix` 范围，避免过宽匹配。

### 3) 入参/返回值过长

- 调整 `ellipsisLength`，例如设置为 `32` 或 `48`。

## 兼容性

- JDK：`8+`
- 构建：Maven
- 依赖：Javassist、commons-logging

