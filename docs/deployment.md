# 部署与验收

先把管理端和 MySQL 跑起来。如果只需要补签、查询和导出，做到第二节即可。摄像头签到需要第三节的识别服务。

## 1. 准备应用和数据库

使用 JDK 17、Maven 和 MySQL（本项目在 MySQL 5.7.42 下完成过集成验证）。下面的命令会把项目下载到当前目录下的 ruoyi-face-attendance 文件夹。

~~~bash
git clone https://github.com/xian531-dot/-ruoyi-face-attendance-platform.git ruoyi-face-attendance
cd ruoyi-face-attendance
mvn verify
~~~

从仓库根目录执行 `mysql -u root -p --default-character-set=utf8mb4`，也可以换成有权建库的账号。进入 MySQL 客户端后，按顺序执行下面的命令。以下步骤用于**全新空库**。基础脚本会重建若依表和 Quartz 表。

~~~sql
CREATE DATABASE ruoyi CHARACTER SET utf8mb4;
USE ruoyi;
SOURCE sql/ry_20260319.sql;
SOURCE sql/quartz.sql;
SOURCE sql/attendance.sql;
~~~

记下第一份脚本返回的 `initial_admin_password`。首次以 `admin` 登录时使用它，然后修改密码。为应用单独创建有权访问该库的数据库账号。复用已有若依库时，先做备份并核对字段、菜单和权限，在测试库单独验证 `attendance.sql`，勿重跑前两份脚本。

## 2. 启动管理端

在同一终端设置环境变量并运行 JAR。以下 PowerShell 示例会提示输入数据库口令。

~~~powershell
$env:DB_USERNAME = Read-Host '数据库用户名'
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host '数据库密码' -AsSecureString)).Password
java -jar ruoyi-admin/target/ruoyi-admin.jar
~~~

Linux / Bash 可使用以下命令。

~~~bash
read -rp '数据库用户名: ' DB_USERNAME
read -rsp '数据库密码: ' DB_PASSWORD; echo
export DB_USERNAME DB_PASSWORD
java -jar ruoyi-admin/target/ruoyi-admin.jar
~~~

打开 [本机登录页](http://localhost:8080)，进入「系统管理 → 考勤打卡」。新建的普通角色需要在角色管理中分配菜单及对应按钮权限。

| 变量 | 用途与默认值 |
| --- | --- |
| DB_USERNAME、DB_PASSWORD | MySQL 登录信息，必填 |
| DB_URL | 默认连接 localhost:3306 的 ruoyi 数据库，连接时区 Asia/Shanghai |
| SERVER_PORT | HTTP 监听端口，默认 8080 |
| FACE_SERVICE_URL | 可信识别服务的基础地址，如同机测试用的 http://127.0.0.1:8586，默认留空 |
| RUOYI_PROFILE、RUOYI_LOG_PATH | 上传和日志目录，默认 ./runtime/uploads、./runtime/logs |

服务方式运行时，请固定工作目录并为上传目录配置持久化存储。远程使用摄像头需要为浏览器入口启用 HTTPS。人脸服务由 Java 服务访问，跨主机传输照片时应配置受信任的 HTTPS 地址。

## 3. 接入人脸识别服务

先在若依建立并启用对应账号。在启动 JAR 的终端设置 `FACE_SERVICE_URL`，然后重新启动应用。PowerShell 示例为 `$env:FACE_SERVICE_URL = "http://127.0.0.1:8586"`，Bash 使用 `export FACE_SERVICE_URL=http://127.0.0.1:8586`。请换成实际服务地址，只填协议、主机和可选端口。下表中的两个路径由客户端追加。

| 服务接口 | multipart 请求字段 | 成功响应示例 |
| --- | --- | --- |
| POST /api/v1/face/enroll | file 为 JPEG，person_id 为若依登录名 | `{"saved":["sample-1"]}` |
| POST /api/v1/face/recognize | file 为 JPEG | `{"faces":[{"matched":true,"name":"demo01","distance":0.23,"bbox":[12,18,96,100]}]}` |

示例账号、坐标和距离均为虚构值。距离用于展示，匹配判定由识别引擎负责。无人脸时返回 `{"faces":[]}`。业务接口使用登录会话并检查权限；照片无需进入 Git 仓库。

## 4. 首次启动验收

- **基础安装**　登录后打开学生信息和考勤列表。列表允许为空。若报缺表，检查当前 DB_URL 指向的库是否已执行 attendance.sql。
- **手工考勤**　使用有补录权限的账号新增一条测试记录，按日期查询，再导出核对。
- **接口自检**　在仓库根目录运行 `mvn verify`。接口回归测试使用程序生成的图像和本机模拟服务，无需摄像头或真实样本。
- **排查接口**　提示「尚未配置人脸服务」时检查 FACE_SERVICE_URL；摄像头无法打开时检查浏览器站点权限、HTTPS 和设备占用。服务端日志位于 RUOYI_LOG_PATH。

安装完成后，按[操作指南](usage.md)分配角色、手工补签、查询与导出。
