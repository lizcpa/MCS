# MSCAI - 智能客服管理系统

基于 Spring Boot 4.1 + Vue 3 的企业级智能客服管理系统，集成 AI 自动回复、实时聊天、工单管理、报表可视化等功能。

## 功能特性

### 🎯 核心功能
- **用户管理** - 完整的 CRUD 操作，支持 RBAC 角色权限控制
- **工单系统** - 工单创建、分配、状态追踪、标签管理
- **实时聊天** - WebSocket 实时消息推送，支持文件/图片消息
- **AI 自动回复** - 集成大模型实现智能自动回复，支持流式输出
- **报表可视化** - ECharts 数据看板，支持 Excel 导出

### 🔐 权限管理
- 三种角色：ADMIN（管理员）、AGENT（客服）、VIEWER（观察员）
- 基于角色的菜单可见性控制
- 方法级别的权限注解支持

### 💬 聊天功能
- 图片/文件消息支持
- 未读消息计数
- 消息已读回执
- 消息撤回功能
- AI 流式回复（打字机效果）

### 📊 数据报表
- 工单状态分布
- 优先级分布
- 客服工单处理量排行
- 平均响应时间趋势
- 满意度评分分布

## 技术栈

### 后端
- **框架**: Spring Boot 4.1.0
- **安全**: Spring Security 7.x + JWT
- **数据库**: MySQL 5.7+ / JPA (Hibernate)
- **实时通信**: WebSocket (STOMP)
- **AI 集成**: OpenAI 兼容接口（火山方舟 DeepSeek-V4-Flash）
- **Excel 导出**: Apache POI

### 前端
- **框架**: Vue 3 + Vite 6
- **UI 组件**: Element Plus
- **状态管理**: Pinia
- **路由**: Vue Router
- **图表**: ECharts
- **WebSocket**: @stomp/stompjs + sockjs-client

## 快速开始

### 环境要求
- JDK 17+
- Node.js 20+
- MySQL 5.7+

### 后端启动

```bash
# 进入项目目录
cd MSCAI

# 配置数据库连接（src/main/resources/application.yml）
# 修改 datasource.url、username、password

# 启动后端服务
./mvnw spring-boot:run
```

### 前端启动

```bash
# 进入前端目录
cd mcsqd

# 安装依赖
npm install

# 启动开发服务器
npm run dev
```

### 访问地址
- 前端: http://localhost:5173
- 后端 API: http://localhost:8080

### 默认账号

| 用户名 | 密码 | 角色 | 权限说明 |
|--------|------|------|----------|
| admin | admin123 | ADMIN | 全部权限（用户管理、工单、聊天、报表） |
| agent | agent123 | AGENT | 工单管理、在线客服、看板 |
| viewer | viewer123 | VIEWER | 仅看板和报表 |

## 项目结构

```
MSCAI/
├── src/                              # 后端代码
│   ├── main/java/org/example/mscai/
│   │   ├── controller/               # REST API 控制层
│   │   ├── service/                  # 业务逻辑层
│   │   ├── repository/               # 数据访问层
│   │   ├── entity/                   # 数据库实体
│   │   ├── dto/                      # 数据传输对象
│   │   ├── config/                   # 配置类
│   │   └── security/                 # 安全相关
│   └── resources/
│       └── application.yml           # 应用配置
├── mcsqd/                            # 前端代码
│   ├── src/
│   │   ├── views/                    # 页面组件
│   │   ├── components/               # 公共组件
│   │   ├── layout/                   # 布局组件
│   │   ├── api/                      # API 请求封装
│   │   ├── stores/                   # Pinia 状态管理
│   │   └── router/                   # 路由配置
│   └── vite.config.js                # Vite 配置
└── pom.xml                           # Maven 依赖管理
```

## API 接口

### 认证相关
- `POST /auth/login` - 用户登录
- `POST /auth/register` - 用户注册

### 用户管理
- `GET /users` - 分页查询用户
- `POST /users` - 创建用户
- `PUT /users/{id}` - 更新用户
- `DELETE /users/{id}` - 删除用户

### 工单管理
- `GET /tickets` - 分页查询工单
- `POST /tickets` - 创建工单
- `GET /tickets/{id}` - 获取工单详情
- `PUT /tickets/{id}/status` - 更新工单状态

### AI 接口
- `GET /ai/stream` - 流式 AI 回复（SSE）
- `POST /ai/classify` - 工单自动分类

### 聊天接口
- `POST /messages/upload` - 上传聊天附件
- `PUT /messages/read` - 标记消息已读
- `GET /messages/unread-count` - 获取未读消息数

## AI 配置

在 `application.yml` 中配置 AI 服务商：

```yaml
ai:
  api-key: "your-api-key"
  base-url: "https://ark.cn-beijing.volces.com/api/v3"
  model: "deepseek-v4-flash-260425"
```

支持的服务商：
- 火山方舟 DeepSeek: https://ark.cn-beijing.volces.com/api/v3
- 小米 MiMo: https://api.xiaomimimo.com/v1
- DeepSeek 官方: https://api.deepseek.com/v1
- OpenAI: https://api.openai.com/v1

## 许可证

MIT License

## 贡献

欢迎提交 Issue 和 Pull Request！
