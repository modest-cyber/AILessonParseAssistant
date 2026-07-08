package com.example.lesson;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.example.lesson.mapper")
public class LessonParseApplication {

    public static void main(String[] args) {
        SpringApplication.run(LessonParseApplication.class, args);
    }
}
