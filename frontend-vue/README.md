# 飞马星球医院 · Vue 3 前端

本目录为 **飞马星球医院预约挂号微系统** 的 Vue 3 + Vite 全新前端实现

## 一键启动（Windows）

在项目根目录 `PegasusClinicSystem-main/` 双击运行 **`run-vue.cmd`**，会自动：
1. 编译并启动原 Java 后端服务（`http://127.0.0.1:8787`）
2. 安装依赖（若缺少 `node_modules`）并启动 Vite 开发服务器（`http://127.0.0.1:5173`）

## 手动启动

```bash
# 终端 1：启动原有 Java 后端
cd PegasusClinicSystem-main
run.cmd

# 终端 2：启动 Vue 前端（已配置 /api 反向代理到 127.0.0.1:8787）
cd PegasusClinicSystem-main/frontend-vue
npm install
npm run dev
```

浏览器访问：<http://127.0.0.1:5173/>

## 演示账号

- **患者端**：先切换至「新患者注册」实名建档（例如 ID `1000000001`、身份 ID `110101200001010001`、年满 10 周岁），注册后用 10 位患者 ID 登录。
- **院方端**：切换至「院方管理」，固定账号 `admin`，本地演示模式默认密码为 `demo2026`（生产 RDS 模式由 `FM_ADMIN` 环境变量控制）。

## 生产构建与无痛替换说明（可选）

运行以下命令：

```bash
cd frontend-vue
npm run build
```

Vite 已配置为单包静态输出，`dist/` 下**仅生成三个文件**：
- `dist/index.html`
- `dist/app.js`
- `dist/style.css`

该结构与原 `src/Server.java` 中静态资源白名单（`/`, `/app.js`, `/style.css`）完全一致。如果团队后续决定正式切换为 Vue 版本，只需手动将 `frontend-vue/dist/` 里的三个文件复制到 `web/` 即可，**无需改动任何一行 Java 代码**。
