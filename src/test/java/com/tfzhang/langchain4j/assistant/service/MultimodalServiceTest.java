package com.tfzhang.langchain4j.assistant.service;

import com.tfzhang.langchain4j.assistant.api.MultimodalRequest;
import com.tfzhang.langchain4j.assistant.api.MultimodalResponse;
import com.tfzhang.langchain4j.support.RecordingChatModel;
import dev.langchain4j.data.message.ImageContent;
import dev.langchain4j.data.message.TextContent;
import dev.langchain4j.data.message.UserMessage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultimodalServiceTest {

    @Test
    void sendsTextAndBase64ImageInOneUserMessage() {
        RecordingChatModel model = new RecordingChatModel("这是一张测试图片");
        MultimodalService service = new MultimodalService(model);

        MultimodalResponse response = service.analyze(new MultimodalRequest(
                "", "aW1hZ2U=", "image/png"
        ));

        assertEquals("这是一张测试图片", response.answer());
        assertEquals("qwen-vl-plus", response.model());
        UserMessage message = (UserMessage) model.lastRequest().messages().get(0);
        assertTrue(message.contents().stream().anyMatch(ImageContent.class::isInstance));
        assertTrue(message.contents().stream()
                .filter(TextContent.class::isInstance)
                .map(TextContent.class::cast)
                .anyMatch(text -> text.text().equals("请描述这张图片")));
    }

    @Test
    void rejectsNonImageContentBeforeCallingModel() {
        RecordingChatModel model = new RecordingChatModel("不应返回");
        MultimodalService service = new MultimodalService(model);

        assertThrows(IllegalArgumentException.class, () -> service.analyze(new MultimodalRequest(
                "测试", "aW1hZ2U=", "text/plain"
        )));
        assertTrue(model.requests().isEmpty());
    }
}
