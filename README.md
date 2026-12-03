# 戒律 Precepts

项目名 Precepts 取“戒律”的英文本义（守持的戒条）；手机上显示的名字仍是“戒律”。

个人 Android App，只装在自己手机上（侧载，不上架）。核心理念：在冲动和行动之间插入一次停顿——先停一下，再决定。后续逐步扩展为手机端的“个人代理”：连接电脑端审批或回复 agent、通知与震动提醒、读取文件、打开或控制其他 App。

2026-12-03 从零重建（项目目录原名 `jielv`，同日改为 `precepts`）；更早的两版 `E:\PG\PhoneWarden` 与 `Desktop\cloud\phone-warden`（均为 Java）已按用户要求删除，不沿用其代码。

## 当前状态（v0.2.0 开发中）

- **冷静门（B 站）**：打开 B 站时弹出答题页，答对放行 15 分钟；规则见 `DECISIONS.md`「冷静门」。
- 主界面：冷静门状态与授权引导、预览冷静门（不计次数）、通知、震动。
- 代码结构：`capability/` 放通用手机能力（通知、震动）；`gate/` 是冷静门（`GatePolicy` 纯规则、`GateStore` 本地状态、`QuestionBank` 题库与选题、`GateSession` 答题状态机、`GateService` 无障碍服务、`GateActivity` 界面）。

## 题库

`app/src/main/assets/questions.json`，每题字段：

| 字段 | 说明 |
|---|---|
| `id` | 唯一，如 `hist-013`；改题目内容时保留 id，答题记录跟着 id 走 |
| `category` | 历史 / 数学 / 常识 / 英语 / 日语，可新增 |
| `level` | 1–3 |
| `prompt` / `options` | 题面与选项（2 个以上，不重复；展示时会打乱顺序） |
| `answer` | 正确选项下标数组，从 0 开始；多于一个即为多选 |
| `multi` | 可选，`true` 时只有一个答案也标“多选” |
| `explain` | 答后解析，必填；会随时间变化的事实写“（核实于 YYYY-MM）” |

改完跑 `./gradlew testDebugUnitTest`，会检查 id 唯一、答案下标、各难度题量等。

## 首次启用冷静门（手机上）

1. 主界面「打开无障碍设置」→ 找到「戒律 · 冷静门」→ 开启。开关是灰的就先去「应用信息」右上角菜单 →「允许受限设置」。
2. 「应用信息」→ 耗电管理：允许后台运行、允许自启动（ColorOS 会清理后台，关掉后无障碍服务可能失效）。

## 构建

依赖：Android SDK（`local.properties` 指向，不入 Git）、Android Studio 自带 JDK。

```bash
# Git Bash，在项目根目录
export JAVA_HOME="D:/Android Studio/jbr"
export JAVA_TOOL_OPTIONS="-Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=7890"   # 依赖下载走 Clash
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
# 手机 USB 调试已连接时直接安装：./gradlew installDebug
```

也可以直接用 Android Studio 打开本目录。

## 签名

`keystore/precepts-debug.jks` 是项目固定 debug 签名（口令为 Android 默认的 `android`，非机密），不入 Git。两系统都从这里签名，APK 才能互相覆盖安装；**丢失后只能卸载重装，手机上的应用数据会丢**。不提交到 Git 的原因：本 App 将持有无障碍等高权限，拿到签名就能做出可覆盖安装的同名包。

## 文档

- `DECISIONS.md`：技术选型、权限分级与长期代价记录。
