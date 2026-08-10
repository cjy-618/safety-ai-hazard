# SpringBoot项目

## 技术栈

- **Java**: 17
- **Spring Boot**: 3.3.5
- **MyBatis**: 3.0.3
- **MySQL**: 8.x
- **Aliyun OSS**: 对象存储服务
- **JWT**: 用户认证

## 快速启动指南

### 1. 环境准备

确保已安装以下环境：
- JDK 17+
- Maven 3.6+
- MySQL 8.0+

### 2. 导入数据库

> 仓库已提供 `sp_hazard_ai.sql` 初始化脚本，创建数据库后执行导入：
> ```bash
> # 在 MySQL 中执行
> mysql -u root -p sp_hazard_ai < sp_hazard_ai.sql
> ```

### 3. 修改配置文件

编辑 `src/main/resources/application.yml`，根据实际环境修改以下配置：

#### 数据库配置

```yaml
spring:
  datasource:
    driver-class-name: com.mysql.cj.jdbc.Driver
    url: jdbc:mysql://localhost:3306/sp_hazard_ai?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: root          # 修改为你的数据库用户名
    password: 1234          # 修改为你的数据库密码
```

#### JWT 配置

```yaml
app:
  jwt:
    secret: ${APP_JWT_SECRET:safety-ai-work-jwt-secret-for-dev-change-me}    # 生产环境请修改密钥
    access-token-ttl-seconds: ${APP_JWT_ACCESS_TTL_SECONDS:1800}              # 访问令牌有效期（秒）
    refresh-token-ttl-seconds: ${APP_JWT_REFRESH_TTL_SECONDS:604800}          # 刷新令牌有效期（秒）
```

#### 阿里云 OSS 配置

```yaml
aliyun:
  oss:
    endpoint: https://oss-cn-beijing.aliyuncs.com    # 修改为你的 OSS endpoint
    bucket-name: example                              # 修改为你的 bucket 名称
    region: cn-beijing                                # 修改为你的 region
    public-domain: ${ALIYUN_OSS_PUBLIC_DOMAIN:http://img.example.com}  # 公网访问域名
    root-dir: sp-hazard-ai                            # 存储根目录
```

#### AI 识别服务配置

```yaml
app:
  recognition:
    v1:
      url: ${RECOGNITION_V1_URL:https://example.com/}              # AI识别服务地址
      request-timeout-ms: ${RECOGNITION_V1_REQUEST_TIMEOUT_MS:600000}  # 请求超时时间
```

### 4. 构建项目

```bash
mvn clean package -DskipTests
```

### 5. 启动服务

#### 方式一：使用 Maven

```bash
mvn spring-boot:run
```

#### 方式二：直接运行 jar 包

```bash
java -jar target/safety-ai-work-0.0.1-SNAPSHOT.jar
```

### 6. 验证启动

服务默认运行在 `8080` 端口，可通过以下接口验证：

```bash
curl http://localhost:8080/api/health
```
