package com.example.lesson.ai;

/**
 * AI 解析能力抽象。所有解析实现（Mock / DeepSeek / 通义千问 / Ollama ...）统一实现该接口，
 * 由 {@link AiParseProviderFactory} 按配置 ai.provider.type 选择，业务代码零改动即可切换。
 */
public interface AiParseProvider {

    /** 配置键：mock / deepseek / tongyi / ollama */
    String type();

    /** 展示名 / 模型标识，会写入解析结果表的 model_name 字段 */
    String name();

    /**
     * 解析教案文件。
     *
     * @param ctx 解析上下文（文件名、本地路径、大小等）
     * @return 结构化解析结果
     * @throws AiParseException 解析失败（由调用方捕获并置为 FAILED）
     */
    ParseResultDTO parse(ParseContext ctx) throws AiParseException;
}
