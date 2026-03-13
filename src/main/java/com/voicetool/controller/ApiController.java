package com.voicetool.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.voicetool.service.ElevenLabsService;
import com.voicetool.service.UsageStore;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ApiController {

    private final ElevenLabsService elevenLabs;
    private final UsageStore usageStore;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ApiController(ElevenLabsService elevenLabs, UsageStore usageStore) {
        this.elevenLabs = elevenLabs;
        this.usageStore = usageStore;
    }

    private String getClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private Map<String, Object> buildQuota(String ip) {
        Map<String, Object> quota = new LinkedHashMap<>();
        quota.put("used", usageStore.getUsed(ip));
        quota.put("remaining", usageStore.getRemaining(ip));
        quota.put("limit", usageStore.getLimit());
        quota.put("ip", ip);
        return quota;
    }

    @GetMapping("/health")
    public ResponseEntity<?> health(HttpServletRequest request) {
        String ip = getClientIp(request);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("hasPlatformKey", elevenLabs.hasPlatformKey());
        body.put("quota", buildQuota(ip));
        return ResponseEntity.ok(body);
    }

    @PostMapping("/voices")
    public ResponseEntity<?> voices(@RequestBody(required = false) Map<String, Object> payload) {
        String customKey = "";
        if (payload != null && payload.get("customKey") != null) {
            customKey = payload.get("customKey").toString().trim();
        }
        String key = elevenLabs.resolveKey(customKey);
        if (key == null || key.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "缺少 ElevenLabs API Key。"));
        }

        try {
            String rawJson = elevenLabs.fetchVoices(key);
            JsonNode root = objectMapper.readTree(rawJson);
            JsonNode voicesNode = root.has("voices") ? root.get("voices") : objectMapper.createArrayNode();

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("voices", voicesNode);
            body.put("usingCustomKey", !customKey.isEmpty());
            return ResponseEntity.ok(body);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "音色获取失败: " + e.getMessage()));
        }
    }

    @PostMapping("/speech")
    public ResponseEntity<?> speech(@RequestBody Map<String, Object> payload, HttpServletRequest request) {
        String customKey = str(payload.get("customKey"));
        String voiceId = str(payload.get("voiceId"));
        String text = str(payload.get("text"));
        double stability = num(payload.get("stability"), 0.35);
        double similarityBoost = num(payload.get("similarityBoost"), 0.75);
        double style = num(payload.get("style"), 0.35);

        boolean usingCustomKey = !customKey.isEmpty();
        String key = elevenLabs.resolveKey(customKey);

        if (key == null || key.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "平台 ElevenLabs key 未配置，且未提供自定义 key。"));
        }
        if (voiceId.isEmpty() || text.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "缺少语音生成参数。"));
        }

        String ip = getClientIp(request);
        if (!usingCustomKey && usageStore.getRemaining(ip) <= 0) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("error", "当前 IP 今日平台额度已用完，请明天再试或改用你自己的 ElevenLabs key。");
            body.put("quota", buildQuota(ip));
            return ResponseEntity.status(429).body(body);
        }

        try {
            String audioBase64 = elevenLabs.textToSpeechBase64(key, voiceId, text, stability, similarityBoost, style);

            if (!usingCustomKey) {
                usageStore.increment(ip);
            }

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("audioBase64", audioBase64);
            body.put("usingCustomKey", usingCustomKey);
            body.put("quota", buildQuota(ip));
            return ResponseEntity.ok(body);
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "语音生成失败: " + e.getMessage()));
        }
    }

    private String str(Object obj) {
        return obj == null ? "" : obj.toString().trim();
    }

    private double num(Object obj, double defaultVal) {
        if (obj == null) return defaultVal;
        try {
            return Double.parseDouble(obj.toString());
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }
}
