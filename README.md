# Java 即时消息软件课程设计

> 题目：即时消息软件（Java Swing + TCP Socket）
> 课程：Java 程序设计课程设计
> 教材参考：《Java 2 实用教程（第 7 版）》耿祥义、张跃平

当前状态（2026-12-22）：**M0–M2 已完成，协议测试通过；M3–M5 代码已完成（Swing 登录、群聊文字、在线列表、私聊、图片消息），群聊与私聊已按会话 Tab 分开；手工验收截图和测试记录待补；M6 客户端聊天记录、M7 论文尚未完成。** M1–M7 的完整参考代码在
[开发文档附录 D](docs/01-开发文档.md)，卡住时对照使用，不要直接复制交作业。

## 当前阶段进度

| 阶段 | 状态 | 说明 |
|---|---|---|
| M0 环境与项目骨架 | 完成 | JDK 17 / Maven / UTF-8 / 端口自检 |
| M1 协议层 | 完成 | 消息模型、编解码，`MessageCodecTest` 8 项通过 |
| M2 服务端 | 完成 | 登录、在线表、群聊、私聊、图片转发、服务端日志 |
| M3 登录 + 文字聊天 GUI | 代码完成，待补验收记录 | 登录窗口、聊天窗口、群聊文字 |
| M4 在线列表 + 私聊 | 代码完成，待补验收记录 | 左侧在线用户、“所有人”/指定用户发送 |
| M5 图片消息 | 代码完成，已手工验证 | 图片选择、压缩、发送和显示已实现；群聊/私聊按会话 Tab 分开 |
| M6 聊天记录与健壮性 | 部分完成 | 服务端日志已有；客户端 `ChatHistoryWriter` 尚未实现 |
| M7 联调测试与论文 | 未完成 | 测试记录、截图、Word 尚未整理 |

## 1. 环境要求

| 工具 | 版本 | 本项目实测 |
|---|---|---|
| JDK | 17 或更高 | 17.0.7 |
| Maven | 3.8+ | 3.9.4 |
| 操作系统 | Windows 10/11 | Windows 11 |
| IDE | IntelliJ IDEA（推荐） | 任意 |

项目不依赖 Spring、数据库或第三方 UI 库，只用 JDK 自带的 Swing、Socket、I/O、集合与并发工具。

## 2. 先跑通环境

双击 `check-env.bat`，或在项目根目录执行：

```bat
mvn -q compile exec:java -Dexec.mainClass=cn.edu.course.im.EnvironmentCheck
```

看到 `RESULT: BASIC OK` 即表示 JDK、Swing、图片编解码都正常。
如果端口 8888 显示 `IN USE`，先找出占用程序，或在后续代码中把
`Protocol.DEFAULT_PORT` 改成 9000。

## 3. 项目结构

```text
java-im-course-design/
├─ pom.xml                    # Maven 配置（Java 17、UTF-8）
├─ check-env.bat              # 环境自检
├─ README.md
├─ docs/
│  ├─ 01-开发文档.md           # 总设计 + 分阶段教程 + 附录 D 完整参考代码
│  ├─ 02-开发日志.md           # 你的实验过程记录（需持续填写）
│  ├─ 03-测试记录.md           # 测试用例与结果
│  ├─ 04-程序日志规范.md        # 程序日志格式、级别、实现参考
│  ├─ Java程序设计课程设计报告.docx # 课程设计报告（封面、设计、关键代码、截图、日志）
│  └─ screenshots/            # 运行截图（交论文前放这里）
└─ src/
   ├─ main/java/cn/edu/course/im/
   │  ├─ EnvironmentCheck.java
   │  ├─ common/              # 协议、消息模型（M1）
   │  ├─ server/              # 服务端（M2）
   │  └─ client/              # 客户端与 Swing 界面（M3-M5）
   └─ test/java/              # 单元测试（M1 起）
```

## 4. 建议的开发顺序

1. **M0 环境准备**（已完成）：JDK、Maven、编码、端口。
2. **M1 协议层**：`MessageType`、`ChatMessage`、`MessageCodec`，写往返测试。
3. **M2 服务端**：登录、在线用户表、广播、私聊路由。
4. **M3 客户端 GUI**：登录窗口、聊天窗口、发送文字。
5. **M4 在线列表与私聊**：用户列表刷新、选择对象。
6. **M5 图片消息**：选择、压缩、传输、在聊天区显示。
7. **M6 文件与健壮性**：聊天记录、服务端日志、异常处理、断开清理。
8. **M7 测试与论文**：多客户端联调、截图、Word 排版、查重与 AI 说明。

每个阶段的验收标准、要写的类和常见坑，都写在
[开发文档](docs/01-开发文档.md) 第 10 节；卡住时对照文末**附录 D** 的完整参考代码。

## 5. 两种日志，不要混淆

| 名称 | 位置 | 用途 |
|---|---|---|
| 课程开发日志 | [docs/02-开发日志.md](docs/02-开发日志.md) | 记录你的构思、操作、报错、排查和修复，交给老师看 |
| 服务端程序日志 | `runtime/server/server-YYYY-MM-DD.log` | 程序运行记录：启动、登录、消息路由、异常 |
| 客户端聊天记录 | `runtime/client/<昵称>/history-YYYY-MM-DD.log` | 聊天内容，用于演示和回看 |

开发日志里只摘录 **3–10 行**关键程序日志，不要整份粘贴。完整规范见
[程序日志规范](docs/04-程序日志规范.md)。

## 6. 两条重要约束

- **不要把所有代码一次性丢给 AI 生成。** 课程要求允许局部 AI 辅助，但教师要判断 AI 程度；
  你需要能解释每一行代码。建议：自己写 → 编译报错 → 把报错和思路发给 AI → 自己改回并记录。
- **开发日志要真实。** 包括走弯路、失败尝试和修复过程。`docs/02-开发日志.md` 已给出模板和第一条
  环境记录，后续由你补写，不要编造。

## 7. 常用命令

```bat
:: 编译
mvn -q clean compile

:: 运行环境自检
mvn -q exec:java -Dexec.mainClass=cn.edu.course.im.EnvironmentCheck

:: 运行服务端（M2 完成后）
mvn -q exec:java -Dexec.mainClass=cn.edu.course.im.server.ChatServerApp

:: 运行客户端（M3 完成后，可开多个窗口）
mvn -q exec:java -Dexec.mainClass=cn.edu.course.im.client.ChatClientApp

:: 打包（M7）
mvn -q clean package
```

> Windows 控制台若出现中文乱码，先执行 `chcp 65001`。`check-env.bat` 已经替你做了这一步。
