package com.example.lesson.ai;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * AI 解析 Provider 工厂：按配置 ai.provider.type 选择具体实现。
 * 新增真实模型（如 DeepSeekProvider）只需实现 {@link AiParseProvider} 并声明为 Spring Bean，
 * 工厂会自动收集，无需改动此处。
 */
@Component
public class AiParseProviderFactory {

    @Autowired
    private List<AiParseProvider> providers;

    public AiParseProvider getProvider(String type) {
        if (type == null || type.isBlank()) {
            type = "mock";
        }
        String target = type.trim().toLowerCase();
        for (AiParseProvider p : providers) {
            if (p.type().equalsIgnoreCase(target)) {
                return p;
            }
        }
        throw new IllegalArgumentException(
                "未找到 AI 解析提供者: " + type
                        + "，请检查 ai.provider.type 配置或确认对应 Provider 已实现");
    }
}
