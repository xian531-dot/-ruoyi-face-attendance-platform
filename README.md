# RuoYi 人脸考勤

基于若依的课程考勤系统。学生在浏览器里用摄像头签到，老师可以按姓名和日期查询记录、手工补签，或导出 Excel 表格。

- [部署指南](docs/deployment.md) · 从空数据库开始，配置并启动 Java 应用
- [操作指南](docs/usage.md) · 分配角色、录入人员、签到、补签和导出

## 运行环境

管理端使用 Java 17、Spring Boot、Shiro、MyBatis、MySQL 和 Thymeleaf。识别由独立服务完成，部署时通过 `FACE_SERVICE_URL` 接入，接口格式见部署指南。只想把管理端跑起来的话，可以跳过这项配置，先用手工补签确认数据库和页面正常。

## 同一天重复签到会怎样？

点「开始签到」后，浏览器逐次上传抓拍。Java 后端把图片发给识别服务，只有结果是单人匹配、且对应的若依账号仍启用，才写入考勤。写入前会在事务里锁定该账号并查询当天的记录，这样两台设备同时识别到同一人也只记一次。日期以数据库为准。

相关代码从[考勤控制器](ruoyi-admin/src/main/java/com/ruoyi/controller/SysCheckedInController.java)开始，识别接口在[服务客户端](ruoyi-admin/src/main/java/com/ruoyi/service/FaceServiceClient.java)，查重和写入在[考勤服务](ruoyi-admin/src/main/java/com/ruoyi/service/impl/SysCheckedInServiceImpl.java)。

在项目根目录执行 `mvn verify` 可运行接口测试并生成 JAR。测试使用程序生成的图像和本机模拟接口，不需要摄像头。每次推送都会触发 [GitHub Actions 构建](https://github.com/xian531-dot/-ruoyi-face-attendance-platform/actions/workflows/build.yml)。

项目基于 [RuoYi 4.8.3](https://gitee.com/y_project/RuoYi)，沿用 [MIT 许可证](LICENSE)。
