# 戒律 Precepts

项目名 Precepts 取“戒律”的英文本义（守持的戒条）；手机上显示的名字仍是“戒律”。

个人 Android App，只装在自己手机上（侧载，不上架）。核心理念：在冲动和行动之间插入一次停顿——先停一下，再决定。后续逐步扩展为手机端的“个人代理”：连接电脑端审批或回复 agent、通知与震动提醒、读取文件、打开或控制其他 App。

2026-12-03 从零重建（项目目录原名 `jielv`，同日改为 `precepts`）；更早的两版 `E:\PG\PhoneWarden` 与 `Desktop\cloud\phone-warden`（均为 Java）已按用户要求删除，不沿用其代码。

## 当前状态（v0.1.0）

- 主界面：通知（运行时授权 + 测试通知）、震动（测试）。
- 代码结构：`capability/` 下每种手机能力一个类，界面只调用它们；新能力按同样方式加入。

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
