package com.tfzhang.langchain4j.assistant.service;

import com.tfzhang.langchain4j.assistant.api.MultimodalRequest;
import com.tfzhang.langchain4j.assistant.api.MultimodalResponse;
import dev.langchain4j.data.message.ImageContent;
import dev.langchain4j.data.message.TextContent;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.Base64;

@Service
public class MultimodalService {

    private static final int MAX_IMAGE_BYTES = 10 * 1024 * 1024;
    private static final String VISION_MODEL_NAME = "qwen-vl-plus";

    private final ChatModel visionChatModel;

    public MultimodalService(@Lazy @Qualifier("visionChatModel") ChatModel visionChatModel) {
        this.visionChatModel = visionChatModel;
    }

    public MultimodalResponse analyze(MultimodalRequest request) {
        String base64 = request.imageBase64() == null ? "" : request.imageBase64().trim();
        String mimeType = request.mimeType() == null ? "" : request.mimeType().trim().toLowerCase();
        if (!mimeType.startsWith("image/")) {
            throw new IllegalArgumentException("请上传 image/* 类型的图片文件。");
        }
        if (base64.isEmpty()) {
            throw new IllegalArgumentException("图片内容不能为空。");
        }
        if (base64.length() > ((MAX_IMAGE_BYTES + 2) / 3) * 4 + 4) {
            throw new IllegalArgumentException("图片不能超过 10 MB。");
        }
        try {
            byte[] image = Base64.getDecoder().decode(base64);
            if (image.length > MAX_IMAGE_BYTES) {
                throw new IllegalArgumentException("图片不能超过 10 MB。");
            }
        } catch (IllegalArgumentException exception) {
            if (exception.getMessage() != null && exception.getMessage().contains("10 MB")) {
                throw exception;
            }
            throw new IllegalArgumentException("图片 Base64 内容无效，请重新选择图片。");
        }

        String prompt = request.message() == null || request.message().isBlank()
                ? "请描述这张图片"
                : request.message().trim();
        long startedAt = System.nanoTime();
        dev.langchain4j.model.chat.response.ChatResponse response = visionChatModel.chat(UserMessage.from(
                TextContent.from(prompt),
                ImageContent.from(base64, mimeType)
        ));
        return new MultimodalResponse(
                response.aiMessage().text(),
                VISION_MODEL_NAME,
                (System.nanoTime() - startedAt) / 1_000_000
        );
    }
}
