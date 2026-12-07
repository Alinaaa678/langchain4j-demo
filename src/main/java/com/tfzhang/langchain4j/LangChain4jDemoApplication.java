package com.tfzhang.langchain4j;

import com.tfzhang.langchain4j.config.ModelFactory;
import com.tfzhang.langchain4j.demo.AiServiceDemo;
import com.tfzhang.langchain4j.demo.ChatMemoryDemo;
import com.tfzhang.langchain4j.demo.ChatModelDemo;
import com.tfzhang.langchain4j.demo.MultimodalDemo;
import com.tfzhang.langchain4j.demo.SystemPromptDemo;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.nio.file.Path;

@SpringBootApplication
public class LangChain4jDemoApplication {

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            SpringApplication.run(LangChain4jDemoApplication.class, args);
            return;
        }
        runLessonExample(args);
    }

    private static void runLessonExample(String[] args) throws Exception {
        String answer = switch (args[0]) {
            case "chat" -> ChatModelDemo.simpleChat(
                    ModelFactory.createChatModel(),
                    "用一句话说明 LangChain4j 的 ChatModel 有什么作用。"
            );
            case "message" -> ChatModelDemo.chatWithMessage(
                    ModelFactory.createChatModel(),
                    "UserMessage 和 AiMessage 分别表示什么？"
            );
            case "prompt" -> SystemPromptDemo.ask(
                    ModelFactory.createChatModel(),
                    "什么是 JWT？"
            );
            case "image" -> {
                if (args.length < 2) {
                    throw new IllegalArgumentException("image 示例需要提供图片路径，例如：image src/main/resources/images/quiz-sample.png");
                }
                yield MultimodalDemo.describeImage(ModelFactory.createVisionChatModel(), Path.of(args[1]));
            }
            case "image-url" -> {
                if (args.length < 2) {
                    throw new IllegalArgumentException("image-url 示例需要提供图片 URL，例如：image-url https://example.com/demo.png");
                }
                yield MultimodalDemo.describeImageUrl(ModelFactory.createVisionChatModel(), args[1]);
            }
            case "memory" -> {
                ChatMemory memory = MessageWindowChatMemory.withMaxMessages(10);
                ChatModel chatModel = ModelFactory.createChatModel();
                ChatMemoryDemo.chatWithWindowMemory(chatModel, memory, "我叫小明。");
                yield ChatMemoryDemo.chatWithWindowMemory(chatModel, memory, "我叫什么？");
            }
            case "service" -> AiServiceDemo.explain(
                    ModelFactory.createChatModel(),
                    "ChatModel 与 AiService 有什么区别？",
                    120
            );
            default -> throw new IllegalArgumentException("未知示例：" + args[0]);
        };

        System.out.println("AI 回答：");
        System.out.println(answer);
    }
}
