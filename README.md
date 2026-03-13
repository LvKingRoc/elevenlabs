# AI Voice Script Translator

中文口播转英文语音工具，前端 Vue 3 + Vite，后端 Java Spring Boot，语音合成调用 ElevenLabs API。

**在线地址**：https://elevenlabs.lvkingroc.icu

## 功能

- 中文口播输入，支持批量处理
- 英文翻译生成，支持广告风格调优
- 文案分析：Hook、CTA、卖点、关键词、优化建议
- ElevenLabs 英文语音播放与下载
- 按 IP 统计平台额度，同一 IP 每天最多生成 5 次 MP3
- 支持用户切换为自己的 ElevenLabs key，自带 key 不受平台额度限制
- 浏览器本地历史记录与 JSON 导出

## 项目结构

```
├── pom.xml                                # Maven 根配置
├── src/main/java/com/voicetool/          # Java 后端
│   ├── VoiceBackendApplication.java       # 启动入口
│   ├── config/CorsConfig.java             # 跨域配置
│   ├── controller/ApiController.java      # API 控制器
│   └── service/
│       ├── ElevenLabsService.java         # ElevenLabs API 封装
│       └── UsageStore.java                # IP 配额管理
├── src/main/resources/
│   ├── application.properties             # 后端配置（API Key 在这里配置）
│   └── static/                            # Vite 构建产物
└── src/main/webapp/                       # Vue 前端源码
    ├── package.json
    ├── vite.config.js
    ├── index.html
    └── src/
```

## 配置 API Key

在 `src/main/resources/application.properties` 中填入你自己的 ElevenLabs API Key：

```properties
server.port=8787
elevenlabs.api-key=你的ElevenLabs API Key
```

## 本地开发

1. **启动后端**（跳过前端构建）
   ```bash
   mvn spring-boot:run -P skip-frontend
   ```
2. **启动前端**
   ```bash
   cd src/main/webapp
   npm install
   npm run dev
   ```
3. 浏览器访问 http://localhost:5173

## 打包部署

```bash
mvn clean package -DskipTests
java -jar target/voice-tool.jar
```

打包时会自动执行 `npm install` + `npm run build`，前端产物输出到 `src/main/resources/static/`，最终打成一个可独立运行的 jar。

## 说明

- 平台 key 只保存在后端配置文件中，不会下发给浏览器
- 用户自己的 key 只保存在当前浏览器的 localStorage 中
