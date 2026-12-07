package com.tfzhang.langchain4j;

import com.tfzhang.langchain4j.demo.AiServiceDemo;
import com.tfzhang.langchain4j.demo.ChatMemoryDemo;
import com.tfzhang.langchain4j.demo.ChatModelDemo;
import com.tfzhang.langchain4j.demo.MultimodalDemo;
import com.tfzhang.langchain4j.demo.SystemPromptDemo;
import com.tfzhang.langchain4j.service.QuizAssistant;
import com.tfzhang.langchain4j.support.RecordingChatModel;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.Content;
import dev.langchain4j.data.message.ImageContent;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.TextContent;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LangChain4jLessonsTest {

    @Test
    void chatModelSupportsSimpleStringCall() {
        RecordingChatModel model = new RecordingChatModel("固定回答");

        String answer = ChatModelDemo.simpleChat(model, "什么是 ChatModel？");

        assertEquals("固定回答", answer);
        assertEquals(1, model.requests().size());
        assertEquals("什么是 ChatModel？", onlyUserText(model.lastRequest().messages()));
    }

    @Test
    void chatModelSupportsUserMessageAndChatResponse() {
        RecordingChatModel model = new RecordingChatModel("消息调用成功");

        String answer = ChatModelDemo.chatWithMessage(model, "你好");

        assertEquals("消息调用成功", answer);
        assertEquals("你好", onlyUserText(model.lastRequest().messages()));
    }

    @Test
    void systemPromptIsSentBeforeUserMessage() {
        RecordingChatModel model = new RecordingChatModel("回答");

        SystemPromptDemo.ask(model, "什么是 JWT？");

        List<ChatMessage> messages = model.lastRequest().messages();
        assertEquals(2, messages.size());
        SystemMessage systemMessage = assertInstanceOf(SystemMessage.class, messages.get(0));
        UserMessage userMessage = assertInstanceOf(UserMessage.class, messages.get(1));
        assertTrue(systemMessage.text().contains("Java 学习助手"));
        assertEquals("什么是 JWT？", textOf(userMessage));
    }

    @Test
    void multimodalMessageContainsTextAndBase64Image(@TempDir Path tempDir) throws Exception {
        // 1×1 PNG，仅用于验证图片读取和 Base64 封装，不访问真实模型。
        byte[] png = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
        );
        Path image = tempDir.resolve("pixel.png");
        Files.write(image, png);
        RecordingChatModel model = new RecordingChatModel("图片描述");

        String answer = MultimodalDemo.describeImage(model, image);

        assertEquals("图片描述", answer);
        UserMessage userMessage = assertInstanceOf(
                UserMessage.class,
                model.lastRequest().messages().get(0)
        );
        assertEquals(2, userMessage.contents().size());
        assertInstanceOf(TextContent.class, userMessage.contents().get(0));
        ImageContent imageContent = assertInstanceOf(ImageContent.class, userMessage.contents().get(1));
        assertEquals("image/png", imageContent.image().mimeType());
        assertEquals(Base64.getEncoder().encodeToString(png), imageContent.image().base64Data());
    }

    @Test
    void multimodalRejectsMissingImage() {
        RecordingChatModel model = new RecordingChatModel("不会执行");

        assertThrows(
                IllegalArgumentException.class,
                () -> MultimodalDemo.describeImage(model, Path.of("not-found.png"))
        );
        assertTrue(model.requests().isEmpty());
    }

    @Test
    void multimodalUrlIsPassedAsImageContent() {
        RecordingChatModel model = new RecordingChatModel("URL 图片描述");

        String answer = MultimodalDemo.describeImageUrl(model, "https://example.com/demo.png");

        assertEquals("URL 图片描述", answer);
        UserMessage userMessage = assertInstanceOf(
                UserMessage.class,
                model.lastRequest().messages().get(0)
        );
        ImageContent imageContent = assertInstanceOf(ImageContent.class, userMessage.contents().get(1));
        assertEquals("https://example.com/demo.png", imageContent.image().url().toString());
    }

    @Test
    void multimodalRejectsNonHttpImageUrl() {
        RecordingChatModel model = new RecordingChatModel("不会执行");

        assertThrows(
                IllegalArgumentException.class,
                () -> MultimodalDemo.describeImageUrl(model, "file:///tmp/demo.png")
        );
        assertTrue(model.requests().isEmpty());
    }

    @Test
    void manualMemoryKeepsPreviousMessages() {
        RecordingChatModel model = new RecordingChatModel("记住了");
        List<ChatMessage> memory = new ArrayList<>();

        ChatMemoryDemo.chatWithManualMemory(model, memory, "我叫小明");
        ChatMemoryDemo.chatWithManualMemory(model, memory, "我叫什么？");

        List<ChatMessage> request = model.lastRequest().messages();
        assertEquals(3, request.size());
        assertInstanceOf(UserMessage.class, request.get(0));
        assertInstanceOf(AiMessage.class, request.get(1));
        assertEquals("我叫什么？", textOf(assertInstanceOf(UserMessage.class, request.get(2))));
        assertEquals(4, memory.size());
    }

    @Test
    void windowMemoryTrimsOldMessages() {
        RecordingChatModel model = new RecordingChatModel("窗口回答");
        ChatMemory memory = MessageWindowChatMemory.withMaxMessages(2);

        ChatMemoryDemo.chatWithWindowMemory(model, memory, "第一句");
        ChatMemoryDemo.chatWithWindowMemory(model, memory, "第二句");

        assertTrue(memory.messages().size() <= 2);
        String history = memory.messages().toString();
        assertFalse(history.contains("第一句"));
        assertTrue(history.contains("第二句"));
    }

    @Test
    void aiServiceCreatesProxyAndFillsPromptVariables() {
        RecordingChatModel model = new RecordingChatModel("AiService 回答");
        QuizAssistant assistant = AiServiceDemo.createAssistant(model);

        String answer = assistant.explain("什么是依赖注入？", 80);

        assertEquals("AiService 回答", answer);
        assertTrue(assistant.getClass().getSimpleName().contains("Proxy"));
        List<ChatMessage> messages = model.lastRequest().messages();
        assertEquals(2, messages.size());
        assertInstanceOf(SystemMessage.class, messages.get(0));
        String userText = textOf(assertInstanceOf(UserMessage.class, messages.get(1)));
        assertTrue(userText.contains("什么是依赖注入？"));
        assertTrue(userText.contains("80"));
        assertFalse(userText.contains("{{"));
    }

    private static String onlyUserText(List<ChatMessage> messages) {
        assertEquals(1, messages.size());
        return textOf(assertInstanceOf(UserMessage.class, messages.get(0)));
    }

    private static String textOf(UserMessage message) {
        assertEquals(1, message.contents().size());
        Content content = message.contents().get(0);
        return assertInstanceOf(TextContent.class, content).text();
    }
}
