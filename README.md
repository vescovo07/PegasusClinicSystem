# 飞马星球医院预约挂号微系统

基于华为云鲲鹏 ECS 实现的医院预约挂号系统，数据库使用MySQL。

## Windows 本地演示

安装完整 JDK 8，在项目根目录双击 run.cmd，打开 http://127.0.0.1:8787/ 。需能从 PATH 找到 java 和 javac。首次运行创建 data/hospital.mv.db，生成六位虚构医生和接下来七天的出诊时间。超过一周后可在院方添加新排班。退出服务用 Ctrl+C。

- 患者端先注册，例如 1000000001、110101200001010001、李明、13800000000、M、自定密码。年龄取身份 ID 第 7–14 位。注册后使用 10 位患者 ID 登录。
- 院方入口的本地密码为demo2026，可通过 FM_ADMIN 覆盖。RDS 模式必须另设密码。管理员账号固定为 admin，无医生登录入口。
- 预约挂号可按科室、姓名、专长及日期筛选。点击时间二次确认。每号半小时，整点或半点开始，同一患者同一时间只能挂一个号。距开诊至少半小时可取消。服务在登录后的业务请求中将已结束预约标记为已完成，按时间推定，不代表实际到诊。
- 个人资料可以改密码、姓名、手机号与性别。注销为停用，须无待诊预约，不释放原身份 ID。删除医生前须无关联排班。有预约历史的排班不可更改或删除。
- 院方在医生卡片内点击时间修改或删除排班；数据中心按出诊月预览，下载 XLS 和 PDF。
- sample.xls 为生成时的样例。正式测试请在数据中心重新下载动态模板，改为未来时间及未占用的医生编号。首张工作表六列均为文本，顺序为 医生ID、姓名、科室、专长、密码、出诊时间（yyyy-MM-dd HH:mm）。每行一个号源，同一批次相同 ID 必须资料一致，仅批量新增医生，已有医生请在界面添加排班。限制 2 MB、500 行。测试密码不可用于实际业务。

## 鲲鹏 ECS 与华为云 RDS MySQL 8

1. 在 DAS 创建空库 feima（utf8mb4，InnoDB），进入该库 SQL 窗口，粘贴 init.sql 全文执行。SHOW TABLES 应见下列四表。脚本不会删除表，也不会升级旧表。给应用账号授予该库 SELECT、INSERT、UPDATE、DELETE 权限。空库不会自动添加本地演示医生。
2. 在鲲鹏 Linux 上执行 uname -m 验证 aarch64，安装对应架构 JDK，确认 java -version 和 javac -version。保证 ECS 可达 RDS 内网，RDS 启用 SSL，仅允许 ECS 访问 3306。脚本使用 REQUIRED 加密，正式环境还应配置信任库与匹配的主机名，使用 VERIFY_IDENTITY。
3. 上传项目到 ECS，进入 FM 目录。执行 cp rds.env.template ~/fm.env 和 chmod 600 ~/fm.env。编辑该文件填入内网地址、数据库用户名、数据库密码及独立的高强度管理员密码。文件为 shell 格式，保留单引号。执行 bash start-rds.sh，终端应显示 RDS。
4. 服务仅监听回环地址。在个人电脑执行 ssh -N -L 8787:127.0.0.1:8787 用户名@鲲鹏公网地址，浏览器打开 http://127.0.0.1:8787/ 。多人分别建隧道即可。也可配置带 HTTPS 的反向代理。

## 数据库相关信息

|表|字段及含义|
|---|---|
|patient 患者|pid CHAR(10) 主键，card CHAR(18) 唯一身份号，pname VARCHAR(20) 姓名，phone CHAR(11) 手机，sex CHAR(1) 性别，secret VARCHAR(160) 密码摘要，active INT 默认 1，注销为 0|
|doctor 医生|did CHAR(8) 主键，dname VARCHAR(20) 姓名，dept VARCHAR(30) 科室，specialty VARCHAR(200) 专长，secret VARCHAR(160) 密码摘要|
|schedule 排班|sid BIGINT 自增主键，did CHAR(8) 外键指向 doctor，visit CHAR(16) 北京时间。did 与 visit 联合唯一|
|appointment 预约|aid BIGINT 自增主键从 100000000000 开始，pid CHAR(10) 与 sid BIGINT 分别外键指向 patient、schedule，state VARCHAR(8) 状态，live_slot BIGINT 唯一占用排班，live_time VARCHAR(27) 唯一患者ID@出诊时间，dept VARCHAR(30)、dname VARCHAR(20) 为预约时快照|
