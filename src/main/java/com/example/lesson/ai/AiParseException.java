package com.example.lesson.ai;

/** 解析失败异常，由调用方捕获并写入失败原因、置状态为 FAILED。 */
public class AiParseException extends Exception {
    public AiParseException(String message) {
        super(message);
    }
}
